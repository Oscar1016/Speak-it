package com.speakit.client;

import com.speakit.Config;
import com.speakit.Speakit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.TargetDataLine;
import javax.sound.sampled.DataLine.Info;

public final class Microphone {
   public static final AudioFormat FORMAT = new AudioFormat(16000.0F, 16, 1, true, false);
   private static Microphone.Source line;
   private static Thread reader;
   public static volatile float level;
   public static volatile boolean deadSilent;
   private static final int DEAD_CHUNKS = 20;
   private static final boolean LINUX = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux");

   private Microphone() {
   }

   public static List<String> devices() {
      List<String> names = new ArrayList<>();

      for (String al : OpenAlMicrophone.devices()) {
         if (al != null && !al.isBlank() && !names.contains(al)) {
            names.add(al);
         }
      }

      Info info = new Info(TargetDataLine.class, FORMAT);

      for (javax.sound.sampled.Mixer.Info mi : AudioSystem.getMixerInfo()) {
         try {
            if (AudioSystem.getMixer(mi).isLineSupported(info)) {
               String name = mi.getName();
               boolean dup = names.stream().anyMatch(existing -> {
                  String clean = existing.startsWith("OpenAL Soft on ") ? existing.substring("OpenAL Soft on ".length()) : existing;
                  return clean.equals(name) || clean.startsWith(name) || name.startsWith(clean);
               });
               if (!dup && !names.contains(name)) {
                  names.add(name);
               }
            }
         } catch (SecurityException | IllegalArgumentException var7) {
         }
      }

      return names;
   }

   private static TargetDataLine openLine(String chosen) throws LineUnavailableException {
      Info info = new Info(TargetDataLine.class, FORMAT);
      if (chosen != null && !chosen.isBlank()) {
         for (javax.sound.sampled.Mixer.Info mi : AudioSystem.getMixerInfo()) {
            if (mi.getName().equals(chosen)) {
               try {
                  Mixer mixer = AudioSystem.getMixer(mi);
                  if (mixer.isLineSupported(info)) {
                     return (TargetDataLine)mixer.getLine(info);
                  }
               } catch (IllegalArgumentException | SecurityException | LineUnavailableException var7) {
                  return null;
               }
            }
         }

         return null;
      }

      return (TargetDataLine)AudioSystem.getLine(info);
   }

   public static synchronized boolean isOpen() {
      return line != null;
   }

   public static synchronized boolean start(BiConsumer<byte[], Integer> sink) {
      return start(Config.get().microphone, sink);
   }

   public static synchronized boolean start(String device, BiConsumer<byte[], Integer> sink) {
      stop();
      Microphone.Source source = openSource(device);
      if (source == null && device != null && !device.isBlank()) {
         Speakit.LOGGER.warn("Chosen microphone not available, falling back to system default: {}", device);
         source = openSource("");
      }

      if (source == null) {
         return false;
      } else {
         line = source;
         Microphone.Source src = source;
         deadSilent = false;
         reader = new Thread(() -> {
            try {
               byte[] chunk = new byte[3200];
               int zeroChunks = 0;

               while (src.running()) {
                  int n = src.read(chunk);
                  if (n > 0) {
                     level = rms(chunk, n);
                     if (zeroChunks >= 0) {
                        zeroChunks = allZero(chunk, n) ? zeroChunks + 1 : -1;
                        deadSilent = zeroChunks >= 20;
                     }

                     if (Speaker.busy()) {
                        Arrays.fill(chunk, 0, n, (byte)0);
                     }

                     Echo.record(chunk, n);

                     try {
                        sink.accept(chunk, n);
                     } catch (RuntimeException var9) {
                        Speakit.LOGGER.warn("Speech engine failed on a chunk: {}", var9.toString());
                     }
                  }
               }
            } finally {
               src.release();
               level = 0.0F;
            }
         }, "speakit-mic");
         reader.setDaemon(true);
         reader.start();
         return true;
      }
   }

   private static Microphone.Source openSource(String device) {
      boolean hasDevice = device != null && !device.isBlank();
      boolean alFirst = hasDevice ? OpenAlMicrophone.devices().contains(device) : preferOpenAl();
      Microphone.Source source;
      if (alFirst) {
         source = OpenAlMicrophone.open(device);
         if (source == null) {
            source = openJava(device);
         } else {
            Speakit.LOGGER.info("Microphone opened through OpenAL");
         }
      } else {
         source = openJava(device);
         if (source == null) {
            source = OpenAlMicrophone.open(device);
            if (source != null) {
               Speakit.LOGGER.info("Microphone opened through OpenAL");
            }
         }
      }

      return source;
   }

   private static boolean preferOpenAl() {
      return Boolean.getBoolean("speakit.openalMic")
         ? true
         : !Boolean.getBoolean("speakit.javaMic") && !OpenAlMicrophone.devices().isEmpty();
   }

   private static Microphone.Source openJava(String device) {
      TargetDataLine h = null;

      try {
         h = openLine(device);
         if (h == null) {
            return null;
         }

         h.open(FORMAT);
         h.start();
         final TargetDataLine l = h;
         return new Microphone.Source() {
            @Override
            public int read(byte[] chunk) {
               return l.read(chunk, 0, chunk.length);
            }

            @Override
            public boolean running() {
               return l.isOpen();
            }

            @Override
            public void stop() {
               l.stop();
               l.flush();
               l.close();
            }

            @Override
            public void release() {
               l.close();
            }
         };
      } catch (IllegalArgumentException | SecurityException | LineUnavailableException var3) {
         Speakit.LOGGER.warn("Could not open the microphone: {}", var3.getMessage());
         if (h != null) {
            h.close();
         }

         return null;
      }
   }

   public static synchronized void stop() {
      if (line != null) {
         line.stop();
         line = null;

         try {
            reader.join(300L);
         } catch (InterruptedException var1) {
            Thread.currentThread().interrupt();
         }

         reader = null;
         level = 0.0F;
         deadSilent = false;
      }
   }

   private static boolean allZero(byte[] pcm, int n) {
      for (int i = 0; i < n; i++) {
         if (pcm[i] != 0) {
            return false;
         }
      }

      return true;
   }

   public static String silentKey() {
      return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac") ? "speakit.mic.silent_mac" : "speakit.mic.silent";
   }

   static float rms(byte[] pcm, int n) {
      double t = 0.0;
      int samples = n / 2;

      for (int i = 0; i < samples; i++) {
         short s = (short)(pcm[2 * i] & 255 | pcm[2 * i + 1] << 8);
         t += (double)s * (double)s;
      }

      return (float)Math.min(1.0, Math.sqrt(t / (double)Math.max(1, samples)) / 3000.0);
   }

   interface Source {
      int read(byte[] var1);

      boolean running();

      void stop();

      void release();
   }
}
