package com.speakit.client;

import com.speakit.Config;
import com.speakit.Speakit;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

public final class DownloadAsk {
   private static volatile DownloadAsk.Request pending;
   private static volatile boolean showing;
   private static volatile boolean quiet;

   private DownloadAsk() {
   }

   public static boolean allowed() {
      return Config.get().modelConsent;
   }

   public static void need(DownloadAsk.Request r) {
      if (!quiet && pending == null) {
         pending = r;
      }
   }

   public static void reset() {
      quiet = false;
      pending = null;
      showing = false;
   }

   static void tick(Minecraft mc) {
      DownloadAsk.Request r = pending;
      if (r != null && !showing && mc.player != null && ClientCompat.currentScreen(mc) == null) {
         showing = true;
         String host = URI.create(r.url()).getHost();
         String text = I18n.get("speakit.download_ask.text", new Object[]{I18n.get("speakit.lang." + r.language(), new Object[0]), r.size(), host});
         ClientCompat.openScreen(
            mc,
            new AskScreen(
               Component.translatable("speakit.download_ask.title"),
               text,
               List.of(
                  new AskScreen.Choice(Component.translatable("speakit.download_ask.yes"), () -> {
                     Config c = Config.get();
                     c.modelConsent = true;
                     Config.save(c);
                     done(mc);
                  }),
                  new AskScreen.Choice(
                     Component.translatable("speakit.download_ask.self"),
                     () -> {
                        quiet = true;

                        try {
                           Files.createDirectories(r.folder());
                        } catch (Exception var3x) {
                           Speakit.LOGGER.warn("Could not make the model folder: {}", var3x.toString());
                        }

                        mc.keyboardHandler.setClipboard(r.url());
                        ClientCompat.openLink(r.url());
                        ClientCompat.openLink(r.folder().toUri().toString());
                        done(mc);
                        SpeakitClient.message(
                           Component.translatable("speakit.chat.model_self", new Object[]{r.fileName(), r.folder().toAbsolutePath().toString()}), false
                        );
                     }
                  ),
                  new AskScreen.Choice(Component.translatable("speakit.download_ask.later"), () -> {
                     quiet = true;
                     done(mc);
                     SpeakitClient.message(Component.translatable("speakit.chat.model_later"), false);
                  })
               )
            )
         );
      }
   }

   private static void done(Minecraft mc) {
      pending = null;
      showing = false;
      ClientCompat.openScreen(mc, null);
   }

   public static record Request(String language, String url, String size, Path folder, String fileName) {
   }
}
