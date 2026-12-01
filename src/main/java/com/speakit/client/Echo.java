package com.speakit.client;

import com.speakit.Speakit;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class Echo {
   private static final int RATE = 16000;
   private static final byte[] RING = new byte[256000];
   private static int ringPos;
   private static boolean ringFull;
   private static volatile byte[] answer;
   private static volatile String word = "";
   private static volatile String language = "";
   static volatile boolean playing;

   private Echo() {
   }

   static synchronized void reset() {
      ringPos = 0;
      ringFull = false;
   }

   static synchronized void record(byte[] chunk, int n) {
      int i = 0;

      while (i < n) {
         int part = Math.min(n - i, RING.length - ringPos);
         System.arraycopy(chunk, i, RING, ringPos, part);
         ringPos = (ringPos + part) % RING.length;
         ringFull = ringFull | ringPos == 0;
         i += part;
      }
   }

   static void keep(String target, String lang) {
      byte[] all;
      synchronized (Echo.class) {
         if (!ringFull && ringPos == 0) {
            return;
         }

         all = new byte[ringFull ? RING.length : ringPos];
         if (ringFull) {
            System.arraycopy(RING, ringPos, all, 0, RING.length - ringPos);
            System.arraycopy(RING, 0, all, RING.length - ringPos, ringPos);
         } else {
            System.arraycopy(RING, 0, all, 0, ringPos);
         }
      }

      int step = 3200;
      int first = -1;
      int last = -1;

      for (int at = 0; at + step <= all.length; at += step) {
         if (Microphone.rms(Arrays.copyOfRange(all, at, at + step), step) > 0.12F) {
            if (first < 0) {
               first = at;
            }

            last = at + step;
         }
      }

      if (first >= 0) {
         int pad = 4800;
         first = Math.max(0, first - pad) & -2;
         last = Math.min(all.length, last + pad) & -2;
         answer = Arrays.copyOfRange(all, first, last);
         word = target;
         language = lang;
      }
   }

   public static void play() {
      byte[] a = answer;
      Minecraft mc = Minecraft.getInstance();
      if (a != null && !playing && !Speaker.busy()) {
         SpeakitClient.message(Component.translatable("speakit.echo.playing", new Object[]{word}), true);
         playing = true;
         String w = word;
         String lang = language;
         Thread t = new Thread(() -> {
            Path wav = null;

            try {
               wav = Files.createTempFile("speakit-echo", ".wav");
               Files.write(wav, WavPlayer.wav(a, 16000));
               WavPlayer.play(wav);
               Thread.sleep(500L);
            } catch (Exception var14) {
               Speakit.LOGGER.warn("Could not play the answer back: {}", var14.toString());
            } finally {
               playing = false;
               if (wav != null) {
                  try {
                     Files.deleteIfExists(wav);
                  } catch (Exception var13) {
                  }
               }
            }

            mc.execute(() -> Speaker.say(w, lang));
         }, "speakit-echo");
         t.setDaemon(true);
         t.start();
      } else {
         if (a == null) {
            SpeakitClient.message(Component.translatable("speakit.echo.none"), true);
         }
      }
   }
}
