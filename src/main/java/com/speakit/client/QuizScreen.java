package com.speakit.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

public class QuizScreen extends Screen {
   public QuizScreen() {
      super(Component.translatable("speakit.quiz.title"));
   }

   protected void init() {
      List<String> options = ChallengeSession.quiz;
      if (options != null) {
         int w = Math.min(380, this.width - 20);
         int x = this.width / 2 - w / 2;
         int y = this.height / 2 - 4;
         int bw = (w - 6) / 2;
         int pitch = this.pitch(options);

         for (int i = 0; i < options.size(); i++) {
            int index = i;
            String label = i + 1 + ". " + options.get(i);
            this.addRenderableWidget(
               Button.builder(Component.literal(this.fit(label, bw - 8)), b -> this.pick(index))
                  .bounds(x + i % 2 * (bw + 6), y + i / 2 * pitch, bw, 20)
                  .build()
            );
         }
      }
   }

   private int pitch(List<String> options) {
      return options.stream().anyMatch(o -> !Words.reading(o).isEmpty()) ? 36 : 24;
   }

   private String fit(String s, int width) {
      if (this.font.width(s) <= width) {
         return s;
      } else {
         while (s.length() > 4 && this.font.width(s + "…") > width) {
            s = s.substring(0, s.length() - 1);
         }

         return s + "…";
      }
   }

   private void pick(int index) {
      ChallengeSession.answer(index);
      this.onClose();
   }

   public boolean keyPressed(int key, int scan, int mods) {
      int index = key >= 49 && key <= 52 ? key - 49 : (key >= 321 && key <= 324 ? key - 321 : -1);
      if (index >= 0 && ChallengeSession.quiz != null && index < ChallengeSession.quiz.size()) {
         this.pick(index);
         return true;
      } else {
         return super.keyPressed(key, scan, mods);
      }
   }

   public void tick() {
      if (ChallengeSession.current == null || ChallengeSession.quiz == null) {
         this.onClose();
      }
   }

   public boolean isPauseScreen() {
      return false;
   }

   public void onClose() {
      ClientCompat.openScreen(this.minecraft, null);
   }

   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      super.render(g, mouseX, mouseY, partialTick);
      Words.Prompt p = ChallengeSession.prompt;
      if (p != null) {
         int cx = this.width / 2;
         int y = this.height / 2 - 4;
         if (!p.icon().isEmpty()) {
            ClientCompat.item(g, p.icon(), cx - 8, y - 62);
         }

         String lang = I18n.get("speakit.lang." + Words.learning().code(), new Object[0]);
         ClientCompat.centered(g, this.font, I18n.get("speakit.quiz.which", new Object[]{lang}), cx, y - 42, -7697766);
         String ask = Words.gameIsTarget() ? "" : p.nativeText();
         ClientCompat.centered(g, this.font, ask, cx, y - 30, -14006);
         float left = ChallengeSession.remaining();
         ClientCompat.centered(g, this.font, (int)Math.ceil((double)left) + "s", cx, y - 16, left < 4.0F ? -42406 : -4671288);
         List<String> options = ChallengeSession.quiz;
         int rows = 1;
         if (options != null) {
            int w = Math.min(380, this.width - 20);
            int x = this.width / 2 - w / 2;
            int bw = (w - 6) / 2;
            int pitch = this.pitch(options);
            rows = (options.size() + 1) / 2;

            for (int i = 0; i < options.size(); i++) {
               String reading = Words.reading(options.get(i));
               if (!reading.isEmpty()) {
                  int cxb = x + i % 2 * (bw + 6) + bw / 2;
                  ClientCompat.centered(g, this.font, this.fit(reading, bw - 6), cxb, y + i / 2 * pitch + 23, -7351297);
               }
            }

            ClientCompat.centered(g, this.font, I18n.get("speakit.quiz.keys", new Object[0]), cx, y + (rows - 1) * pitch + 46, -7697766);
         } else {
            ClientCompat.centered(g, this.font, I18n.get("speakit.quiz.keys", new Object[0]), cx, y + 52, -7697766);
         }
      }
   }
}
