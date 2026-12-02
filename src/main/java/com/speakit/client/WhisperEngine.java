package com.speakit.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.speakit.Config;
import com.speakit.Speakit;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.function.Consumer;

public final class WhisperEngine implements SpeechEngine {
   public static final WhisperEngine INSTANCE = new WhisperEngine();
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();
   private Consumer<SpeechEngine.Guess> sink;
   private String language = "en";
   private UtteranceGate gate;
   private volatile String lastError = "";

   private WhisperEngine() {
   }

   @Override
   public boolean ready() {
      return !Config.get().effectiveGroqKey().isEmpty();
   }

   @Override
   public String statusKey() {
      return this.ready() ? (this.lastError.isEmpty() ? "speakit.hud.listening" : "speakit.hud.groq_error") : "speakit.hud.no_key";
   }

   @Override
   public String statusArg() {
      return this.lastError;
   }

   @Override
   public synchronized void begin(SpeechEngine.Request request) {
      this.sink = request.sink();
      this.language = request.language();
      this.lastError = "";
      Consumer<SpeechEngine.Guess> to = this.sink;
      String lang = this.language;
      this.gate = new UtteranceGate((pcm, last) -> {
         if (last) {
            this.send(pcm, to, lang);
         }
      });
   }

   @Override
   public synchronized void feed(byte[] pcm, int length) {
      if (this.sink != null && this.gate != null) {
         this.gate.feed(pcm, length);
      }
   }

   @Override
   public synchronized void end() {
      if (this.gate != null) {
         this.gate.flush();
      }

      this.gate = null;
      this.sink = null;
   }

   private void send(byte[] pcm, Consumer<SpeechEngine.Guess> to, String lang) {
      String bound = "----speakit" + UUID.randomUUID();
      ByteArrayOutputStream b = new ByteArrayOutputStream();
      field(b, bound, "model", Config.get().groqModel);
      field(b, bound, "language", lang);
      field(b, bound, "temperature", "0");
      field(b, bound, "response_format", "json");
      write(b, "--" + bound + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"say.wav\"\r\nContent-Type: audio/wav\r\n\r\n");
      b.writeBytes(wav(pcm));
      write(b, "\r\n--" + bound + "--\r\n");
      HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.groq.com/openai/v1/audio/transcriptions"))
         .timeout(Duration.ofSeconds(20L))
         .header("Authorization", "Bearer " + Config.get().effectiveGroqKey())
         .header("Content-Type", "multipart/form-data; boundary=" + bound)
         .POST(BodyPublishers.ofByteArray(b.toByteArray()))
         .build();
      HTTP.sendAsync(req, BodyHandlers.ofString(StandardCharsets.UTF_8)).whenComplete((res, err) -> {
         if (err != null) {
            this.lastError = err.getClass().getSimpleName();
         } else if (res.statusCode() != 200) {
            this.lastError = "HTTP " + res.statusCode();
            Speakit.LOGGER.warn("Groq transcription failed: {} {}", res.statusCode(), res.body());
         } else {
            this.lastError = "";

            try {
               JsonObject o = JsonParser.parseString(res.body()).getAsJsonObject();
               String text = o.has("text") ? o.get("text").getAsString().trim() : "";
               if (!text.isEmpty()) {
                  to.accept(new SpeechEngine.Guess(text, -1.0));
               }
            } catch (RuntimeException var6x) {
               Speakit.LOGGER.warn("Unreadable Groq reply: {}", var6x.toString());
            }
         }
      });
   }

   private static void field(ByteArrayOutputStream b, String bound, String name, String value) {
      write(b, "--" + bound + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n" + value + "\r\n");
   }

   private static void write(ByteArrayOutputStream b, String s) {
      b.writeBytes(s.getBytes(StandardCharsets.UTF_8));
   }

   private static byte[] wav(byte[] pcm) {
      ByteBuffer b = ByteBuffer.allocate(44 + pcm.length).order(ByteOrder.LITTLE_ENDIAN);
      b.put("RIFF".getBytes()).putInt(36 + pcm.length).put("WAVE".getBytes());
      b.put("fmt ".getBytes()).putInt(16).putShort((short)1).putShort((short)1).putInt(16000).putInt(32000).putShort((short)2).putShort((short)16);
      b.put("data".getBytes()).putInt(pcm.length).put(pcm);
      return b.array();
   }
}
