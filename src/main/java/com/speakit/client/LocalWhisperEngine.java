package com.speakit.client;

import com.speakit.Languages;
import com.speakit.Speakit;
import com.speakit.platform.Platform;
import io.github.givimad.whisperjni.WhisperContext;
import io.github.givimad.whisperjni.WhisperFullParams;
import io.github.givimad.whisperjni.WhisperJNI;
import io.github.givimad.whisperjni.WhisperSamplingStrategy;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.stream.Stream;

public final class LocalWhisperEngine implements SpeechEngine {
   public static final LocalWhisperEngine INSTANCE = new LocalWhisperEngine();
   private volatile LocalWhisperEngine.Phase phase = LocalWhisperEngine.Phase.IDLE;
   private volatile int percent;
   private volatile String modelLanguage;
   private volatile String wanted = "";
   private volatile boolean waiting;
   private volatile long retryAt;
   private final Object decodeLock = new Object();
   private WhisperJNI whisper;
   private WhisperContext context;
   private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "speakit-whisper");
      t.setDaemon(true);
      return t;
   });
   private Consumer<SpeechEngine.Guess> sink;
   private String language = "no";
   private String target = "";
   private volatile List<String> hint = List.of();
   private UtteranceGate gate;
   private final AtomicBoolean idle = new AtomicBoolean(true);

   private LocalWhisperEngine() {
   }

   @Override
   public boolean ready() {
      return this.phase == LocalWhisperEngine.Phase.READY && this.wanted.equals(this.modelLanguage);
   }

   @Override
   public String statusKey() {
      return switch (this.phase) {
         case IDLE, LOADING -> "speakit.hud.loading_model";
         case DOWNLOADING -> "speakit.hud.downloading";
         case READY -> "speakit.hud.listening";
         case FAILED -> this.waiting ? "speakit.hud.model_ask" : "speakit.hud.vosk_failed";
      };
   }

   @Override
   public String statusArg() {
      return this.phase == LocalWhisperEngine.Phase.DOWNLOADING ? this.percent + "%" : "";
   }

   @Override
   public void prepare(String lang) {
      this.wanted = lang;
      String url = Languages.of(lang).whisperModel();
      boolean retry = this.waiting && this.phase == LocalWhisperEngine.Phase.FAILED && System.currentTimeMillis() >= this.retryAt;
      if (!url.isEmpty() && (!lang.equals(this.modelLanguage) || retry)) {
         if (this.phase != LocalWhisperEngine.Phase.DOWNLOADING && this.phase != LocalWhisperEngine.Phase.LOADING) {
            this.modelLanguage = lang;
            this.phase = LocalWhisperEngine.Phase.LOADING;
            Thread t = new Thread(() -> this.load(lang, url), "speakit-whisper-setup");
            t.setDaemon(true);
            t.start();
         }
      }
   }

   static boolean downloaded(String lang) {
      String url = Languages.of(lang).whisperModel();
      if (url.isEmpty()) {
         return false;
      } else {
         String name = url.substring(url.lastIndexOf(47) + 1);
         Path dir = Platform.I.configDir().resolve("speakit").resolve("models");
         if (!Files.isDirectory(dir)) {
            return false;
         } else {
            try {
               boolean var5;
               try (Stream<Path> files = Files.list(dir)) {
                  var5 = files.anyMatch(
                     f -> f.getFileName().toString().startsWith("whisper-") && f.getFileName().toString().endsWith("-" + name) && sameSource(f, url)
                  );
               }

               return var5;
            } catch (IOException var9) {
               return false;
            }
         }
      }
   }

   private void load(String lang, String url) {
      try {
         Path dir = Platform.I.configDir().resolve("speakit").resolve("models");
         Files.createDirectories(dir);
         String name = url.substring(url.lastIndexOf(47) + 1);
         Path file = dir.resolve("whisper-" + lang + "-" + name);
         if (!Files.exists(file)) {
            try (Stream<Path> others = Files.list(dir)) {
               Path same = others.filter(
                     f -> f.getFileName().toString().startsWith("whisper-") && f.getFileName().toString().endsWith("-" + name) && sameSource(f, url)
                  )
                  .findFirst()
                  .orElse(null);
               if (same != null) {
                  file = same;
               }
            }
         }

         if (!Files.exists(file)) {
            Path manual = dir.resolve(name);
            if (Files.exists(manual)) {
               Files.move(manual, file, StandardCopyOption.REPLACE_EXISTING);
            } else {
               if (!DownloadAsk.allowed()) {
                  this.waiting = true;
                  this.retryAt = System.currentTimeMillis() + 3000L;
                  this.phase = LocalWhisperEngine.Phase.FAILED;
                  DownloadAsk.need(new DownloadAsk.Request(lang, url, url.contains("small") ? "190 MB" : "55 MB", dir, name));
                  return;
               }

               this.download(url, file);
            }

            Files.writeString(file.resolveSibling(file.getFileName() + ".url"), url);
         }

         this.waiting = false;
         this.phase = LocalWhisperEngine.Phase.LOADING;
         WhisperJNI.loadLibrary();
         WhisperJNI w = new WhisperJNI();
         WhisperContext ctx = w.init(file);
         synchronized (this.decodeLock) {
            if (this.context != null) {
               this.whisper.free(this.context);
            }

            this.whisper = w;
            this.context = ctx;
         }

         this.phase = LocalWhisperEngine.Phase.READY;
         Speakit.LOGGER.info("Local Whisper model ready: {}", file);
      } catch (Throwable var13) {
         this.phase = LocalWhisperEngine.Phase.FAILED;
         Speakit.LOGGER.error("Local Whisper could not start (Groq and typing still work): {}", var13.toString());
      }
   }

   static boolean sameSource(Path model, String url) {
      Path note = model.resolveSibling(model.getFileName() + ".url");

      try {
         if (Files.exists(note)) {
            return Files.readString(note).trim().equals(url);
         }
      } catch (IOException var4) {
         return false;
      }

      return model.getFileName().toString().equals("whisper-hu-ggml-small-q5_1.bin") && url.endsWith("/ggml-small-q5_1.bin");
   }

   private void download(String url, Path file) throws IOException, InterruptedException {
      this.phase = LocalWhisperEngine.Phase.DOWNLOADING;
      this.percent = 0;
      Speakit.LOGGER.info("Downloading the speech model from {}", url);
      HttpClient http = HttpClient.newBuilder().followRedirects(Redirect.NORMAL).connectTimeout(Duration.ofSeconds(20L)).build();
      HttpResponse<InputStream> res = http.send(HttpRequest.newBuilder(URI.create(url)).GET().build(), BodyHandlers.ofInputStream());
      if (res.statusCode() != 200) {
         throw new IOException("HTTP " + res.statusCode());
      } else {
         long total = res.headers().firstValueAsLong("Content-Length").orElse(-1L);
         Path part = file.resolveSibling(file.getFileName() + ".part");

         try (
            InputStream in = res.body();
            OutputStream out = Files.newOutputStream(part);
         ) {
            byte[] buf = new byte[65536];
            long done = 0L;

            int n;
            while ((n = in.read(buf)) > 0) {
               out.write(buf, 0, n);
               done += (long)n;
               if (total > 0L) {
                  this.percent = (int)(done * 100L / total);
               }
            }
         }

         Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
      }
   }

   @Override
   public synchronized void begin(SpeechEngine.Request request) {
      this.sink = request.sink();
      this.language = request.language();
      this.target = request.target();
      List<String> words = new ArrayList<>(request.alternatives().subList(0, Math.min(12, request.alternatives().size())));
      words.add(request.target());
      Collections.shuffle(words);
      this.hint = words;
      Consumer<SpeechEngine.Guess> to = this.sink;
      String lang = this.language.equals("fil") ? "tl" : (this.language.equals("yue") ? "zh" : this.language);
      this.gate = new UtteranceGate((pcm, last) -> this.transcribe(pcm, last, to, lang));
   }

   @Override
   public synchronized void feed(byte[] pcm, int length) {
      if (this.sink != null && this.gate != null) {
         this.gate.feed(pcm, length);
      }
   }

   @Override
   public synchronized void end() {
      if (this.gate != null) {
         this.gate.flush();
      }

      this.gate = null;
      this.sink = null;
   }

   private void transcribe(byte[] pcm, boolean last, Consumer<SpeechEngine.Guess> to, String lang) {
      if (last || this.idle.compareAndSet(true, false)) {
         if (last) {
            this.idle.set(false);
         }

         List<String> words = this.hint;
         this.worker.execute(() -> {
            try {
               String text = this.decode(pcm, lang, words);
               if (!text.isEmpty() && words.stream().filter(w -> text.toLowerCase().contains(w.toLowerCase())).count() < 3L) {
                  to.accept(new SpeechEngine.Guess(text, -1.0));
               }
            } finally {
               this.idle.set(true);
            }
         });
      }
   }

   private String decode(byte[] pcm, String lang, List<String> words) {
      int pad = 3200;
      float[] samples = new float[pcm.length / 2 + pad];

      for (int i = 0; i < pcm.length / 2; i++) {
         samples[i] = (float)((short)(pcm[2 * i] & 255 | pcm[2 * i + 1] << 8)) / 32768.0F;
      }

      synchronized (this.decodeLock) {
         if (this.context == null) {
            return "";
         } else {
            WhisperFullParams params = new WhisperFullParams(WhisperSamplingStrategy.GREEDY);
            params.language = lang;
            params.translate = false;
            params.noTimestamps = true;
            params.singleSegment = true;
            params.noContext = true;
            params.printProgress = false;
            params.printRealtime = false;
            params.printTimestamps = false;
            params.printSpecial = false;
            params.suppressBlank = true;
            params.suppressNonSpeechTokens = true;
            params.initialPrompt = String.join(", ", words) + ".";
            params.audioCtx = Math.min(1500, samples.length * 50 / 16000 + 128);
            params.nThreads = Math.max(2, Math.min(8, Runtime.getRuntime().availableProcessors() - 2));
            if (this.whisper.full(this.context, params, samples, samples.length) != 0) {
               return "";
            } else {
               StringBuilder b = new StringBuilder();

               for (int i = 0; i < this.whisper.fullNSegments(this.context); i++) {
                  b.append(this.whisper.fullGetSegmentText(this.context, i));
               }

               return b.toString().trim();
            }
         }
      }
   }

   private static enum Phase {
      IDLE,
      DOWNLOADING,
      LOADING,
      READY,
      FAILED;
   }
}
