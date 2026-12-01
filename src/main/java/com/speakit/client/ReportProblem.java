package com.speakit.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.speakit.Speakit;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class ReportProblem {
   static final String DISCORD = "https://discord.gg/TM4pNVUktW";
   private static final int MAX_BYTES = 8000000;
   private static volatile boolean busy;
   private static final int MAX_LINES = 20000;

   private ReportProblem() {
   }

   static void upload() {
      if (!busy) {
         busy = true;
         Minecraft mc = Minecraft.getInstance();
         Path log = mc.gameDirectory.toPath().resolve("logs").resolve("latest.log");
         String player = mc.getUser().getName();
         SpeakitClient.message(Component.translatable("speakit.report.sending").withStyle(ChatFormatting.GRAY), false);
         Thread t = new Thread(
            () -> {
               String url = null;

               try {
                  byte[] raw = Files.readAllBytes(log);
                  String text = StandardCharsets.UTF_8
                     .newDecoder()
                     .onMalformedInput(CodingErrorAction.REPLACE)
                     .onUnmappableCharacter(CodingErrorAction.REPLACE)
                     .decode(ByteBuffer.wrap(raw))
                     .toString();
                  String home = System.getProperty("user.home", "");
                  text = hide(text, home, "<home>");
                  text = hide(text, home.replace('\\', '/'), "<home>");
                  text = hide(text, player, "<player>");
                  text = hide(text, System.getProperty("user.name", ""), "<user>");
                  text = tail(text);
                  HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15L)).build();
                  HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.mclo.gs/1/log"))
                     .timeout(Duration.ofSeconds(30L))
                     .header("Content-Type", "application/x-www-form-urlencoded")
                     .POST(BodyPublishers.ofString("content=" + URLEncoder.encode(text, StandardCharsets.UTF_8)))
                     .build();
                  HttpResponse<String> res = http.send(req, BodyHandlers.ofString());
                  JsonObject o = JsonParser.parseString(res.body()).getAsJsonObject();
                  if (o.has("success") && o.get("success").getAsBoolean() && o.has("url")) {
                     url = o.get("url").getAsString();
                  } else {
                     Speakit.LOGGER.warn("mclo.gs did not take the log: {}", res.body());
                  }
               } catch (Exception var11) {
                  Speakit.LOGGER.warn("Could not upload the log: {}", var11.toString());
               }

               String link = url;
               mc.execute(
                  () -> {
                     busy = false;
                     if (link == null) {
                        SpeakitClient.message(Component.translatable("speakit.report.failed").withStyle(ChatFormatting.RED), false);
                     } else {
                        mc.keyboardHandler.setClipboard(link);
                        SpeakitClient.message(
                           Component.translatable("speakit.report.done", new Object[]{link, "https://discord.gg/TM4pNVUktW"})
                              .withStyle(ChatFormatting.GREEN),
                           false
                        );
                     }
                  }
               );
            },
            "speakit-report"
         );
         t.setDaemon(true);
         t.start();
      }
   }

   private static String hide(String text, String name, String with) {
      return name != null && name.length() >= 3 ? Pattern.compile(Pattern.quote(name), 2).matcher(text).replaceAll(Matcher.quoteReplacement(with)) : text;
   }

   private static String tail(String text) {
      String[] lines = text.split("\n", -1);
      int start = lines.length;
      int bytes = 0;

      for (int i = lines.length - 1; i >= Math.max(0, lines.length - 20000); start = i--) {
         bytes += lines[i].getBytes(StandardCharsets.UTF_8).length + 1;
         if (bytes > 8000000) {
            break;
         }
      }

      return String.join("\n", Arrays.asList(lines).subList(start, lines.length));
   }
}
