package com.speakit.client;

import com.speakit.Config;

final class HudLayout {
   private HudLayout() {
   }

   static int[] panel(Config c, int sw, int sh, int w, int h) {
      int x = 8;
      int y = 8;
      String var7 = c.hudPosition;
      switch (var7) {
         case "custom":
            x = Math.round(c.hudX * (float)Math.max(0, sw - w));
            y = Math.round(c.hudY * (float)Math.max(0, sh - h));
            break;
         case "top_center":
            x = (sw - w) / 2;
            break;
         case "top_right":
            x = sw - w - 8;
            break;
         case "middle_left":
            y = (sh - h) / 2 - 20;
            break;
         case "middle_right":
            x = sw - w - 8;
            y = (sh - h) / 2 - 20;
      }

      if (attachedLeft(c, sw, x, w)) {
         x = Math.max(x, 34);
      }

      return new int[]{Math.max(0, Math.min(x, sw - w)), Math.max(0, Math.min(y, sh - h))};
   }

   private static boolean attachedLeft(Config c, int sw, int x, int w) {
      return !c.teacherFree && c.teacher && x + w + 8 + 24 > sw;
   }

   static int[] teacher(Config c, int sw, int sh, int x, int y, int w) {
      if (c.teacherFree) {
         return free(c, sw, sh);
      } else {
         return attachedLeft(c, sw, x, w) ? new int[]{x - 24 - 6, y + 2} : new int[]{x + w + 6, y + 2};
      }
   }

   static int[] free(Config c, int sw, int sh) {
      return new int[]{2 + Math.round(c.teacherX * (float)Math.max(0, sw - 24 - 4)), 2 + Math.round(c.teacherY * (float)Math.max(0, sh - 33 - 4))};
   }
}
