package com.speakit;

public final class Reviews {
   public static final long DAY = 86400000L;
   public static final int[] DAYS = new int[]{1, 3, 7, 30};

   private Reviews() {
   }

   public static Progress.Review learned(long now) {
      Progress.Review r = new Progress.Review();
      r.step = 0;
      r.due = now + (long)DAYS[0] * 86400000L;
      return r;
   }

   public static boolean mastered(Progress.Review r) {
      return r.step >= DAYS.length;
   }

   public static boolean due(Progress.Review r, long now) {
      return !mastered(r) && now >= r.due;
   }

   public static int passed(Progress.Review r, long now) {
      r.step++;
      if (mastered(r)) {
         return -1;
      } else {
         r.due = now + (long)DAYS[r.step] * 86400000L;
         return DAYS[r.step];
      }
   }

   public static int missed(Progress.Review r, long now) {
      r.step = Math.max(0, r.step - 1);
      r.due = now + (long)DAYS[r.step] * 86400000L;
      return DAYS[r.step];
   }
}
