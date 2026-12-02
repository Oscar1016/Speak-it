package com.speakit;

import com.speakit.platform.ModPacket;
import com.speakit.platform.ModPacketType;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;

public final class Packets {
   public static final int FEATURES_ID = -2026;
   public static final int PASS_SCORE_ID = -2027;
   public static final int UNLOCK_ID = -2028;
   public static final int EXAM_ID = -2029;
   public static final int SERVER_132_ID = -2030;
   public static final int EXAM = 2;

   private Packets() {
   }

   static <T extends ModPacket> ModPacketType<T> type(String name, BiConsumer<FriendlyByteBuf, T> writer, Function<FriendlyByteBuf, T> reader) {
      return new ModPacketType<>(new Type(Speakit.id(name)), StreamCodec.of((buf, v) -> writer.accept(buf, (T)v), reader::apply));
   }

   public static record AskLanguage(int unused) implements ModPacket {
      public static final ModPacketType<Packets.AskLanguage> TYPE = Packets.type("ask_language", (b, p) -> p.write(b), Packets.AskLanguage::read);

      public void write(FriendlyByteBuf b) {
         b.writeVarInt(this.unused);
      }

      static Packets.AskLanguage read(FriendlyByteBuf b) {
         return new Packets.AskLanguage(b.readVarInt());
      }

      public Type<? extends CustomPacketPayload> type() {
         return TYPE.type();
      }
   }

   public static record Cancel(int id) implements ModPacket {
      public static final ModPacketType<Packets.Cancel> TYPE = Packets.type("cancel", (b, p) -> p.write(b), Packets.Cancel::read);

      public void write(FriendlyByteBuf b) {
         b.writeVarInt(this.id);
      }

      static Packets.Cancel read(FriendlyByteBuf b) {
         return new Packets.Cancel(b.readVarInt());
      }

      public Type<? extends CustomPacketPayload> type() {
         return TYPE.type();
      }
   }

   public static record Challenge(int id, String kind, String subject, String arg, int seconds, int passScore) implements ModPacket {
      public static final ModPacketType<Packets.Challenge> TYPE = Packets.type("challenge", (b, p) -> p.write(b), Packets.Challenge::read);

      public void write(FriendlyByteBuf b) {
         b.writeVarInt(this.id);
         b.writeUtf(this.kind);
         b.writeUtf(this.subject);
         b.writeUtf(this.arg);
         b.writeVarInt(this.seconds);
         b.writeVarInt(this.passScore);
      }

      static Packets.Challenge read(FriendlyByteBuf b) {
         return new Packets.Challenge(b.readVarInt(), b.readUtf(), b.readUtf(), b.readUtf(), b.readVarInt(), b.readVarInt());
      }

      public Type<? extends CustomPacketPayload> type() {
         return TYPE.type();
      }
   }

   public static record ChooseLanguage(String code) implements ModPacket {
      public static final ModPacketType<Packets.ChooseLanguage> TYPE = Packets.type("choose_language", (b, p) -> p.write(b), Packets.ChooseLanguage::read);

      public void write(FriendlyByteBuf b) {
         b.writeUtf(this.code, 16);
      }

      static Packets.ChooseLanguage read(FriendlyByteBuf b) {
         return new Packets.ChooseLanguage(b.readUtf(16));
      }

      public Type<? extends CustomPacketPayload> type() {
         return TYPE.type();
      }
   }

   public static record Crown(String player) implements ModPacket {
      public static final ModPacketType<Packets.Crown> TYPE = Packets.type("crown", (b, p) -> p.write(b), Packets.Crown::read);

      public void write(FriendlyByteBuf b) {
         b.writeUtf(this.player, 64);
      }

      static Packets.Crown read(FriendlyByteBuf b) {
         return new Packets.Crown(b.readUtf(64));
      }

      public Type<? extends CustomPacketPayload> type() {
         return TYPE.type();
      }
   }

