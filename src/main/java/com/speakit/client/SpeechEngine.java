package com.speakit.client;

import com.speakit.Languages;
import java.util.List;
import java.util.function.Consumer;

public interface SpeechEngine {
   boolean ready();

   String statusKey();

   default String statusArg() {
      return "";
   }

   default void prepare(String language) {
   }

   void begin(SpeechEngine.Request var1);

   void feed(byte[] var1, int var2);

   void end();

   static SpeechEngine forConfig(String engine, String language) {
      return (SpeechEngine)(switch (engine) {
         case "groq" -> WhisperEngine.INSTANCE;
         case "typing" -> SpeechEngine.TypingOnly.INSTANCE;
         default -> {
            Languages.Lang l = Languages.of(language);
            yield l.voskModel().isEmpty() && !l.whisperModel().isEmpty() ? LocalWhisperEngine.INSTANCE : VoskEngine.INSTANCE;
         }
      });
   }

   public static record Guess(String text, double confidence) {
   }

   public static record Request(String language, String target, List<String> alternatives, Consumer<SpeechEngine.Guess> sink) {
   }

   public static final class TypingOnly implements SpeechEngine {
      static final SpeechEngine.TypingOnly INSTANCE = new SpeechEngine.TypingOnly();

      @Override
      public boolean ready() {
         return false;
      }

      @Override
      public String statusKey() {
         return "speakit.hud.typing_only";
      }

      @Override
      public void begin(SpeechEngine.Request request) {
      }

      @Override
      public void feed(byte[] pcm, int length) {
      }

      @Override
      public void end() {
      }
   }
}
