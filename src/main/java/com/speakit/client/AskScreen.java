package com.speakit.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class AskScreen extends Screen {
   private static final int W = 300;
   private final String text;
   private final List<AskScreen.Choice> choices;
   private List<String> lines = List.of();

   public AskScreen(Component title, String text, List<AskScreen.Choice> choices) {
      super(title);
      this.text = text;
      this.choices = choices;
   }

   protected void init() {
      this.lines = new ArrayList<>();

      for (String paragraph : this.text.split("\n")) {
         this.lines.addAll(this.wrap(paragraph));
      }

      int n = this.choices.size();
      int gap = 4;
      int need = 0;

      for (AskScreen.Choice c : this.choices) {
         need = Math.max(need, this.font.width(c.label()) + 16);
      }

      int bw = Math.max((316 - gap * (n - 1)) / n, need);
      bw = Math.min(bw, (this.width - 16 - gap * (n - 1)) / n);
      int x = this.width / 2 - (bw * n + gap * (n - 1)) / 2;
      int y = Math.min(this.height - 26, this.top() + 22 + this.lines.size() * 11);

      for (AskScreen.Choice c : this.choices) {
         this.addRenderableWidget(Button.builder(c.label(), b -> c.action().run()).bounds(x, y, bw, 20).build());
         x += bw + gap;
      }
   }

   private int top() {
      return Math.max(10, this.height / 2 - (this.lines.size() * 11 + 46) / 2);
   }

   public boolean shouldCloseOnEsc() {
      return false;
   }

   public boolean isPauseScreen() {
      return false;
   }

   private List<String> wrap(String text) {
      List<String> out = new ArrayList<>();
      StringBuilder line = new StringBuilder();

      for (String word : text.split(" ")) {
         String tryLine = line.length() == 0 ? word : line + " " + word;
         if (this.font.width(tryLine) <= 300) {
            line.setLength(0);
            line.append(tryLine);
         } else {
            if (line.length() > 0) {
               out.add(line.toString());
               line.setLength(0);
            }

            int i = 0;

            while (i < word.length()) {
               int end = word.offsetByCodePoints(i, 1);
               if (line.length() > 0 && this.font.width(line + word.substring(i, end)) > 300) {
                  out.add(line.toString());
                  line.setLength(0);
               }

               line.append(word, i, end);
               i = end;
            }
         }
      }

      out.add(line.toString());
      return out;
   }

   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      super.render(g, mouseX, mouseY, partialTick);
      int cx = this.width / 2;
      int x = cx - 150;
      int top = this.top();
      ClientCompat.fill(g, x - 8, top - 8, x + 300 + 8, Math.min(this.height - 30, top + 16 + this.lines.size() * 11 + 2), -804253672);
      ClientCompat.centered(g, this.font, this.title.getString(), cx, top, -14267);
      int y = top + 16;

      for (String l : this.lines) {
         ClientCompat.text(g, this.font, l, x, y, -2039576);
         y += 11;
      }
   }

   public static record Choice(Component label, Runnable action) {
   }
}
