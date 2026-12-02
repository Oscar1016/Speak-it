package com.speakit.client;

import com.speakit.Config;
import com.speakit.Speakit;
import com.speakit.platform.Platform;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URLEncoder;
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
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import javazoom.jl.player.Player;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class Speaker {
   private static volatile boolean speaking;
   private static volatile long quietUntil;
   private static volatile int playGen;
   private static volatile Player activePlayer;
   private static volatile String macVoices;
   private static final Map<String, List<String>> VOICES = new ConcurrentHashMap<>();
   private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

   private Speaker() {
   }

   public static List<String> voices(String language) {
      return VOICES.getOrDefault(language, List.of());
   }

   public static void loadVoices(String language, Runnable done) {
      if (VOICES.containsKey(language)) {
         done.run();
      } else {
         Thread t = new Thread(
            () -> {
               List<String> found = new ArrayList<>();

               try {
                  String tag = tag(language);
                  if (os().equals("windows")) {
                     ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-Command", "-");
                     pb.environment().put("SPEAKIT_LANG", tag);
                     pb.redirectErrorStream(true);
                     Process p = pb.start();
                     p.getOutputStream()
                        .write(
                           String.join(
                                 "\n",
                                 "[void][Windows.Media.SpeechSynthesis.SpeechSynthesizer, Windows.Media.SpeechSynthesis, ContentType = WindowsRuntime]",
                                 "[Windows.Media.SpeechSynthesis.SpeechSynthesizer]::AllVoices | Where-Object { $_.Language -like ($env:SPEAKIT_LANG + '*') } | ForEach-Object { 'VOICE:' + $_.DisplayName }"
                              )
                              .getBytes(StandardCharsets.UTF_8)
                        );
                     p.getOutputStream().close();
                     String out = read(p);
                     p.waitFor(20L, TimeUnit.SECONDS);

                     for (String line : out.split("\n")) {
                        if (line.startsWith("VOICE:")) {
                           found.add(line.substring(6).trim());
                        }
                     }
                  } else if (os().equals("mac")) {
                     found.addAll(macVoicesFor(tag));
                  }
               } catch (Exception var11) {
                  Speakit.LOGGER.warn("Could not list the voices: {}", var11.toString());
               }

               VOICES.put(language, found);
               Minecraft.getInstance().execute(done);
            },
            "speakit-voices"
         );
         t.setDaemon(true);
         t.start();
      }
   }

   private static String chosen(String language) {
      String v = Config.get().voices.get(language);
      return v == null ? "" : v;
   }

   public static boolean busy() {
      return speaking || Echo.playing || System.currentTimeMillis() < quietUntil;
   }

   public static void say(String text, String language) {
      say(text, language, false);
   }

   public static void say(String text, String language, boolean slow) {
      sayWith(text, language, slow, chosen(language), true);
   }

   public static void sayQuiet(String text, String language) {
      sayWith(text, language, false, chosen(language), false);
   }

   public static void sayWith(String text, String language, boolean slow, String voice) {
      sayWith(text, language, slow, voice, true);
   }

   private static void sayWith(String text, String language, boolean slow, String voice, boolean warnOnFail) {
      if (text != null && !text.isBlank()) {
         int myGen = ++playGen;
         Player prev = activePlayer;
         activePlayer = null;
         if (prev != null) {
            try {
               prev.close();
            } catch (Throwable ignored) {
            }
         }

         speaking = true;
         Thread t = new Thread(
            () -> {
               String result = "";
               try {
                  if (myGen == playGen) {
                     result = run(text, language, slow, voice == null ? "" : voice, myGen);
                  }
               } catch (Exception var9) {
                  Speakit.LOGGER.warn("Could not read the word aloud: {}", var9.toString());
                  result = "error";
               } finally {
                  if (myGen == playGen) {
                     speaking = false;
                     quietUntil = System.currentTimeMillis() + 500L;
                  }
               }

               if (myGen == playGen && !result.isEmpty() && warnOnFail) {
                  String key = !result.equals("novoice")
                     ? "speakit.tts.failed"
                     : (language.equals("yue") && os().equals("windows") ? "speakit.tts.no_voice_yue.windows" : "speakit.tts.no_voice." + os());
                  Minecraft mc = Minecraft.getInstance();
                  mc.execute(
                     () -> SpeakitClient.message(Component.translatable(key, new Object[]{Component.translatable("speakit.lang." + language)}), false)
                  );
               }
            },
            "speakit-speaker"
         );
         t.setDaemon(true);
         t.start();
      }
   }

   private static String os() {
      String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
      return os.contains("win") ? "windows" : (os.contains("mac") ? "mac" : "linux");
   }

   private static String tag(String language) {
      return language.equals("no") ? "nb" : (language.equals("yue") ? "zh-HK" : (language.equals("zh-TW") ? "zh-TW" : language));
   }

   private static String run(String text, String language, boolean slow, String voice, int myGen) throws Exception {
      String engine = Config.get().ttsEngine;
      if (engine.equals("elevenlabs")) {
         String r = ElevenLabs.say(text, language, slow);
         if (r.isEmpty()) {
            return "";
         }

         warnOnce("eleven_" + r);
      } else if (engine.equals("piper") && Piper.supports(language) && Piper.allowed() && Piper.say(text, language, slow).isEmpty()) {
         return "";
      }

      if (googleTts(text, language, slow, myGen)) {
         return "";
      }

      return myGen != playGen ? "" : system(text, language, slow, voice);
   }

   private static String googleTag(String language) {
      return switch (language) {
         case "zh" -> "zh-CN";
         case "zh-TW" -> "zh-TW";
         case "yue" -> "zh-HK";
         case "no" -> "nb";
         case "fil" -> "tl";
         case "eo", "kk", "uz" -> null;
         default -> language;
      };
   }

   private static boolean googleTts(String text, String language, boolean slow, int myGen) {
      String tl = googleTag(language);
      if (tl == null) {
         return false;
      }

      String clean = text.replace('\n', ' ').trim();
      if (clean.isEmpty()) {
         return false;
      }

      if (clean.length() > 180) {
         clean = clean.substring(0, 180);
      }

      try {
         Path cacheDir = Platform.I.configDir().resolve("speakit").resolve("tts_cache").resolve(tl);
         Files.createDirectories(cacheDir);
         String key = HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest((tl + "|" + slow + "|" + clean).getBytes(StandardCharsets.UTF_8))
         ).substring(0, 32);
         Path mp3 = cacheDir.resolve(key + ".mp3");
         byte[] audio;
         if (Files.exists(mp3) && Files.size(mp3) > 128L) {
            audio = Files.readAllBytes(mp3);
         } else {
            String url = "https://translate.google.com/translate_tts?ie=UTF-8&tl="
               + URLEncoder.encode(tl, StandardCharsets.UTF_8)
               + "&client=tw-ob&ttsspeed="
               + (slow ? "0.3" : "1")
               + "&q="
               + URLEncoder.encode(clean, StandardCharsets.UTF_8);
            HttpClient http = HttpClient.newBuilder().followRedirects(Redirect.NORMAL).connectTimeout(Duration.ofSeconds(3L)).build();
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
               .timeout(Duration.ofSeconds(4L))
               .header("User-Agent", "Mozilla/5.0")
               .GET()
               .build();
            HttpResponse<byte[]> res = http.send(req, BodyHandlers.ofByteArray());
            if (res.statusCode() != 200 || res.body() == null || res.body().length < 128) {
               return false;
            }

            audio = res.body();
            Path tmp = cacheDir.resolve(key + ".tmp");
            Files.write(tmp, audio);
            Files.move(tmp, mp3, StandardCopyOption.REPLACE_EXISTING);
         }

         if (myGen != playGen) {
            return true;
         }

         Player player = null;
         try (BufferedInputStream in = new BufferedInputStream(new ByteArrayInputStream(audio))) {
            player = new Player(in);
            activePlayer = player;
            if (myGen == playGen) {
               player.play();
            }
         } finally {
            if (activePlayer == player) {
               activePlayer = null;
            }
            if (player != null) {
               try {
                  player.close();
               } catch (Throwable ignored) {
               }
            }
         }

         return true;
      } catch (Throwable var14) {
         Speakit.LOGGER.debug("Online TTS fallback for {}: {}", language, var14.toString());
         return false;
      }
   }

   private static void warnOnce(String what) {
      if (!what.equals("eleven_error") && WARNED.add(what)) {
         Minecraft.getInstance().execute(() -> SpeakitClient.message(Component.translatable("speakit.tts." + what), false));
      }
   }

   private static String system(String text, String language, boolean slow, String voice) throws Exception {
      String var4 = os();

      return switch (var4) {
         case "windows" -> windows(text, tag(language), voice, slow);
         case "mac" -> mac(text, tag(language), voice, slow);
         default -> linux(text, tag(language), slow);
      };
   }

   private static String windows(String text, String tag, String chosen, boolean slow) throws Exception {
      Path wav = Files.createTempFile("speakit-voice", ".wav");
      String script = String.join(
         "\n",
         "$ErrorActionPreference = 'Stop'",
         "Add-Type -AssemblyName System.Runtime.WindowsRuntime",
         "$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]",
         "[void][Windows.Media.SpeechSynthesis.SpeechSynthesizer, Windows.Media.SpeechSynthesis, ContentType = WindowsRuntime]",
         "$all = [Windows.Media.SpeechSynthesis.SpeechSynthesizer]::AllVoices | Where-Object { $_.Language -like ($env:SPEAKIT_LANG + '*') }",
         "$voice = $all | Where-Object { $_.DisplayName -eq $env:SPEAKIT_VOICE } | Select-Object -First 1",
         "if (-not $voice) { $voice = $all | Where-Object { [string]$_.Gender -eq $env:SPEAKIT_GENDER } | Select-Object -First 1 }",
         "if (-not $voice) { $voice = $all | Select-Object -First 1 }",
         "if (-not $voice) { 'NOVOICE'; exit }",
         "$s = New-Object Windows.Media.SpeechSynthesis.SpeechSynthesizer",
         "$s.Voice = $voice",
         "try { $s.Options.SpeakingRate = [double]$env:SPEAKIT_RATE } catch {}",
         "try { $s.Options.AudioPitch = [double]$env:SPEAKIT_PITCH } catch {}",
         "$task = $asTask.MakeGenericMethod([Windows.Media.SpeechSynthesis.SpeechSynthesisStream]).Invoke($null, @($s.SynthesizeTextToStreamAsync($env:SPEAKIT_TEXT)))",
         "[void]$task.Wait(-1)",
         "$in = [System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($task.Result)",
         "$out = [System.IO.File]::Create($env:SPEAKIT_WAV)",
         "$in.CopyTo($out); $out.Close()",
         "(New-Object System.Media.SoundPlayer $env:SPEAKIT_WAV).PlaySync()",
         "'OK'"
      );

      String var12;
      try {
         ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-Command", "-");
         pb.environment().put("SPEAKIT_TEXT", text);
         pb.environment().put("SPEAKIT_LANG", tag);
         pb.environment().put("SPEAKIT_VOICE", chosen);
         String type = Config.get().voiceType;
         pb.environment().put("SPEAKIT_GENDER", !type.equals("woman") && !type.equals("child") ? "Male" : "Female");
         pb.environment().put("SPEAKIT_PITCH", type.equals("child") ? "1.6" : (type.equals("elder") ? "0.75" : "1.0"));
         double rate = (slow ? 0.5 : 0.85) * (type.equals("elder") ? 0.85 : 1.0);
         pb.environment().put("SPEAKIT_RATE", String.format(Locale.ROOT, "%.2f", rate));
         pb.environment().put("SPEAKIT_WAV", wav.toString());
         pb.redirectErrorStream(true);
         Process p = pb.start();
         p.getOutputStream().write(script.getBytes(StandardCharsets.UTF_8));
         p.getOutputStream().close();
         String out = read(p);
         p.waitFor(30L, TimeUnit.SECONDS);
         if (out.contains("NOVOICE")) {
            return "novoice";
         }

         if (out.contains("OK")) {
            return "";
         }

         Speakit.LOGGER.warn("Windows speech: {}", out.trim());
         var12 = "error";
      } finally {
         Files.deleteIfExists(wav);
      }

      return var12;
   }

   private static String mac(String text, String tag, String chosen, boolean slow) throws Exception {
      List<String> all = macVoicesFor(tag);
      if (all.isEmpty()) {
         return "novoice";
      } else {
         String voice = all.contains(chosen) ? chosen : all.get(0);
         Process p = new ProcessBuilder("say", "-v", voice, "-r", slow ? "90" : "150", text).redirectErrorStream(true).start();
         p.waitFor(30L, TimeUnit.SECONDS);
         return p.exitValue() == 0 ? "" : "error";
      }
   }

   private static synchronized List<String> macVoicesFor(String tag) throws Exception {
      if (macVoices == null) {
         Process p = new ProcessBuilder("say", "-v", "?").redirectErrorStream(true).start();
         macVoices = read(p);
         p.waitFor(10L, TimeUnit.SECONDS);
      }

      List<String> out = new ArrayList<>();

      for (String line : macVoices.split("\n")) {
         int hash = line.indexOf(35);
         String head = (hash < 0 ? line : line.substring(0, hash)).trim();
         int sp = head.lastIndexOf(32);
         if (sp > 0) {
            String locale = head.substring(sp + 1).toLowerCase(Locale.ROOT);
            if (locale.startsWith(tag + "_") || locale.startsWith(tag + "-")) {
               out.add(head.substring(0, sp).trim());
            }
         }
      }

      return out;
   }

   private static String linux(String text, String tag, boolean slow) throws Exception {
      List<List<String>> tries = new ArrayList<>();
      String speed = slow ? "80" : "140";
      String type = Config.get().voiceType;
      String variant = tag + (!type.equals("woman") && !type.equals("child") ? "+m3" : "+f3");
      String pitch = type.equals("child") ? "85" : (type.equals("elder") ? "25" : "50");
      tries.add(List.of("espeak-ng", "-v", variant, "-s", speed, "-p", pitch, text));
      tries.add(List.of("espeak", "-v", variant, "-s", speed, "-p", pitch, text));
      tries.add(List.of("spd-say", "-w", "-l", tag, "-r", slow ? "-50" : "0", text));

      for (List<String> cmd : tries) {
         try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            read(p);
            p.waitFor(30L, TimeUnit.SECONDS);
            if (p.exitValue() == 0) {
               return "";
            }
         } catch (IOException var11) {
         }
      }

      return "novoice";
   }

   private static String read(Process p) throws IOException {
      StringBuilder b = new StringBuilder();

      String line;
      try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
         while ((line = r.readLine()) != null) {
            b.append(line).append('\n');
         }
      }

      return b.toString();
   }
}
