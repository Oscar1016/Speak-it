package com.speakit.client;

import java.io.ByteArrayOutputStream;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

final class UtteranceGate {
   private static final int PRE_ROLL = 3;
   private static final int SILENCE_END = 5;
   private static final int MAX_CHUNKS = 60;
   private static final int PARTIAL_EVERY = 10;
   private static final float MIN_SPEAK = 0.008F;
   private static final float MIN_QUIET = 0.005F;
   private final UtteranceGate.Sink sink;
   private final Deque<byte[]> preRoll = new ArrayDeque<>();
   private ByteArrayOutputStream utterance;
   private int chunks;
   private int silent;
   private float floor = 0.003F;

   UtteranceGate(UtteranceGate.Sink sink) {
      this.sink = sink;
   }

   void feed(byte[] pcm, int length) {
      float level = Microphone.rms(pcm, length);
      byte[] copy = Arrays.copyOf(pcm, length);
      if (this.utterance == null) {
         if (!(level > Math.max(0.008F, this.floor * 2.2F))) {
            this.floor = this.floor * 0.95F + level * 0.05F;
            this.preRoll.addLast(copy);
            if (this.preRoll.size() > 3) {
               this.preRoll.removeFirst();
            }

            return;
         }

         this.utterance = new ByteArrayOutputStream();

         for (byte[] b : this.preRoll) {
            this.utterance.writeBytes(b);
         }

         this.preRoll.clear();
         this.chunks = 0;
         this.silent = 0;
      }

      this.utterance.writeBytes(copy);
      this.chunks++;
      this.silent = level < Math.max(0.005F, this.floor * 1.5F) ? this.silent + 1 : 0;
      if (this.silent >= 5 || this.chunks >= 60) {
         this.sink.utterance(this.utterance.toByteArray(), true);
         this.utterance = null;
      } else if (this.chunks % 10 == 0) {
         this.sink.utterance(this.utterance.toByteArray(), false);
      }
   }

   void flush() {
      if (this.utterance != null && this.chunks > 3) {
         this.sink.utterance(this.utterance.toByteArray(), true);
      }

      this.utterance = null;
      this.preRoll.clear();
   }

   interface Sink {
      void utterance(byte[] var1, boolean var2);
   }
}
