package com.speakit.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.speakit.Config;
import com.speakit.Languages;
import com.speakit.Speakit;
import com.speakit.platform.Platform;
import com.sun.jna.Pointer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.Character.UnicodeScript;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class VoskEngine implements SpeechEngine {
   public static final VoskEngine INSTANCE = new VoskEngine();
   private volatile VoskEngine.Phase phase = VoskEngine.Phase.IDLE;
   private volatile int percent;
   private volatile Pointer model;
   private VoskRaw free;
   private VoskRaw restricted;
   private Consumer<SpeechEngine.Guess> sink;
   private final Map<String, String> swapped = new HashMap<>();
   private volatile String wanted = "";
   private volatile String failKey = "speakit.hud.vosk_failed";
   private volatile long retryAt = Long.MAX_VALUE;
   private static final long RETRY_MS = 30000L;
   private volatile boolean waiting;
   private volatile String modelLanguage;
   private static Path modelsDir;

   private VoskEngine() {
   }

   @Override
   public boolean ready() {
      return this.phase == VoskEngine.Phase.READY && this.wanted.equals(this.modelLanguage);
   }

   @Override
   public String statusKey() {
      if (Languages.of(this.wanted).voskModel().isEmpty()) {
         return "speakit.hud.no_offline_model";
      } else {
         return switch (this.phase) {
            case IDLE, LOADING -> "speakit.hud.loading_model";
            case DOWNLOADING -> "speakit.hud.downloading";
            case READY -> "speakit.hud.listening";
            case FAILED -> this.failKey;
         };
      }
   }

   @Override
   public String statusArg() {
      return this.phase == VoskEngine.Phase.DOWNLOADING ? this.percent + "%" : "";
   }

   @Override
   public void prepare(String language) {
      this.wanted = language;
      if (!Languages.of(language).voskModel().isEmpty()) {
         if (language.equals(this.modelLanguage)) {
            if (this.phase != VoskEngine.Phase.FAILED || System.currentTimeMillis() < this.retryAt) {
               return;
            }

            this.retryAt = Long.MAX_VALUE;
            if (!this.waiting) {
               Speakit.LOGGER.info("Trying the speech model download again");
            }
         }

         if (this.phase != VoskEngine.Phase.DOWNLOADING && this.phase != VoskEngine.Phase.LOADING) {
            this.modelLanguage = language;
            this.phase = VoskEngine.Phase.LOADING;
            Thread t = new Thread(() -> this.load(language), "speakit-vosk-setup");
            t.setDaemon(true);
            t.start();
         }
      }
   }

   private void load(String language) {
      try {
         VoskRaw.ensureLoaded();
         Path normal = Platform.I.configDir().resolve("speakit").resolve("models");
         Path dir = modelsDir(normal);
         Files.createDirectories(dir);
         String name = Languages.of(language).voskModel();
         Path modelDir = dir.resolve(name);
         if (!dir.equals(normal) && !Files.exists(modelDir) && Files.exists(normal.resolve(name).resolve(".speakit-ok"))) {
            try {
               Files.move(normal.resolve(name), modelDir);
            } catch (IOException var12) {
               Speakit.LOGGER.warn("Could not move the speech model, downloading it again: {}", var12.toString());
            }
         }

         Path done = modelDir.resolve(".speakit-ok");
         if (!Files.exists(done) && !Files.isDirectory(modelDir.resolve("am"))) {
            String url = Config.get().voskModelBase + name + ".zip";
            Path manual = dir.resolve(name + ".zip");
            if (!Files.exists(manual) && Files.exists(normal.resolve(name + ".zip"))) {
               manual = normal.resolve(name + ".zip");
            }

            try {
               if (Files.exists(manual)) {
                  Speakit.LOGGER.info("Unpacking the speech model the player put in the folder: {}", manual);
                  unzipModel(manual, dir, name);
                  Files.deleteIfExists(manual);
               } else {
                  if (!DownloadAsk.allowed()) {
                     this.waiting = true;
                     this.failKey = "speakit.hud.model_ask";
                     this.retryAt = System.currentTimeMillis() + 3000L;
                     this.phase = VoskEngine.Phase.FAILED;
                     DownloadAsk.need(new DownloadAsk.Request(language, url, "40-90 MB", dir, name + ".zip"));
                     return;
                  }

                  this.download(url, dir);
               }

               this.waiting = false;
            } catch (InterruptedException | IOException var11) {
               this.failKey = "speakit.hud.download_failed";
               this.retryAt = System.currentTimeMillis() + 30000L;
               this.phase = VoskEngine.Phase.FAILED;
               Speakit.LOGGER.error("Could not download the speech model (retrying in 30 s): {}", var11.toString());
               return;
            }

            Files.writeString(done, "ok");
         }

         this.phase = VoskEngine.Phase.LOADING;
         Pointer fresh = VoskRaw.loadModel(modelDir.toString());
         synchronized (this) {
            this.end();
            if (this.model != null) {
               VoskRaw.freeModel(this.model);
            }

            this.model = fresh;
         }

         this.phase = VoskEngine.Phase.READY;
         Speakit.LOGGER.info("Vosk model ready: {}", modelDir);
      } catch (Throwable var14) {
         this.failKey = var14 instanceof LinkageError ? "speakit.hud.vosk_unsupported" : "speakit.hud.vosk_failed";
         this.phase = VoskEngine.Phase.FAILED;
         Speakit.LOGGER.error("Vosk could not start (typing still works): {}", var14.toString());
      }
   }

   static Path modelsDir(Path normal) {
      Path abs = normal.toAbsolutePath();
      if (!plain(abs.toString()) && System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows")) {
         List<Path> candidates = new ArrayList<>();

         for (String env : new String[]{"PUBLIC", "ProgramData"}) {
            String v = System.getenv(env);
            if (v != null && !v.isBlank()) {
               candidates.add(Path.of(v, "Speakit", "models"));
            }
         }

         candidates.add(Path.of(System.getProperty("java.io.tmpdir"), "Speakit", "models"));
         if (abs.getRoot() != null) {
            candidates.add(abs.getRoot().resolve("Speakit").resolve("models"));
         }

         for (Path c : candidates) {
            if (plain(c.toAbsolutePath().toString())) {
               try {
                  Files.createDirectories(c);
                  Path probe = Files.createTempFile(c, "probe", ".tmp");
                  Files.delete(probe);
                  Speakit.LOGGER.info("The speech model folder {} has letters Vosk cannot open, using {}", abs, c);
                  return c;
               } catch (RuntimeException | IOException var8) {
               }
            }
         }

         Speakit.LOGGER.warn("No folder without special letters found for the speech model, trying {}", abs);
         return normal;
      } else {
         return normal;
      }
   }

   static boolean downloaded(String language) {
      String name = Languages.of(language).voskModel();
      if (name.isEmpty()) {
         return false;
      } else {
         Path normal = Platform.I.configDir().resolve("speakit").resolve("models");
         if (modelsDir == null) {
            modelsDir = modelsDir(normal);
         }

         Path d = modelsDir.resolve(name);
         return Files.exists(d.resolve(".speakit-ok"))
            || Files.isDirectory(d.resolve("am"))
            || Files.exists(normal.resolve(name).resolve(".speakit-ok"));
      }
   }

   private static boolean plain(String path) {
      for (int i = 0; i < path.length(); i++) {
         if (path.charAt(i) > '~') {
            return false;
         }
      }

      return true;
   }

   private void download(String url, Path dir) throws IOException, InterruptedException {
      this.phase = VoskEngine.Phase.DOWNLOADING;
      this.percent = 0;
      Speakit.LOGGER.info("Downloading the speech model from {}", url);
      HttpClient http = HttpClient.newBuilder().followRedirects(Redirect.NORMAL).connectTimeout(Duration.ofSeconds(20L)).build();
      HttpResponse<InputStream> res = http.send(HttpRequest.newBuilder(URI.create(url)).GET().build(), BodyHandlers.ofInputStream());
      if (res.statusCode() != 200) {
         throw new IOException("HTTP " + res.statusCode());
      } else {
         long total = res.headers().firstValueAsLong("Content-Length").orElse(-1L);
         Path zip = dir.resolve("download.zip.part");

         try (
            InputStream in = res.body();
            OutputStream out = Files.newOutputStream(zip);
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

         unzipModel(zip, dir, Path.of(url.substring(url.lastIndexOf(47) + 1)).getFileName().toString().replaceAll("\\.zip$", ""));
         Files.deleteIfExists(zip);
      }
   }

   static void unzipModel(Path zip, Path dir, String name) throws IOException {
      Set<String> tops = new HashSet<>();
      boolean loose = false;
      ZipInputStream z = new ZipInputStream(Files.newInputStream(zip));

      ZipEntry e;
      try {
         while ((e = z.getNextEntry()) != null) {
            String n = e.getName().replace('\\', '/');
            int slash = n.indexOf(47);
            if (slash > 0) {
               tops.add(n.substring(0, slash));
            } else if (!e.isDirectory()) {
               loose = true;
            }
         }
      } catch (Throwable var10) {
         try {
            z.close();
         } catch (Throwable var9) {
            var10.addSuppressed(var9);
         }

         throw var10;
      }

      z.close();
      Path var11 = dir.resolve(name);
      if (!loose && !tops.isEmpty()) {
         unzip(zip, dir);
         if (!Files.isDirectory(var11) && tops.size() == 1) {
            Files.move(dir.resolve(tops.iterator().next()), var11);
         }
      } else {
         Files.createDirectories(var11);
         unzip(zip, var11);
      }
   }

   private static void unzip(Path zip, Path dir) throws IOException {
      ZipEntry e;
      try (ZipInputStream z = new ZipInputStream(Files.newInputStream(zip))) {
         while ((e = z.getNextEntry()) != null) {
            Path target = dir.resolve(e.getName()).normalize();
            if (target.startsWith(dir)) {
               if (e.isDirectory()) {
                  Files.createDirectories(target);
               } else {
                  Files.createDirectories(target.getParent());
                  Files.copy(z, target, StandardCopyOption.REPLACE_EXISTING);
               }
            }
         }
      }

      try (Stream<Path> var9 = Files.list(dir)) {
         Speakit.LOGGER.info("Speech model unpacked: {}", var9.map(p -> p.getFileName().toString()).toList());
      }
   }

   @Override
   public synchronized void begin(SpeechEngine.Request request) {
      this.end();
      if (this.model != null && request.language().equals(this.modelLanguage)) {
         try {
            this.free = new VoskRaw(this.model, null);
            JsonArray grammar = new JsonArray();
            Locale locale = Locale.forLanguageTag(request.language());
            String target = this.sayable(phrase(request.target(), locale));
            grammar.add(target);

            for (String alt : request.alternatives()) {
               String p = this.sayable(phrase(alt, locale));
               if (!p.isEmpty() && !p.equals(target)) {
                  grammar.add(p);
               }
            }

            grammar.add("[unk]");
            this.restricted = new VoskRaw(this.model, grammar.toString());
            this.restricted.setWords(true);
            this.sink = request.sink();
         } catch (RuntimeException var8) {
            Speakit.LOGGER.warn("Vosk recognizer failed: {}", var8.toString());
            this.end();
         }
      }
   }

   @Override
   public synchronized void feed(byte[] pcm, int length) {
      if (this.free != null && this.sink != null) {
         boolean full = this.free.accept(pcm, length);
         String text = field(full ? this.free.result() : this.free.partialResult(), full ? "text" : "partial");
         if (!text.isEmpty()) {
            this.sink.accept(new SpeechEngine.Guess(text, full ? -1.0 : -2.0));
         }

         if (this.restricted != null && this.restricted.accept(pcm, length)) {
            SpeechEngine.Guess g = withConfidence(this.restricted.result(), this.swapped);
            if (g != null) {
               this.sink.accept(g);
            }
         }
      }
   }

   @Override
   public synchronized void end() {
      if (this.restricted != null) {
         this.restricted.close();
         this.restricted = null;
      }

      if (this.free != null) {
         this.free.close();
         this.free = null;
      }

      this.sink = null;
      this.swapped.clear();
   }

   private static SpeechEngine.Guess withConfidence(String json, Map<String, String> swapped) {
      try {
         JsonObject o = JsonParser.parseString(json).getAsJsonObject();
         String text = o.has("text") ? o.get("text").getAsString().trim() : "";
         if (!text.isEmpty() && !text.contains("[unk]") && o.has("result")) {
            double sum = 0.0;
            int n = 0;

            for (JsonElement w : o.getAsJsonArray("result")) {
               sum += w.getAsJsonObject().get("conf").getAsDouble();
               n++;
            }

            if (!swapped.isEmpty()) {
               StringBuilder b = new StringBuilder();

               for (String w : text.split(" ")) {
                  b.append(b.length() > 0 ? " " : "").append(swapped.getOrDefault(w, w));
               }

               text = b.toString();
            }

            return n == 0 ? null : new SpeechEngine.Guess(text, sum / (double)n);
         } else {
            return null;
         }
      } catch (RuntimeException var12) {
         return null;
      }
   }

   private static String phrase(String s, Locale locale) {
      String p = s.toLowerCase(locale).replaceAll("[^\\p{L}\\p{N}']+", " ");
      if ("zh".equals(locale.getLanguage())) {
         p = p.replaceAll("(\\p{IsHan})", " $1 ");
      }

      return p.replaceAll("\\s+", " ").trim();
   }

   private String sayable(String p) {
      if (Languages.chinese(this.modelLanguage) && this.model != null) {
         StringBuilder b = new StringBuilder();

         for (String w : p.split(" ")) {
            String use = w;
            if (w.codePoints().count() == 1L && UnicodeScript.of(w.codePointAt(0)) == UnicodeScript.HAN && !VoskRaw.known(this.model, w)) {
               use = this.standIn(Romanizer.homophones(w));
               if (use == null) {
                  use = this.standIn(Romanizer.soundalikes(w));
               }

               if (use == null) {
                  use = w;
               } else {
                  this.swapped.putIfAbsent(use, w);
               }
            }

            b.append(b.length() > 0 ? " " : "").append(use);
         }

         return b.toString();
      } else {
         return p;
      }
   }

   private String standIn(Iterable<String> candidates) {
      for (String h : candidates) {
         if (VoskRaw.known(this.model, h)) {
            return h;
         }
      }

      return null;
   }

   private static String field(String json, String name) {
      try {
         JsonObject o = JsonParser.parseString(json).getAsJsonObject();
         return o.has(name) ? o.get(name).getAsString().trim() : "";
      } catch (RuntimeException var3) {
         return "";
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
