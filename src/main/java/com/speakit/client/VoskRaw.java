package com.speakit.client;

import com.sun.jna.Function;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import org.vosk.LibVosk;

final class VoskRaw implements AutoCloseable {
   private static NativeLibrary library;
   private Pointer handle;

   VoskRaw(Pointer model, String grammar) {
      this.handle = grammar == null
         ? fn("vosk_recognizer_new").invokePointer(new Object[]{model, 16000.0F})
         : fn("vosk_recognizer_new_grm").invokePointer(new Object[]{model, 16000.0F, utf8(grammar)});
      if (this.handle == null) {
         throw new IllegalStateException("Vosk could not create a recognizer");
      }
   }

   static void ensureLoaded() {
      fn("vosk_model_new");
   }

   static Pointer loadModel(String dir) {
      fn("vosk_set_log_level").invokeVoid(new Object[]{-1});
      Pointer m = fn("vosk_model_new").invokePointer(new Object[]{utf8(dir)});
      if (m == null) {
         throw new IllegalStateException("Vosk could not load the model in " + dir);
      } else {
         return m;
      }
   }

   static void freeModel(Pointer model) {
      fn("vosk_model_free").invokeVoid(new Object[]{model});
   }

   static boolean known(Pointer model, String word) {
      return fn("vosk_model_find_word").invokeInt(new Object[]{model, utf8(word)}) >= 0;
   }

   void setWords(boolean on) {
      fn("vosk_recognizer_set_words").invokeVoid(new Object[]{this.handle, on ? 1 : 0});
   }

   boolean accept(byte[] pcm, int length) {
      return fn("vosk_recognizer_accept_waveform").invokeInt(new Object[]{this.handle, pcm, length}) != 0;
   }

   String result() {
      return text(fn("vosk_recognizer_result").invokePointer(new Object[]{this.handle}));
   }

   String partialResult() {
      return text(fn("vosk_recognizer_partial_result").invokePointer(new Object[]{this.handle}));
   }

   @Override
   public void close() {
      if (this.handle != null) {
         fn("vosk_recognizer_free").invokeVoid(new Object[]{this.handle});
         this.handle = null;
      }
   }

   private static String text(Pointer p) {
      return p == null ? "" : p.getString(0L, StandardCharsets.UTF_8.name());
   }

   private static byte[] utf8(String s) {
      byte[] b = s.getBytes(StandardCharsets.UTF_8);
      byte[] z = new byte[b.length + 1];
      System.arraycopy(b, 0, z, 0, b.length);
      return z;
   }

   private static synchronized Function fn(String name) {
      if (library == null) {
         if (Platform.isWindows()) {
            try {
               Class.forName(LibVosk.class.getName(), true, LibVosk.class.getClassLoader());
            } catch (ClassNotFoundException var2) {
               throw new IllegalStateException(var2);
            }
         }

         library = NativeLibrary.getInstance(Platform.isWindows() ? "libvosk" : "vosk", Collections.singletonMap("classloader", LibVosk.class.getClassLoader()));
      }

      return library.getFunction(name);
   }
}
