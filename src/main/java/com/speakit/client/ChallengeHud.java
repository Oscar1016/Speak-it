package com.speakit.client;

import com.speakit.Config;
import com.speakit.Languages;
import com.speakit.Packets;
import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.resources.language.I18n;

public final class ChallengeHud {
   private static final int GOLD = -14006;
   private static final int GREEN = -10755203;
   private static final int RED = -42406;
   private static final int GRAY = -4671288;
   private static final int DIM = -7697766;
   private static final int PANEL = -803726810;
   private static final int BAR_BG = -13881794;
   private static final int READING = -7351297;
   private static final int FOCUS = -9637633;
   private static String missedKey = "";
   private static boolean[] missedCache;

   private ChallengeHud() {
   }

   public static void overScreen(Screen screen, GuiGraphics g) {
      Minecraft mc = Minecraft.getInstance();
      if (screen instanceof MerchantScreen
         && mc.player != null
         && ChallengeSession.current != null
         && ChallengeSession.prompt != null
         && ChallengeSession.current.kind().equals("trade")) {
         panel(g, mc, mc.font);
      }
   }

   public static void render(GuiGraphics g, DeltaTracker delta) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         Font font = mc.font;

         if (ChallengeSession.current != null && ChallengeSession.prompt != null) {
            panel(g, mc, font);
         } else if (Config.get().teacherFree && Teacher.reacting()) {
            int[] t = HudLayout.free(Config.get(), mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
            Teacher.draw(g, t[0], t[1]);
         } else {
            Teacher.draw(g, -1, 0);
         }

         ChallengeSession.Banner b = ChallengeSession.banner;
         if (b != null) {
            long age = System.currentTimeMillis() - b.shownAt();
            if (age > 2800L) {
               ChallengeSession.banner = null;
            } else {
               banner(g, mc, font, b);
            }
         }
      }
   }

   private static void panel(GuiGraphics g, Minecraft mc, Font font) {
      Packets.Challenge c = ChallengeSession.current;
      Words.Prompt p = ChallengeSession.prompt;
      boolean sentence = c.kind().equals("sentence");
      boolean sameLanguage = Words.gameIsTarget();
      float left = ChallengeSession.remaining();
      float frac = left / (float)Math.max(1, ChallengeSession.secondsTotal());
      boolean recall = Config.get().mode.equals("recall") && !sameLanguage;
      boolean tries = ChallengeSession.triesMode();
      float revealAt = ChallengeSession.mastery(c.subject()) == 3 ? 0.25F : 0.5F;
      boolean reveal = !recall || (tries ? ChallengeSession.triesLeft() < 3 : frac < revealAt);
      String big = reveal ? p.target() : hint(p.target());
      String small = sameLanguage ? "" : p.nativeText();
      String reading = reveal ? Romanizer.of(p.target(), Words.learning().code()) : null;
      if (reading == null) {
         reading = "";
      }

      float bigScale = sentence ? 1.0F : 1.5F;
      int screenW = mc.getWindow().getGuiScaledWidth();
      int textW = Math.max(Math.max((int)((float)ClientCompat.width(font, big) * bigScale), font.width(small)), font.width(reading));
      String langName = I18n.get("speakit.lang." + Words.learning().code(), new Object[0]);
      String label = I18n.get(
            sentence
               ? "speakit.hud.say_sentence"
               : (
                  c.kind().equals("practice")
                     ? "speakit.hud.practice"
                     : (
                        c.kind().equals("review")
                           ? "speakit.hud.review"
                           : (
                              c.kind().equals("race")
                                 ? "speakit.hud.race"
                                 : (
                                    c.kind().equals("trade")
                                       ? "speakit.hud.trade"
                                       : (
                                          c.kind().equals("number")
                                             ? "speakit.hud.say_number"
                                             : (c.kind().equals("color") ? "speakit.hud.say_color" : "speakit.hud.say_word")
                                       )
                                 )
                           )
                     )
               ),
            new Object[]{langName}
         )
         .toUpperCase(Locale.forLanguageTag(mc.getLanguageManager().getSelected().replace('_', '-')));
      String secs = tries ? "❤".repeat(ChallengeSession.triesLeft()) + "♡".repeat(3 - ChallengeSession.triesLeft()) : (int)Math.ceil((double)left) + "s";
      String listen = I18n.get("speakit.hud.listen", new Object[]{SpeakitClient.listenKeyName()});
      int x = 8;
      int y = 8;
      int w = Math.min(screenW - 16, Math.max(Math.max(200, textW + 44), 30 + font.width(label) + 12 + font.width(listen) + 6 + font.width(secs) + 6));
      List<String> quiz = ChallengeSession.quiz;
      if (quiz != null) {
         big = sameLanguage ? "?" : p.nativeText();
         small = "";
         reading = "";
         label = I18n.get("speakit.quiz.which", new Object[]{langName})
            .toUpperCase(Locale.forLanguageTag(mc.getLanguageManager().getSelected().replace('_', '-')));

         for (String o : quiz) {
            textW = Math.max(textW, font.width("4. " + o));
         }

         w = Math.min(screenW - 16, Math.max(w, textW + 44));
      }

      w = Math.min(screenW - 16, Math.max(w, 30 + font.width(label) + 12 + (reveal ? font.width(listen) + 6 : 0) + font.width(secs) + 6));
      boolean quizReadings = quiz != null && quiz.stream().anyMatch(o -> !Words.reading(o).isEmpty());
      int h = 50 + (small.isEmpty() ? 0 : 10) + (reading.isEmpty() ? 0 : 11) + (quiz == null ? 0 : quiz.size() * (quizReadings ? 20 : 10));
      int screenH = mc.getWindow().getGuiScaledHeight();
      int[] spot = HudLayout.panel(Config.get(), screenW, screenH, w, h);
      x = spot[0];
      y = spot[1];
      ClientCompat.fill(g, x, y, x + w, y + h, -803726810);
      ClientCompat.fill(g, x, y, x + 2, y + h, -14006);
      if (!p.icon().isEmpty()) {
         ClientCompat.item(g, p.icon(), x + 8, y + 14);
      }

      int tx = x + 30;
      ClientCompat.text(g, font, label, tx, y + 5, -7697766);
      ClientCompat.text(g, font, secs, x + w - 6 - font.width(secs), y + 5, !tries && !(left < 4.0F) ? -4671288 : -42406);
      int listenX = x + w - 12 - font.width(secs) - font.width(listen);
      if (reveal && listenX > tx + font.width(label) + 6) {
         ClientCompat.text(g, font, listen, listenX, y + 5, -7697766);
      }

      ClientCompat.push(g, (float)tx, (float)(y + 16), bigScale);
      boolean[] missed = reveal && !ChallengeSession.heard.isEmpty() && ChallengeSession.best < c.passScore()
         ? missed(big, ChallengeSession.bestHeard, Words.learning().code())
         : null;
      String focus = Config.get().highlight && quiz == null ? p.focus() : "";
      int at = focus.isEmpty() ? -1 : big.indexOf(focus);
      if (ClientCompat.rightToLeft(big)) {
         ClientCompat.text(g, font, big, 0, 0, -14006);
      } else if (missed == null && at >= 0) {
         ClientCompat.text(g, font, big.substring(0, at), 0, 0, -14006);
         ClientCompat.text(g, font, focus, font.width(big.substring(0, at)), 0, -9637633);
         ClientCompat.text(g, font, big.substring(at + focus.length()), font.width(big.substring(0, at + focus.length())), 0, -14006);
      } else if (missed == null) {
         ClientCompat.text(g, font, big, 0, 0, -14006);
      } else {
         int i = 0;

         while (i < big.length()) {
            int end = big.offsetByCodePoints(i, 1);
            ClientCompat.text(g, font, big.substring(i, end), font.width(big.substring(0, i)), 0, missed[i] ? -42406 : -14006);
            i = end;
         }
      }

      ClientCompat.pop(g);
      int line = y + 16 + (int)(10.0F * bigScale) + 2;
      if (!reading.isEmpty()) {
         ClientCompat.text(g, font, reading, tx, line, -7351297);
         line += 11;
      }

      if (!small.isEmpty()) {
         ClientCompat.text(g, font, small, tx, line, -4671288);
         line += 11;
      }

      if (quiz != null) {
         for (int i = 0; i < quiz.size(); i++) {
            ClientCompat.text(g, font, i + 1 + ". " + quiz.get(i), tx, line, -1);
            line += 10;
            if (quizReadings) {
               ClientCompat.text(g, font, "   " + Words.reading(quiz.get(i)), tx, line, -7351297);
               line += 10;
            }
         }
      }

      ClientCompat.fill(g, tx, line, x + w - 6, line + 2, -13881794);
      float bar = tries ? (float)ChallengeSession.triesLeft() / 3.0F : frac;
      ClientCompat.fill(g, tx, line, tx + (int)((float)(x + w - 6 - tx) * bar), line + 2, (tries ? !(bar < 0.5F) : !(left < 4.0F)) ? -14006 : -42406);
      line += 5;
      int color = -7697766;
      SpeechEngine e = SpeechEngine.forConfig(Config.get().engine, ChallengeSession.language);
      String status;
      if (quiz != null) {
         status = I18n.get("speakit.quiz.hint", new Object[]{SpeakitClient.answerKeysName(), SpeakitClient.settingsKeyName()});
      } else if (!ChallengeSession.heard.isEmpty()) {
         int best = ChallengeSession.best;
         status = I18n.get("speakit.hud.heard", new Object[]{ChallengeSession.bestHeard, best});
         color = best >= c.passScore() ? -10755203 : -42406;
      } else if (!e.ready()) {
         status = e.statusKey().equals("speakit.hud.model_ask")
            ? I18n.get(e.statusKey(), new Object[0])
            : I18n.get(e.statusKey(), new Object[]{e.statusArg()});
      } else if (ChallengeSession.micTried && !ChallengeSession.micOk) {
         status = I18n.get("speakit.hud.no_mic_check", new Object[]{SpeakitClient.settingsKeyName()});
         color = -42406;
      } else if (Microphone.deadSilent) {
         status = I18n.get("speakit.hud.mic_silent", new Object[]{SpeakitClient.settingsKeyName()});
         color = -42406;
      } else {
         status = I18n.get("speakit.hud.listening", new Object[0]);
      }

      ClientCompat.text(g, font, status, tx, line, color);
      if (ChallengeSession.micOk) {
         int mh = (int)(Microphone.level * (float)(h - 8));
         ClientCompat.fill(g, x + w - 4, y + h - 4 - mh, x + w - 2, y + h - 4, -10755203);
      }

      int[] t = HudLayout.teacher(Config.get(), screenW, screenH, x, y, w);
      Teacher.draw(g, t[0], t[1]);
   }

   private static void banner(GuiGraphics g, Minecraft mc, Font font, ChallengeSession.Banner b) {
      int cx = mc.getWindow().getGuiScaledWidth() / 2;
      int y = mc.getWindow().getGuiScaledHeight() / 4;
      String head;
      if (b.success()) {
         head = I18n.get(
            !b.kind().equals("word") && !b.kind().equals("block")
               ? (b.kind().equals("sentence") ? "speakit.hud.phrase" : "speakit.hud.correct")
               : "speakit.hud.unlocked",
            new Object[0]
         );
      } else {
         boolean local = mc.hasSingleplayerServer();
         head = I18n.get(
            b.kind().equals("word") && local
               ? "speakit.hud.lost." + Config.get().penalty
               : (
                  b.kind().equals("mob") && local && List.of("delete", "drop", "wipe").contains(Config.get().penalty)
                     ? "speakit.hud.fled"
                     : "speakit.hud.missed"
               ),
            new Object[0]
         );
      }

      int color = b.success() ? -10755203 : -42406;
      ClientCompat.push(g, (float)cx, (float)y, 2.0F);
      ClientCompat.centered(g, font, head, 0, 0, color);
      ClientCompat.pop(g);
      ClientCompat.centered(g, font, b.text(), cx, y + 22, -14006);
      ClientCompat.centered(
         g, font, I18n.get(b.success() ? "speakit.hud.score" : "speakit.hud.best_try", new Object[]{b.score()}), cx, y + 34, -4671288
      );
      if (b.success() && b.spoken()) {
         ClientCompat.centered(
            g,
            font,
            I18n.get("speakit.hud.accent", new Object[]{I18n.get("speakit.accent." + accent(b.score()), new Object[0])}),
            cx,
            y + 46,
            b.score() >= 88 ? -10755203 : -4671288
         );
      }
   }

   static String accent(int score) {
      return score >= 95 ? "native" : (score >= 88 ? "great" : (score >= 80 ? "good" : "clear"));
   }

   static boolean[] missed(String target, String heard, String language) {
      if (!Languages.chinese(language) && !"ja".equals(language) && !heard.isEmpty()) {
         String key = target + "\n" + heard;
         if (!key.equals(missedKey)) {
            String t = fold(target);
            String h = fold(heard);
            int n = t.length();
            int m = h.length();
            int[][] lcs = new int[n + 1][m + 1];

            for (int i = n - 1; i >= 0; i--) {
               for (int j = m - 1; j >= 0; j--) {
                  lcs[i][j] = t.charAt(i) == h.charAt(j) ? lcs[i + 1][j + 1] + 1 : Math.max(lcs[i + 1][j], lcs[i][j + 1]);
               }
            }

            boolean[] out = new boolean[target.length()];
            int i = 0;
            int j = 0;

            while (i < n) {
               if (j < m && t.charAt(i) == h.charAt(j)) {
                  i++;
                  j++;
               } else if (j < m && lcs[i][j + 1] >= lcs[i + 1][j]) {
                  j++;
               } else {
                  out[i] = Character.isLetterOrDigit(target.charAt(i));
                  i++;
               }
            }

            missedKey = key;
            missedCache = out;
         }

         return missedCache;
      } else {
         return null;
      }
   }

   private static String fold(String s) {
      StringBuilder b = new StringBuilder(s.length());

      for (int k = 0; k < s.length(); k++) {
         String c = Normalizer.normalize(String.valueOf(s.charAt(k)), Form.NFD).replaceAll("\\p{M}", "");
         b.append(c.isEmpty() ? s.charAt(k) : Character.toLowerCase(c.charAt(0)));
      }

      return b.toString();
   }

   static String hint(String s) {
      StringBuilder b = new StringBuilder();
      boolean first = true;

      for (char ch : s.toCharArray()) {
         if (Character.isLetter(ch)) {
            b.append(first ? ch : '_');
            first = false;
         } else {
            b.append(ch);
            first = true;
         }
      }

      return b.toString();
   }
}
