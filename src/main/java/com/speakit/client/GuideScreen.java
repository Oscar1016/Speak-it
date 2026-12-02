package com.speakit.client;

import com.speakit.Config;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

public class GuideScreen extends Screen {
   private static final String[] PAGES = new String[]{"say", "keys", "dictionary", "rewards"};
   private static final String[] KEYS = new String[]{"type", "listen", "listen_slow", "compare", "look", "dictionary", "pause", "settings"};
   private static final int W = 300;
   private final Screen parent;
   private int page;

   public GuideScreen(Screen parent) {
      super(Component.translatable("speakit.guide.title"));
      this.parent = parent;
   }

   protected void init() {
      int cx = this.width / 2;
      int y = Math.min(this.height - 28, this.height / 2 + 92);
      if (this.page > 0) {
         this.addRenderableWidget(Button.builder(Component.translatable("speakit.guide.back"), b -> this.turn(-1)).bounds(cx - 154, y, 100, 20).build());
      }

      boolean last = this.page == PAGES.length - 1;
      this.addRenderableWidget(Button.builder(Component.translatable(last ? "speakit.guide.start" : "speakit.guide.next"), b -> {
         if (last) {
            this.onClose();
         } else {
            this.turn(1);
         }
      }).bounds(cx + 54, y, 100, 20).build());
      if (!last) {
         this.addRenderableWidget(Button.builder(Component.translatable("speakit.guide.skip"), b -> this.onClose()).bounds(cx - 50, y, 100, 20).build());
      }
   }

   private void turn(int by) {
      this.page = Math.max(0, Math.min(PAGES.length - 1, this.page + by));
      this.clearWidgets();
      this.init();
   }

   public void onClose() {
      Config c = Config.get();
      if (!c.guideSeen) {
         c.guideSeen = true;
         Config.save(c);
      }

      ClientCompat.openScreen(this.minecraft, this.parent);
   }

   private static String keyName(String id) {
      for (KeyMapping k : Minecraft.getInstance().options.keyMappings) {
         if (k.getName().equals("key.speakit." + id)) {
            return k.getTranslatedKeyMessage().getString();
         }
      }

      return "?";
   }

   private List<String> wrap(String text, int width) {
      List<String> lines = new ArrayList<>();

      for (String para : text.split("\n")) {
         StringBuilder line = new StringBuilder();

         for (String word : para.split(" ")) {
            String tryLine = line.length() == 0 ? word : line + " " + word;
            if (this.font.width(tryLine) <= width) {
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
                  if (line.length() > 0 && this.font.width(line + word.substring(i, end)) > width) {
                     lines.add(line.toString());
                     line.setLength(0);
                  }

                  line.append(word, i, end);
                  i = end;
               }
            }
         }

         lines.add(line.toString());
      }

      return lines;
   }

   public boolean isPauseScreen() {
      return true;
   }

   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      super.render(g, mouseX, mouseY, partialTick);
      int cx = this.width / 2;
      int x = cx - 150;
      int top = Math.max(12, this.height / 2 - 100);
      ClientCompat.fill(g, x - 8, top - 8, x + 300 + 8, Math.min(this.height - 34, this.height / 2 + 86), -804253672);
      String name = PAGES[this.page];
      ClientCompat.centered(
         g, this.font, I18n.get("speakit.guide." + name + ".title", new Object[0]) + "  (" + (this.page + 1) + "/" + PAGES.length + ")", cx, top, -14267
      );
      int y = top + 16;
      if (name.equals("keys")) {
         for (String k : KEYS) {
            ClientCompat.text(g, this.font, "[" + keyName(k) + "]", x, y, -8399873);
            ClientCompat.text(g, this.font, I18n.get("key.speakit." + k, new Object[0]), x + 64, y, -1);
            y += 12;
         }

         y += 4;
      }

      for (String line : this.wrap(I18n.get("speakit.guide." + name + ".text", new Object[0]), 300)) {
         ClientCompat.text(g, this.font, line, x, y, -2039576);
         y += 11;
      }
   }
}
