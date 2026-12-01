package com.speakit.client;

import com.speakit.Config;
import com.speakit.Languages;
import com.speakit.Speakit;
import com.speakit.platform.Platform;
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
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

final class ModelStore {
   private static final Map<String, Integer> VOSK_MB = Map.ofEntries(
      Map.entry("vosk-model-small-en-us-0.15", 40),
      Map.entry("vosk-model-small-de-0.15", 45),
      Map.entry("vosk-model-small-es-0.42", 39),
      Map.entry("vosk-model-small-fr-0.22", 41),
      Map.entry("vosk-model-small-it-0.22", 48),
      Map.entry("vosk-model-small-pt-0.3", 31),
      Map.entry("vosk-model-small-ru-0.22", 45),
      Map.entry("vosk-model-small-tr-0.3", 35),
      Map.entry("vosk-model-small-cn-0.22", 42),
      Map.entry("vosk-model-small-ja-0.22", 48),
      Map.entry("vosk-model-small-ko-0.22", 82),
      Map.entry("vosk-model-small-pl-0.22", 50),
      Map.entry("vosk-model-small-uk-v3-nano", 73),
      Map.entry("vosk-model-small-nl-0.22", 39),
      Map.entry("vosk-model-small-cs-0.4-rhasspy", 44),
      Map.entry("vosk-model-small-vn-0.4", 32),
      Map.entry("vosk-model-small-ca-0.4", 42),
      Map.entry("vosk-model-small-eo-0.42", 42),
      Map.entry("vosk-model-small-hi-0.22", 42),
      Map.entry("vosk-model-small-kz-0.42", 58),
      Map.entry("vosk-model-small-uz-0.22", 49)
   );
   static final Map<String, Integer> PROGRESS = new ConcurrentHashMap<>();

   private ModelStore() {
   }

   static String size(Languages.Lang l) {
      if (!l.voskModel().isEmpty()) {
         Integer mb = VOSK_MB.get(l.voskModel());
         return mb == null ? "~50 MB" : mb + " MB";
      } else {
         return l.whisperModel().contains("small") ? "190 MB" : "55 MB";
      }
   }

   static String host(Languages.Lang l) {
      return URI.create(url(l)).getHost();
   }

   private static String url(Languages.Lang l) {
      return l.voskModel().isEmpty() ? l.whisperModel() : Config.get().voskModelBase + l.voskModel() + ".zip";
   }

   static boolean installed(Languages.Lang l) {
      return l.voskModel().isEmpty() ? LocalWhisperEngine.downloaded(l.code()) : VoskEngine.downloaded(l.code());
   }

   static Path folder() {
      return Platform.I.configDir().resolve("speakit").resolve("models");
   }

   static boolean removable(Languages.Lang l) {
      if (installed(l) && !PROGRESS.containsKey(l.code())) {
         Languages.Lang now = Languages.of(ChallengeSession.language);
         return l.voskModel().isEmpty() ? !l.whisperModel().equals(now.whisperModel()) : !l.voskModel().equals(now.voskModel());
      } else {
         return false;
      }
   }

   static void install(Languages.Lang l) {
      Integer p = PROGRESS.get(l.code());
      if (p == null || p < 0) {
         PROGRESS.put(l.code(), 0);
         Thread t = new Thread(() -> {
            try {
               String url = url(l);
               if (!l.voskModel().isEmpty()) {
                  Path dir = VoskEngine.modelsDir(folder());
                  Files.createDirectories(dir);
                  Path zip = dir.resolve(l.voskModel() + ".zip.part");
                  fetch(url, zip, l.code());
                  VoskEngine.unzipModel(zip, dir, l.voskModel());
                  Files.deleteIfExists(zip);
                  Files.writeString(dir.resolve(l.voskModel()).resolve(".speakit-ok"), "ok");
               } else {
                  Path dir = folder();
                  Files.createDirectories(dir);
                  String name = url.substring(url.lastIndexOf(47) + 1);
                  Path file = dir.resolve("whisper-" + l.code() + "-" + name);
                  Path part = file.resolveSibling(file.getFileName() + ".part");
                  fetch(url, part, l.code());
                  Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
                  Files.writeString(file.resolveSibling(file.getFileName() + ".url"), url);
               }

               PROGRESS.remove(l.code());
               Speakit.LOGGER.info("Speech model installed for {}", l.code());
            } catch (Exception var6) {
               cleanUp(l);
               PROGRESS.put(l.code(), -1);
               Speakit.LOGGER.warn("Could not install the speech model for {}: {}", l.code(), var6.toString());
            }
         }, "speakit-model-install");
         t.setDaemon(true);
         t.start();
      }
   }

