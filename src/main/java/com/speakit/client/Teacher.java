package com.speakit.client;

import com.speakit.Compat;
import com.speakit.Config;
import com.speakit.Speakit;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.server.packs.resources.Resource;

public final class Teacher {
   private static final int W = 8;
   private static final int H = 11;
   private static final int SCALE = 3;
   public static final int WIDTH = 24;
   public static final int HEIGHT = 33;
   static boolean preview;
   private static int[][] face;
   private static int[][] angry;
   private static int[][] glint;
   private static boolean happy;
   private static long talkingSince;
   private static String madeFor = "";
   private static long moodSince;
   private static int lastX = -1;
   private static int lastY;

   private Teacher() {
   }

   public static void talk() {
      talkingSince = System.currentTimeMillis();
   }

   private static boolean talking() {
      return talkingSince > 0L && System.currentTimeMillis() - talkingSince < 3500L;
   }

   public static void react(boolean ok) {
      happy = ok;
      moodSince = System.currentTimeMillis();
   }

   public static void forget() {
      face = null;
   }

   public static boolean reacting() {
      return moodSince > 0L && System.currentTimeMillis() - moodSince < 2600L;
   }

   private static int[][] read(String path, int u, int v, int w, int h) {
      List<Resource> stack = Minecraft.getInstance().getResourceManager().getResourceStack(Compat.mc("textures/" + path + ".png"));
      if (stack.isEmpty()) {
         return null;
      } else {
         try {
            int[][] var15;
            try (InputStream in = stack.get(0).open()) {
               BufferedImage img = ImageIO.read(in);
               int k = Math.max(1, img.getWidth() / (path.startsWith("entity") ? 64 : 8));
               int[][] out = new int[h][w];

               for (int y = 0; y < h; y++) {
                  for (int x = 0; x < w; x++) {
                     out[y][x] = img.getRGB((u + x) * k, (v + y) * k);
                  }
               }

               var15 = out;
            }

            return var15;
         } catch (Exception var14) {
            return null;
         }
      }
   }

   private static void over(int[][] base, int[][] top, int dx, int dy) {
      if (top != null) {
         for (int y = 0; y < top.length; y++) {
            for (int x = 0; x < top[y].length; x++) {
               if (top[y][x] >>> 24 > 16 && y + dy < 11 && x + dx < 8) {
                  base[y + dy][x + dx] = top[y][x] | 0xFF000000;
               }
            }
         }
      }
   }

   private static String profession(String type) {
      return switch (type) {
         case "man" -> "farmer";
         case "elder" -> "cleric";
         case "child" -> null;
         default -> "librarian";
      };
   }

   private static void load() {
      String type = Config.get().voiceType;
      madeFor = type;
      String job = profession(type);
      int[][] f = read("entity/villager/villager", 8, 8, 8, 10);
      if (f == null) {
         face = new int[0][0];
         Speakit.LOGGER.warn("The teacher's face could not be read from the villager textures");
      } else {
         int[][] out = new int[11][8];
         over(out, f, 0, 0);
         over(out, read("entity/villager/type/plains", 8, 8, 8, 10), 0, 0);
         if (job != null) {
            over(out, read("entity/villager/profession/" + job, 8, 8, 8, 10), 0, 0);
         }

         over(out, read("entity/villager/type/plains", 40, 8, 8, 10), 0, 0);
         if (job != null) {
            over(out, read("entity/villager/profession/" + job, 40, 8, 8, 10), 0, 0);
         }

         over(out, read("entity/villager/villager", 26, 2, 2, 4), 3, 6);
         if (type.equals("elder")) {
            int white = -1513240;
            int grey = -3618616;

            for (int c : new int[]{1, 2, 5, 6}) {
               out[3][c] = white;
               out[8][c] = grey;
               out[9][c] = white;
            }

            out[9][0] = grey;
            out[9][7] = grey;
         }

         face = out;
         angry = read("particle/angry", 0, 0, 8, 8);
         glint = read("particle/glint", 0, 0, 8, 8);
      }
   }

   public static void draw(GuiGraphics g, int x, int y) {
      if (Config.get().teacher || preview) {
         if (x < 0) {
            if (lastX < 0 || !reacting()) {
               return;
            }

            x = lastX;
            y = lastY;
         }

         lastX = x;
         lastY = y;
         if (face == null || !madeFor.equals(Config.get().voiceType)) {
            load();
         }

         if (face.length != 0) {
            long age = System.currentTimeMillis() - moodSince;
            boolean mood = reacting();
            int dx = mood && !happy ? (int)Math.round(Math.sin((double)age / 45.0) * 2.0) : 0;
            int dy = mood && happy && age < 900L ? (int)Math.round(Math.abs(Math.sin((double)age / 110.0)) * 2.0) : 0;
            ClientCompat.fill(g, x - 2, y - 2, x + 24 + 2, y + 33 + 2, -803726810);
            int scale = madeFor.equals("child") ? 2 : 3;
            x += (3 - scale) * 8 / 2;
            y += (3 - scale) * 11;
            if (talking()) {
               dy = (int)Math.round(Math.sin((double)(System.currentTimeMillis() - talkingSince) / 90.0));
            }

            for (int r = 0; r < 11; r++) {
               for (int c = 0; c < 8; c++) {
                  int px = face[r][c];
                  if (px >>> 24 != 0) {
                     if (mood && !happy) {
                        int red = Math.min(255, (px >> 16 & 0xFF) + 60);
                        px = px & -16711681 | red << 16;
                     }

                     int sx = x + dx + c * scale;
                     int sy = y + dy + r * scale;
                     ClientCompat.fill(g, sx, sy, sx + scale, sy + scale, px | 0xFF000000);
                  }
               }
            }

            if (talking()) {
               int bx = lastX + 24 - 4;
               int by = lastY - 12;
               ClientCompat.fill(g, bx, by, bx + 18, by + 9, -723724);
               ClientCompat.fill(g, bx + 2, by + 9, bx + 5, by + 11, -723724);
               int dots = (int)((System.currentTimeMillis() - talkingSince) / 300L % 4L);

               for (int i = 0; i < Math.min(3, dots); i++) {
                  ClientCompat.fill(g, bx + 3 + i * 5, by + 4, bx + 5 + i * 5, by + 6, -13619136);
               }
            }

            if (mood) {
               int[][] icon = happy ? glint : angry;
               if (icon != null) {
                  float up = Math.min(1.0F, (float)age / 600.0F) * 6.0F;
                  int ix = x + 24 - 6;
                  int iy = y - 8 - (int)up;

                  for (int r = 0; r < 8; r++) {
                     for (int cx = 0; cx < 8; cx++) {
                        int px = icon[r][cx];
                        if (px >>> 24 > 16) {
                           ClientCompat.fill(g, ix + cx * 2 - 4, iy + r * 2 - 4, ix + cx * 2 - 2, iy + r * 2 - 2, happy ? -10755203 : px | 0xFF000000);
                        }
                     }
                  }
               }
            }
         }
      }
   }
}