   public static record Practice(int unused, String word) implements ModPacket {
      public static final ModPacketType<Packets.Practice> TYPE = Packets.type("practice", (b, p) -> p.write(b), Packets.Practice::read);

      public void write(FriendlyByteBuf b) {
         b.writeVarInt(this.unused);
         b.writeUtf(this.word);
      }

      static Packets.Practice read(FriendlyByteBuf b) {
         return new Packets.Practice(b.readVarInt(), b.readUtf());
      }

      public Type<? extends CustomPacketPayload> type() {
         return TYPE.type();
      }
   }

   public static record ProgressReply(int status, byte[] data) implements ModPacket {
      public static final ModPacketType<Packets.ProgressReply> TYPE = Packets.type("progress_reply", (b, p) -> p.write(b), Packets.ProgressReply::read);

      public void write(FriendlyByteBuf b) {
         b.writeVarInt(this.status);
         b.writeByteArray(this.data);
      }

      static Packets.ProgressReply read(FriendlyByteBuf b) {
         return new Packets.ProgressReply(b.readVarInt(), b.readByteArray(1000000));
      }

      public Type<? extends CustomPacketPayload> type() {
         return TYPE.type();
      }
   }

   public static record ProgressRequest(boolean load, byte[] data) implements ModPacket {
      public static final ModPacketType<Packets.ProgressRequest> TYPE = Packets.type("progress_request", (b, p) -> p.write(b), Packets.ProgressRequest::read);

      public void write(FriendlyByteBuf b) {
         b.writeBoolean(this.load);
         b.writeByteArray(this.data);
      }

      static Packets.ProgressRequest read(FriendlyByteBuf b) {
         return new Packets.ProgressRequest(b.readBoolean(), b.readByteArray(40000));
      }

      public Type<? extends CustomPacketPayload> type() {
         return TYPE.type();
      }
   }

   public static record Result(int id, int score, String heard) implements ModPacket {
      public static final ModPacketType<Packets.Result> TYPE = Packets.type("result", (b, p) -> p.write(b), Packets.Result::read);

      public void write(FriendlyByteBuf b) {
         b.writeVarInt(this.id);
         b.writeVarInt(this.score);
         b.writeUtf(this.heard, 256);
      }

      static Packets.Result read(FriendlyByteBuf b) {
         return new Packets.Result(b.readVarInt(), b.readVarInt(), b.readUtf(256));
      }

      public Type<? extends CustomPacketPayload> type() {
         return TYPE.type();
      }
   }

   public static record SetCrown(boolean wear, int level) implements ModPacket {
      public static final ModPacketType<Packets.SetCrown> TYPE = Packets.type("set_crown", (b, p) -> p.write(b), Packets.SetCrown::read);

      public void write(FriendlyByteBuf b) {
         b.writeBoolean(this.wear);
         b.writeVarInt(this.level);
      }

      static Packets.SetCrown read(FriendlyByteBuf b) {
         return new Packets.SetCrown(b.readBoolean(), b.readVarInt());
      }

      public Type<? extends CustomPacketPayload> type() {
         return TYPE.type();
      }
   }

   public static record SetPause(boolean paused) implements ModPacket {
      public static final ModPacketType<Packets.SetPause> TYPE = Packets.type("set_pause", (b, p) -> p.write(b), Packets.SetPause::read);

      public void write(FriendlyByteBuf b) {
         b.writeBoolean(this.paused);
      }

      static Packets.SetPause read(FriendlyByteBuf b) {
         return new Packets.SetPause(b.readBoolean());
      }

      public Type<? extends CustomPacketPayload> type() {
         return TYPE.type();
      }
   }

   public static record SetPenalty(String penalty, boolean rewards, int strikes) implements ModPacket {
      public static final ModPacketType<Packets.SetPenalty> TYPE = Packets.type("set_penalty", (b, p) -> p.write(b), Packets.SetPenalty::read);

