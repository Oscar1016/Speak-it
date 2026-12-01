package com.speakit.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.speakit.Config;
import com.speakit.Speakit;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.ClickEvent.Action;

final class UpdateNotice {
   static final String FEED = "https://spicesfire.com/sayit/updates.json";
   static final String PAGE = "https://spicesfire.com/sayit/#download";
   private static boolean checked;

   private UpdateNotice() {
   }

   static String version() {
      try {
         String var1;
         try (InputStream in = UpdateNotice.class.getResourceAsStream("/assets/speakit/version.txt")) {
            var1 = in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
         }

         return var1;
      } catch (Exception var5) {
         return "";
      }
   }

   static void check() {
      if (!checked && Config.get().updateNotice) {
         checked = true;
         String mine = version();
         if (!mine.isEmpty() && !mine.contains("$")) {
            Thread t = new Thread(
               () -> {
                  try {
                     HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).build();
                     HttpResponse<String> res = http.send(
                        HttpRequest.newBuilder(URI.create("https://spicesfire.com/sayit/updates.json"))
                           .timeout(Duration.ofSeconds(8L))
                           .header("User-Agent", "Speakit/" + mine)
                           .GET()
                           .build(),
                        BodyHandlers.ofString()
                     );
                     if (res.statusCode() != 200) {
                        return;
                     }

                     JsonArray all = JsonParser.parseString(res.body()).getAsJsonObject().getAsJsonArray("updates");
                     JsonObject last = all.get(all.size() - 1).getAsJsonObject();
                     String newest = last.get("version").getAsString();
                     if (newer(newest, mine)) {
                        String title = last.has("title") ? last.get("title").getAsString() : "";
                        Minecraft.getInstance()
                           .execute(
                              () -> SpeakitClient.message(
                                    Component.translatable("speakit.update.available", new Object[]{newest, title})
                                       .append(" ")
                                       .append(Component.translatable("speakit.update.link").withStyle(link())),
                                    false
                                 )
                           );
                     }
                  } catch (Exception var7) {
                     Speakit.LOGGER.debug("Update check skipped: {}", var7.toString());
                  }
               },
               "speakit-update-check"
            );
            t.setDaemon(true);
            t.start();
         }
      }
   }

   private static Style link() {
      ClickEvent open = new ClickEvent(Action.OPEN_URL, "https://spicesfire.com/sayit/#download");
      return Style.EMPTY.withClickEvent(open).withUnderlined(true).withColor(ChatFormatting.AQUA);
   }

   static boolean newer(String a, String b) {
      String[] x = a.split("[^0-9]+");
      String[] y = b.split("[^0-9]+");

      for (int i = 0; i < Math.max(x.length, y.length); i++) {
         int p = i < x.length ? num(x[i]) : 0;
         int q = i < y.length ? num(y[i]) : 0;
         if (p != q) {
            return p > q;
         }
      }

      return false;
   }

   private static int num(String s) {
      try {
         return Integer.parseInt(s.replaceAll("\\D", ""));
      } catch (NumberFormatException var2) {
         return 0;
      }
   }
}
