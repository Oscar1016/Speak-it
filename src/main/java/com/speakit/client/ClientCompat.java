package com.speakit.client;

import com.ibm.icu.text.ArabicShaping;
import com.ibm.icu.text.Bidi;
import com.mojang.blaze3d.platform.InputConstants.Type;
import com.speakit.Speakit;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

public final class ClientCompat {
   private ClientCompat() {
   }

   public static boolean rightToLeft(String s) {
      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         if (c >= 1424 && c <= 2303 || c >= 'יִ' && c <= 'ﻼ') {
            return true;
         }
      }

      return false;
   }

   static FormattedCharSequence visual(String s) {
      String out = s;

      try {
         String shaped = new ArabicShaping(8).shape(s);
         Bidi bidi = new Bidi(shaped, 126);
         out = bidi.writeReordered(2);
      } catch (Exception var4) {
      }

      return FormattedCharSequence.forward(out, Style.EMPTY);
   }

   public static int width(Font font, String s) {
      return rightToLeft(s) ? font.width(visual(s)) : font.width(s);
   }

   public static void text(GuiGraphics g, Font font, String s, int x, int y, int color) {
      if (rightToLeft(s)) {
         g.drawString(font, visual(s), x, y, color, true);
      } else {
         g.drawString(font, s, x, y, color, true);
      }
   }

   public static void centered(GuiGraphics g, Font font, String s, int x, int y, int color) {
      if (rightToLeft(s)) {
         FormattedCharSequence v = visual(s);
         g.drawString(font, v, x - font.width(v) / 2, y, color, true);
      } else {
         g.drawCenteredString(font, s, x, y, color);
      }
   }

   public static void item(GuiGraphics g, ItemStack stack, int x, int y) {
      g.renderItem(stack, x, y);
   }

   public static void fill(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
      g.fill(x1, y1, x2, y2, color);
   }

   public static void push(GuiGraphics g, float x, float y, float scale) {
      g.pose().pushPose();
      g.pose().translate(x, y, 0.0F);
      g.pose().scale(scale, scale, 1.0F);
   }

   public static void pop(GuiGraphics g) {
      g.pose().popPose();
   }

   public static void openLink(String uri) {
      try {
         Util.getPlatform().openUri(uri);
      } catch (RuntimeException var2) {
         Speakit.LOGGER.warn("Could not open {}: {}", uri, var2.toString());
      }
   }

   public static Screen currentScreen(Minecraft mc) {
      return mc.screen;
   }

   public static void openScreen(Minecraft mc, Screen screen) {
      mc.setScreen(screen);
   }

   public static KeyMapping key(String name, int keyCode) {
      return new KeyMapping(name, Type.KEYSYM, keyCode, "key.category.speakit.main");
   }
}