      public void write(FriendlyByteBuf b) {
         b.writeUtf(this.penalty, 16);
         b.writeBoolean(this.rewards);
         b.writeVarInt(this.strikes);
      }

      static Packets.SetPenalty read(FriendlyByteBuf b) {
         return new Packets.SetPenalty(b.readUtf(16), b.readBoolean(), b.readVarInt());
      }

      public Type<? extends CustomPacketPayload> type() {
         return TYPE.type();
      }
   }

   public static record SetRules(int wordSeconds, String extraPenalty, String repeat, int lookChance, boolean reviews, boolean trades, boolean creatureLock)
      implements ModPacket {
      public static final ModPacketType<Packets.SetRules> TYPE = Packets.type("set_rules", (b, p) -> p.write(b), Packets.SetRules::read);

      public void write(FriendlyByteBuf b) {
         b.writeVarInt(this.wordSeconds);
         b.writeUtf(this.extraPenalty, 16);
         b.writeUtf(this.repeat, 16);
         b.writeVarInt(this.lookChance);
         b.writeBoolean(this.reviews);
         b.writeBoolean(this.trades);
         b.writeBoolean(this.creatureLock);
      }

      static Packets.SetRules read(FriendlyByteBuf b) {
         return new Packets.SetRules(b.readVarInt(), b.readUtf(16), b.readUtf(16), b.readVarInt(), b.readBoolean(), b.readBoolean(), b.readBoolean());
      }

      public Type<? extends CustomPacketPayload> type() {
         return TYPE.type();
      }
   }

   public static record Sync(
      String language,
      List<String> words,
      List<Integer> scores,
      List<Long> due,
      List<Integer> steps,
      int sentences,
      int lost,
      int streak,
      int level,
      List<String> mobs,
      List<Integer> goals
   ) implements ModPacket {
      public static final ModPacketType<Packets.Sync> TYPE = Packets.type("sync", (b, p) -> p.write(b), Packets.Sync::read);

      public void write(FriendlyByteBuf b) {
         b.writeUtf(this.language);
         b.writeVarInt(this.words.size());

         for (int i = 0; i < this.words.size(); i++) {
            b.writeUtf(this.words.get(i));
            b.writeVarInt(this.scores.get(i));
            b.writeLong(this.due.get(i));
            b.writeVarInt(this.steps.get(i));
         }

         b.writeVarInt(this.sentences);
         b.writeVarInt(this.lost);
         b.writeVarInt(this.streak);
         b.writeVarInt(this.level);
         b.writeVarInt(this.mobs.size());

         for (String m : this.mobs) {
            b.writeUtf(m);
         }

         for (int g = 0; g < 3; g++) {
            b.writeVarInt(this.goals.get(g) + 1);
         }
      }

      static Packets.Sync read(FriendlyByteBuf b) {
         String language = b.readUtf();
         int n = b.readVarInt();
         List<String> w = new ArrayList<>(n);
         List<Integer> s = new ArrayList<>(n);
         List<Long> d = new ArrayList<>(n);
         List<Integer> st = new ArrayList<>(n);

         for (int i = 0; i < n; i++) {
            w.add(b.readUtf());
            s.add(b.readVarInt());
            d.add(b.readLong());
            st.add(b.readVarInt());
         }

         int sentences = b.readVarInt();
         int lost = b.readVarInt();
         int streak = b.readVarInt();
         int level = b.readVarInt();
         int m = b.readVarInt();
         List<String> mobs = new ArrayList<>(m);

         for (int i = 0; i < m; i++) {
            mobs.add(b.readUtf());
         }

         List<Integer> goals = List.of(b.readVarInt() - 1, b.readVarInt() - 1, b.readVarInt() - 1);
         return new Packets.Sync(language, w, s, d, st, sentences, lost, streak, level, mobs, goals);
      }

      public Type<? extends CustomPacketPayload> type() {
         return TYPE.type();
      }
   }
}
