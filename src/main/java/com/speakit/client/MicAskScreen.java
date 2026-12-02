package com.speakit.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

public class MicAskScreen extends Screen {
   private static final int W = 300;
   private final Consumer<Boolean> answer;

   public MicAskScreen(Consumer<Boolean> answer) {
      super(Component.translatable("speakit.mic_ask.title"));
      this.answer = answer;
   }

   protected void init() {
      int cx = this.width / 2;
      int y = Math.min(this.height - 28, this.height / 2 + 40);
      this.addRenderableWidget(
         Button.builder(Component.translatable("speakit.mic_ask.yes"), b -> this.answer.accept(true)).bounds(cx - 154, y, 150, 20).build()
      );
      this.addRenderableWidget(
         Button.builder(Component.translatable("speakit.mic_ask.no"), b -> this.answer.accept(false)).bounds(cx + 4, y, 150, 20).build()
      );
   }

   public boolean shouldCloseOnEsc() {
      return false;
   }

   public boolean isPauseScreen() {
      return false;
   }

   private List<String> wrap(String text) {
      List<String> lines = new ArrayList<>();
      StringBuilder line = new StringBuilder();

      for (String word : text.split(" ")) {
         String tryLine = line.length() == 0 ? word : line + " " + word;
         if (this.font.width(tryLine) <= 300) {
            line.setLength(0);
            line.append(tryLine);
         } else {
            if (line.length() > 0) {
               lines.add(line.toString());
               line.setLength(0);
            }

            int i = 0;

            while (i < word.length()) {
               int end = word.offsetByCodePoints(i, 1);
               if (line.length() > 0 && this.font.width(line + word.substring(i, end)) > 300) {
                  lines.add(line.toString());
                  line.setLength(0);
               }

               line.append(word, i, end);
               i = end;
            }
         }
      }

      lines.add(line.toString());
      return lines;
   }

   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      super.render(g, mouseX, mouseY, partialTick);
      int cx = this.width / 2;
      int x = cx - 150;
      int top = Math.max(12, this.height / 2 - 50);
      ClientCompat.fill(g, x - 8, top - 8, x + 300 + 8, Math.min(this.height - 34, this.height / 2 + 34), -804253672);
      ClientCompat.centered(g, this.font, this.title.getString(), cx, top, -14267);
      int y = top + 16;

      for (String l : this.wrap(I18n.get("speakit.mic_ask.text", new Object[0]))) {
         ClientCompat.text(g, this.font, l, x, y, -2039576);
         y += 11;
      }
   }
}
