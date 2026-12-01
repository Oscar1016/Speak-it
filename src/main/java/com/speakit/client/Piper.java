package com.speakit.client;

import com.speakit.Config;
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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class Piper {
   private static final String VOICES = "https://huggingface.co/rhasspy/piper-voices/resolve/v1.0.0/";
   private static final Map<String, String[]> VOICE = Map.ofEntries(
      Map.entry("en", new String[]{"en/en_US/lessac/medium/en_US-lessac-medium", "5efe09e69902187827af646e1a6e9d269dee769f9877d17b16b1b46eeaaf019f"}),
      Map.entry("tr", new String[]{"tr/tr_TR/dfki/medium/tr_TR-dfki-medium", "2844717f524ab965d3fe86e60562cbb601d3e456836efcc2196cc3a14112a8fb"}),
      Map.entry("de", new String[]{"de/de_DE/thorsten/medium/de_DE-thorsten-medium", "7e64762d8e5118bb578f2eea6207e1a35a8e0c30595010b666f983fc87bb7819"}),
      Map.entry("es", new String[]{"es/es_ES/davefx/medium/es_ES-davefx-medium", "6658b03b1a6c316ee4c265a9896abc1393353c2d9e1bca7d66c2c442e222a917"}),
      Map.entry("fr", new String[]{"fr/fr_FR/siwis/medium/fr_FR-siwis-medium", "641d1ab097da2b81128c076810edb052b385decc8be3381814802a64a73baf99"}),
      Map.entry("it", new String[]{"it/it_IT/paola/medium/it_IT-paola-medium", "6fc918b5a0ea6137382833dddfa567bffbe6a5060c02043c87192ee59c04210c"}),
      Map.entry("pt", new String[]{"pt/pt_BR/faber/medium/pt_BR-faber-medium", "858555e3a064209c57088fe6bd70c4c3dc54d03eaa00c45d5ecaf43a33f95aa7"}),
      Map.entry("pl", new String[]{"pl/pl_PL/gosia/medium/pl_PL-gosia-medium", "38f66464240ed74f186e6b7dc13c6e3b22e023426299f25c2b3cc9dfa9373fbc"}),
      Map.entry("ru", new String[]{"ru/ru_RU/irina/medium/ru_RU-irina-medium", "8ff38212d23da300bbe3705c645e6e5b9475f0bfde01558eb17813e22acaaaaa"}),
      Map.entry(
         "uk", new String[]{"uk/uk_UA/ukrainian_tts/medium/uk_UA-ukrainian_tts-medium", "7920419ac5f6fd8b6450520f24b52ed5a319cb53dd018fbcd71c9e079cbac84f"}
      ),
      Map.entry("zh", new String[]{"zh/zh_CN/huayan/medium/zh_CN-huayan-medium", "9929917bf8cabb26fd528ea44d3a6699c11e87317a14765312420be230be0f3d"}),
      Map.entry("zh-TW", new String[]{"zh/zh_CN/huayan/medium/zh_CN-huayan-medium", "9929917bf8cabb26fd528ea44d3a6699c11e87317a14765312420be230be0f3d"}),
      Map.entry("sv", new String[]{"sv/sv_SE/lisa/medium/sv_SE-lisa-medium", "94cae912b31d6e9140d3f5160f1815951588600c7a9e43d539ba1e81a110d131"}),
      Map.entry("fi", new String[]{"fi/fi_FI/harri/medium/fi_FI-harri-medium", "a44167faa34caed940e4fcad139fcc35922266b2593bcebe77701774c0fb2389"}),
      Map.entry("hu", new String[]{"hu/hu_HU/anna/medium/hu_HU-anna-medium", "968c0c3a66cb667811242cc88653bff9247395fc7a0517fbeef7d8c08cdae62a"}),
      Map.entry("no", new String[]{"no/no_NO/talesyntese/medium/no_NO-talesyntese-medium", "b763aebe02e72c4628c4074c4b8b448f05ffe523b975bfcd58e2c5d531270c13"}),
      Map.entry("nl", new String[]{"nl/nl_NL/pim/medium/nl_NL-pim-medium", "403e58c3675c394f505c2428117bf34cc56e9542dcf6eadbdd3a84706c12e048"}),
      Map.entry("da", new String[]{"da/da_DK/talesyntese/medium/da_DK-talesyntese-medium", "b9271efd25f7b8494bbd28d48dd675c8c119daa284f3ee488008935f515f1241"}),
      Map.entry("el", new String[]{"el/el_GR/rapunzelina/low/el_GR-rapunzelina-low", "eebb335946c5d868743ff35fbb66b6f00e431b5b9b2e18caf47d3f609a2bf2e1"}),
      Map.entry("ar", new String[]{"ar/ar_JO/kareem/medium/ar_JO-kareem-medium", "9e95cab07b679da603bba17c4dec7ab3111320571964ee95c0379603c086491e"})
   );
   private static final Set<String> MALE = Set.of("tr", "de", "es", "pt", "fi", "no", "nl", "da", "ar");
   private static final String WINDOWS_ZIP = "piper_windows_amd64.zip";
   private static final String WINDOWS_SHA = "f3c58906402b24f3a96d92145f58acba6d86c9b5db896d207f78dc80811efcea";
   private static final String LINUX_TAR = "piper_linux_x86_64.tar.gz";
   private static final String LINUX_SHA = "a50cb45f355b7af1f6d758c1b360717877ba0a398cc8cbe6d2a7a3a26e225992";
   private static volatile boolean downloading;
   private static volatile long retryAt;
   private static volatile String told = "";
   static final String PAGE = "https://github.com/rhasspy/piper/releases/tag/2023.11.14-2";

   private Piper() {
   }

   static float pitch(String language) {
      boolean male = MALE.contains(language);
      String var2 = Config.get().voiceType;

      return switch (var2) {
         case "man" -> male ? 1.0F : 0.8F;
         case "child" -> male ? 1.45F : 1.25F;
         case "elder" -> male ? 0.92F : 0.82F;
         default -> male ? 1.25F : 1.0F;
      };
   }

   private static String os() {
      String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
      String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
      boolean x64 = arch.equals("amd64") || arch.equals("x86_64");
      if (!x64) {
         return "";
      } else {
         return os.contains("win") ? "windows" : (os.contains("linux") ? "linux" : "");
      }
   }

   static synchronized boolean allowed() {
      Config c = Config.get();
      if (!c.piperConsent && !os().isEmpty() && Files.exists(program())) {
         c.piperConsent = true;
         Config.save(c);
      }

      return c.piperConsent;
   }

   static boolean systemOk() {
      return !os().isEmpty();
   }

   static boolean supports(String language) {
      return !os().isEmpty() && VOICE.containsKey(language);
   }

   private static Path dir() {
      return VoskEngine.modelsDir(Platform.I.configDir().resolve("speakit").resolve("models")).resolve("piper");
   }

   private static Path program() {
      return dir().resolve("piper").resolve(os().equals("windows") ? "piper.exe" : "piper");
   }

   private static Path voice(String language) {
      String path = VOICE.get(language)[0];
      return dir().resolve("voices").resolve(path.substring(path.lastIndexOf(47) + 1) + ".onnx");
   }

   static String say(String text, String language, boolean slow) throws Exception {
      Path exe = program();
      Path model = voice(language);
      if (Files.exists(exe) && Files.exists(model) && Files.exists(Path.of(model + ".json"))) {
         Path cache = dir().resolve("cache").resolve(language);
         Files.createDirectories(cache);
         float pitch = pitch(language);
         boolean elder = Config.get().voiceType.equals("elder");
         float length = (slow ? 1.6F : 1.05F) * pitch * (elder ? 1.12F : 1.0F);
         Path wav = cache.resolve(sha256(model.getFileName() + "|" + length + "|" + text).substring(0, 32) + ".wav");
         if (!Files.exists(wav)) {
            Path part = Files.createTempFile(cache, "say", ".wav");
            ProcessBuilder pb = new ProcessBuilder(
               exe.toString(), "--model", model.toString(), "--output_file", part.toString(), "--length_scale", String.format(Locale.ROOT, "%.3f", length)
            );
            pb.directory(exe.getParent().toFile());
            pb.redirectErrorStream(true);
            Process p = pb.start();
            p.getOutputStream().write((text.replace('\n', ' ') + "\n").getBytes(StandardCharsets.UTF_8));
            p.getOutputStream().close();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (!p.waitFor(30L, TimeUnit.SECONDS) || p.exitValue() != 0 || Files.size(part) < 100L) {
               p.destroyForcibly();
               Files.deleteIfExists(part);
               Speakit.LOGGER.warn("Piper could not read the word: {}", out.trim());
               return "error";
            }

            Files.move(part, wav, StandardCopyOption.REPLACE_EXISTING);
         }

         WavPlayer.play(wav, pitch);
         return "";
      } else {
         startDownload(language);
         return "notready";
      }
   }

   static void startDownload(String language) {
      if (!downloading && System.currentTimeMillis() >= retryAt && supports(language) && allowed()) {
         if (!Files.exists(program()) || !Files.exists(voice(language)) || !Files.exists(Path.of(voice(language) + ".json"))) {
            if (!Files.exists(program()) && !Files.exists(archive())) {
               if (!told.equals("missing")) {
                  told = "missing";
                  Minecraft.getInstance().execute(() -> SpeakitClient.message(Component.translatable("speakit.tts.piper_missing"), false));
               }
            } else {
               downloading = true;
               if (!told.equals(language)) {
                  told = language;
                  Minecraft.getInstance()
                     .execute(
                        () -> SpeakitClient.message(
                              Component.translatable(
                                 "speakit.tts.piper_downloading", new Object[]{Component.translatable("speakit.lang." + language)}
                              ),
                              false
                           )
                     );
               }

               Thread t = new Thread(() -> {
                  try {
                     Files.createDirectories(dir());
                     if (!Files.exists(program())) {
                        installProgram();
                     }

                     Path model = voice(language);
                     if (!Files.exists(model)) {
                        String[] v = VOICE.get(language);
                        Files.createDirectories(model.getParent());
                        fetch("https://huggingface.co/rhasspy/piper-voices/resolve/v1.0.0/" + v[0] + ".onnx", model, v[1]);
                     }

                     Path json = Path.of(model + ".json");
                     if (!Files.exists(json)) {
                        fetch("https://huggingface.co/rhasspy/piper-voices/resolve/v1.0.0/" + VOICE.get(language)[0] + ".onnx.json", json, null);
                     }

                     Speakit.LOGGER.info("Piper voice ready for {}", language);
                     Minecraft.getInstance().execute(() -> SpeakitClient.message(Component.translatable("speakit.tts.piper_ready"), false));
                  } catch (Exception var6) {
                     retryAt = System.currentTimeMillis() + 120000L;
                     Speakit.LOGGER.warn("Could not download Piper (the computer's voice is used meanwhile): {}", var6.toString());
                  } finally {
                     downloading = false;
                  }
               }, "speakit-piper-download");
               t.setDaemon(true);
               t.start();
            }
         }
      }
   }

   static String archiveName() {
      return os().equals("windows") ? "piper_windows_amd64.zip" : "piper_linux_x86_64.tar.gz";
   }

   static Path archive() {
      return dir().resolve(archiveName());
   }

   static Path folder() {
      return dir();
   }

   static boolean installed() {
      return !os().isEmpty() && Files.exists(program());
   }

   private static void installProgram() throws Exception {
      boolean windows = os().equals("windows");
      Path archive = archive();
      if (!sha256File(archive)
         .equals(
            windows ? "f3c58906402b24f3a96d92145f58acba6d86c9b5db896d207f78dc80811efcea" : "a50cb45f355b7af1f6d758c1b360717877ba0a398cc8cbe6d2a7a3a26e225992"
         )) {
         throw new IOException("the file " + archive.getFileName() + " is not the official Piper 2023.11.14-2 build");
      } else {
         try {
            if (windows) {
               unzip(archive, dir());
            } else {
               Process p = new ProcessBuilder("tar", "xzf", archive.toString(), "-C", dir().toString()).redirectErrorStream(true).start();
               String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
               if (!p.waitFor(60L, TimeUnit.SECONDS) || p.exitValue() != 0) {
                  throw new IOException("tar failed: " + out.trim());
               }
            }
         } finally {
            Files.deleteIfExists(archive);
         }

         if (!Files.exists(program())) {
            throw new IOException("piper program missing after unpacking");
         }
      }
   }

   private static void unzip(Path zip, Path into) throws IOException {
      Path root = into.toAbsolutePath().normalize();

      ZipEntry e;
      try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {
         while ((e = in.getNextEntry()) != null) {
            Path out = root.resolve(e.getName()).normalize();
            if (!out.startsWith(root)) {
               throw new IOException("bad entry " + e.getName());
            }

            if (e.isDirectory()) {
               Files.createDirectories(out);
            } else {
               Files.createDirectories(out.getParent());
               Files.copy(in, out, StandardCopyOption.REPLACE_EXISTING);
            }
         }
      }
   }

   static void fetch(String url, Path file, String sha) throws Exception {
      HttpClient http = HttpClient.newBuilder().followRedirects(Redirect.NORMAL).connectTimeout(Duration.ofSeconds(20L)).build();
      HttpRequest req = HttpRequest.newBuilder(URI.create(url)).header("User-Agent", "Speakit-mod").GET().build();
      HttpResponse<InputStream> res = http.send(req, BodyHandlers.ofInputStream());
      if (res.statusCode() != 200) {
         res.body().close();
         throw new IOException("HTTP " + res.statusCode() + " for " + url);
      } else {
         Path part = Path.of(file + ".part");
         MessageDigest md = MessageDigest.getInstance("SHA-256");

         try (
            InputStream in = res.body();
            OutputStream out = Files.newOutputStream(part);
         ) {
            byte[] buf = new byte[65536];

            int n;
            while ((n = in.read(buf)) > 0) {
               md.update(buf, 0, n);
               out.write(buf, 0, n);
            }
         }

         if (sha != null && !HexFormat.of().formatHex(md.digest()).equalsIgnoreCase(sha)) {
            Files.deleteIfExists(part);
            throw new IOException("checksum mismatch for " + url);
         } else {
            Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
         }
      }
   }

   static String sha256File(Path file) throws Exception {
      MessageDigest md = MessageDigest.getInstance("SHA-256");

      try (InputStream in = Files.newInputStream(file)) {
         byte[] buf = new byte[65536];

         int n;
         while ((n = in.read(buf)) > 0) {
            md.update(buf, 0, n);
         }
      }

      return HexFormat.of().formatHex(md.digest());
   }

   static String sha256(String s) {
      try {
         return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
      } catch (NoSuchAlgorithmException var2) {
         return Integer.toHexString(s.hashCode());
      }
   }
}