   static void remove(Languages.Lang l) {
      if (removable(l)) {
         try {
            if (!l.voskModel().isEmpty()) {
               for (Path d : new Path[]{VoskEngine.modelsDir(folder()).resolve(l.voskModel()), folder().resolve(l.voskModel())}) {
                  if (Files.exists(d)) {
                     Path gone = d.resolveSibling(d.getFileName() + ".removing");
                     deleteTree(gone);
                     Files.move(d, gone);
                     deleteTree(gone);
                  }
               }
            } else {
               String url = l.whisperModel();
               String name = url.substring(url.lastIndexOf(47) + 1);

               try (Stream<Path> files = Files.list(folder())) {
                  for (Path f : files.toList()) {
                     String n = f.getFileName().toString();
                     if (n.startsWith("whisper-") && n.endsWith("-" + name) && LocalWhisperEngine.sameSource(f, url)) {
                        Files.deleteIfExists(f);
                        Files.deleteIfExists(f.resolveSibling(n + ".url"));
                     }
                  }
               }
            }

            Speakit.LOGGER.info("Speech model removed for {}", l.code());
         } catch (IOException var9) {
            Speakit.LOGGER.warn("Could not remove the speech model for {}: {}", l.code(), var9.toString());
         }
      }
   }

   private static void cleanUp(Languages.Lang l) {
      try {
         if (!l.voskModel().isEmpty()) {
            Path dir = VoskEngine.modelsDir(folder());
            Files.deleteIfExists(dir.resolve(l.voskModel() + ".zip.part"));
            if (!Files.exists(dir.resolve(l.voskModel()).resolve(".speakit-ok"))) {
               deleteTree(dir.resolve(l.voskModel()));
            }
         } else {
            String url = l.whisperModel();
            Path file = folder().resolve("whisper-" + l.code() + "-" + url.substring(url.lastIndexOf(47) + 1));
            Files.deleteIfExists(file.resolveSibling(file.getFileName() + ".part"));
         }
      } catch (IOException var3) {
         Speakit.LOGGER.warn("Could not clean up after the failed download: {}", var3.toString());
      }
   }

   static int sharedBy(Languages.Lang l) {
      return l.whisperModel().isEmpty() ? 1 : (int)Languages.ALL.stream().filter(o -> o.whisperModel().equals(l.whisperModel())).count();
   }

   private static void deleteTree(Path p) throws IOException {
      if (Files.exists(p)) {
         try (Stream<Path> s = Files.walk(p)) {
            for (Path f : s.sorted(Comparator.reverseOrder()).toList()) {
               Files.deleteIfExists(f);
            }
         }
      }
   }

   private static void fetch(String url, Path to, String code) throws IOException, InterruptedException {
      HttpClient http = HttpClient.newBuilder().followRedirects(Redirect.NORMAL).connectTimeout(Duration.ofSeconds(20L)).build();
      HttpResponse<InputStream> res = http.send(HttpRequest.newBuilder(URI.create(url)).GET().build(), BodyHandlers.ofInputStream());
      if (res.statusCode() != 200) {
         throw new IOException("HTTP " + res.statusCode());
      } else {
         long total = res.headers().firstValueAsLong("Content-Length").orElse(-1L);

         try (
            InputStream in = res.body();
            OutputStream out = Files.newOutputStream(to);
         ) {
            byte[] buf = new byte[65536];
            long done = 0L;

            int n;
            while ((n = in.read(buf)) > 0) {
               out.write(buf, 0, n);
               done += (long)n;
               if (total > 0L) {
                  PROGRESS.put(code, (int)(done * 100L / total));
               }
            }
         }
      }
   }
}
