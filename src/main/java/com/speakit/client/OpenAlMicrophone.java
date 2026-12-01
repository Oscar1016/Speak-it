package com.speakit.client;

import com.speakit.Speakit;
import java.nio.ByteBuffer;
import java.util.List;
import org.lwjgl.BufferUtils;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALC11;
import org.lwjgl.openal.ALUtil;

final class OpenAlMicrophone implements Microphone.Source {
   private static final int SAMPLES = 1600;
   private final long device;
   private final ByteBuffer buffer = BufferUtils.createByteBuffer(3200);
   private volatile boolean running = true;

   private OpenAlMicrophone(long device) {
      this.device = device;
   }

   static List<String> devices() {
      try {
         List<String> list = ALUtil.getStringList(0L, 784);
         return list == null ? List.of() : list;
      } catch (Throwable var1) {
         return List.of();
      }
   }

   static OpenAlMicrophone open() {
      return open("");
   }

   static OpenAlMicrophone open(String name) {
      try {
         long d = 0L;
         if (name != null && !name.isBlank() && devices().contains(name)) {
            d = ALC11.alcCaptureOpenDevice(name, 16000, 4353, 16000);
            if (d == 0L) {
               Speakit.LOGGER.warn("OpenAL microphone {} did not open, using the default", name);
            }
         }

         if (d == 0L) {
            d = ALC11.alcCaptureOpenDevice((CharSequence)null, 16000, 4353, 16000);
         }

         if (d == 0L) {
            return null;
         } else {
            ALC11.alcCaptureStart(d);
            return new OpenAlMicrophone(d);
         }
      } catch (Throwable var3) {
         Speakit.LOGGER.warn("OpenAL capture unavailable: {}", var3.toString());
         return null;
      }
   }

   @Override
   public int read(byte[] chunk) {
      while (this.running) {
         int ready = ALC10.alcGetInteger(this.device, 786);
         if (ready >= 1600) {
            this.buffer.clear();
            ALC11.alcCaptureSamples(this.device, this.buffer, 1600);
            int n = Math.min(chunk.length, 3200);
            this.buffer.get(chunk, 0, n);
            return n;
         }

         try {
            Thread.sleep(20L);
         } catch (InterruptedException var4) {
            Thread.currentThread().interrupt();
            return -1;
         }
      }

      return -1;
   }

   @Override
   public boolean running() {
      return this.running;
   }

   @Override
   public void stop() {
      this.running = false;
   }

   @Override
   public void release() {
      ALC11.alcCaptureStop(this.device);
      ALC11.alcCaptureCloseDevice(this.device);
   }
}
