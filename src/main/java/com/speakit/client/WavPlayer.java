package com.speakit.client;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Path;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.DataLine.Info;

final class WavPlayer {
   private WavPlayer() {
   }

   static void play(Path wav) throws Exception {
      play(wav, 1.0F);
   }

   static void play(Path wav, float pitch) throws Exception {
      try (AudioInputStream in = AudioSystem.getAudioInputStream(wav.toFile())) {
         AudioFormat o = in.getFormat();
         AudioFormat f = new AudioFormat(
            o.getEncoding(), o.getSampleRate() * pitch, o.getSampleSizeInBits(), o.getChannels(), o.getFrameSize(), o.getFrameRate() * pitch, o.isBigEndian()
         );
         SourceDataLine line = (SourceDataLine)AudioSystem.getLine(new Info(SourceDataLine.class, f));
         line.open(f);
         line.start();
         byte[] buf = new byte[8192];

         int n;
         while ((n = in.read(buf)) > 0) {
            line.write(buf, 0, n);
         }

         line.drain();
         line.close();
      }
   }

   static byte[] wav(byte[] pcm, int rate) {
      ByteBuffer b = ByteBuffer.allocate(44 + pcm.length).order(ByteOrder.LITTLE_ENDIAN);
      b.put("RIFF".getBytes()).putInt(36 + pcm.length).put("WAVE".getBytes());
      b.put("fmt ".getBytes()).putInt(16).putShort((short)1).putShort((short)1).putInt(rate).putInt(rate * 2).putShort((short)2).putShort((short)16);
      b.put("data".getBytes()).putInt(pcm.length).put(pcm);
      return b.array();
   }
}
