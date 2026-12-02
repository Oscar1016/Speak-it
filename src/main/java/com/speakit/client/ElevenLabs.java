package com.speakit.client;

import com.google.gson.JsonObject;
import com.speakit.Config;
import com.speakit.Speakit;
import com.speakit.platform.Platform;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;

final class ElevenLabs {
   private static final int RATE = 22050;
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15L)).build();

   private ElevenLabs() {
   }

   static String key() {
      String k = Config.get().elevenKey;
      if (k != null && !k.isBlank()) {
         return k.trim();
      } else {
         String env = System.getenv("ELEVENLABS_API_KEY");
         return env == null ? "" : env.trim();
      }
   }

   private static String premade(String type) {
      return switch (type) {
         case "man" -> "JBFqnCBsd6RMkjVDRZzb";
         case "elder" -> "pqHfZKP75CvOlQylNhV4";
         case "child" -> "jBpfuIE2acCO8z3wKNLl";
         default -> "EXAVITQu4vr4xnSDxMaL";
      };
   }

   static String say(String text, String language, boolean slow) throws Exception {
      String key = key();
      if (key.isEmpty()) {
         return "nokey";
      } else {
         Config c = Config.get();
         String voice = c.elevenVoice != null && !c.elevenVoice.isBlank() ? c.elevenVoice.trim() : premade(c.voiceType);
         Path cache = Platform.I.configDir().resolve("speakit").resolve("voice-cache").resolve("elevenlabs");
         Files.createDirectories(cache);
         Path wav = cache.resolve(Piper.sha256(voice + "|" + language + "|" + slow + "|" + text).substring(0, 32) + ".wav");
         if (!Files.exists(wav)) {
            JsonObject body = new JsonObject();
            body.addProperty("text", text);
            body.addProperty("model_id", "eleven_flash_v2_5");
            body.addProperty("language_code", language.equals("no") ? "no" : language);
            JsonObject settings = new JsonObject();
            settings.addProperty("speed", slow ? 0.7 : 0.95);
            body.add("voice_settings", settings);
            HttpRequest req = HttpRequest.newBuilder(
                  URI.create("https://api.elevenlabs.io/v1/text-to-speech/" + URLEncoder.encode(voice, StandardCharsets.UTF_8) + "?output_format=pcm_22050")
               )
               .timeout(Duration.ofSeconds(30L))
               .header("xi-api-key", key)
               .header("Content-Type", "application/json")
               .POST(BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
               .build();
            HttpResponse<byte[]> res = HTTP.send(req, BodyHandlers.ofByteArray());
            if (res.statusCode() != 200) {
               String msg = new String(res.body(), StandardCharsets.UTF_8);
               Speakit.LOGGER.warn("ElevenLabs answered {}: {}", res.statusCode(), msg.length() > 300 ? msg.substring(0, 300) : msg);
               return res.statusCode() == 401 ? "badkey" : (res.statusCode() != 429 && !msg.contains("quota") ? "error" : "quota");
            }

            Path part = Files.createTempFile(cache, "say", ".wav");
            Files.write(part, WavPlayer.wav(res.body(), 22050));
            Files.move(part, wav, StandardCopyOption.REPLACE_EXISTING);
         }

         WavPlayer.play(wav);
         return "";
      }
   }
}
