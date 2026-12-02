package com.speakit;

import java.lang.Character.UnicodeScript;
import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class Scorer {
   private Scorer() {
   }

   public static int score(String heard, String target) {
      return score(heard, target, true);
   }

   public static int score(String heard, String target, boolean english) {
      List<String> h = words(heard);
      List<String> t = words(target);
      if (!h.isEmpty() && !t.isEmpty()) {
         String tj = String.join("", t);
         double best = 0.0;

         for (int len = Math.max(1, t.size() - 1); len <= Math.min(h.size(), t.size() + 2); len++) {
            for (int i = 0; i + len <= h.size(); i++) {
               String hj = String.join("", h.subList(i, i + len));
               best = Math.max(best, english ? blended(hj, tj) : similarity(hj, tj));
            }
         }

         if (t.size() >= 3) {
            best = Math.max(best, wordCoverage(h, t, english));
         }

         return (int)Math.round(Math.min(1.0, best) * 100.0);
      } else {
         return 0;
      }
   }

   private static double wordCoverage(List<String> h, List<String> t, boolean english) {
      double sum = 0.0;
      boolean[] used = new boolean[h.size()];

      for (String tw : t) {
         double b = 0.0;
         int at = -1;

         for (int i = 0; i < h.size(); i++) {
            if (!used[i]) {
               double v = english ? blended(h.get(i), tw) : similarity(h.get(i), tw);
               if (v > b) {
                  b = v;
                  at = i;
               }
            }
         }

         if (at >= 0 && b >= 0.75) {
            used[at] = true;
         }

         sum += b >= 0.75 ? b : b * 0.5;
      }

      return sum / (double)t.size();
   }

   public static List<String> words(String s) {
      List<String> out = new ArrayList<>();
      if (s == null) {
         return out;
      } else {
         String n = s.replace("ı", "i")
            .replace("İ", "i")
            .replace("ß", "ss")
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("آ", "ا")
            .replace("ٱ", "ا")
            .replace("ى", "ي")
            .replace("ة", "ه");
         n = Normalizer.normalize(n, Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);

         for (String w : n.split("[^\\p{L}\\p{N}]+")) {
            if (!w.isEmpty()) {
               if (!w.codePoints().anyMatch(Scorer::han)) {
                  out.add(w);
               } else {
                  StringBuilder rest = new StringBuilder();

                  for (int cp : w.codePoints().toArray()) {
                     if (han(cp)) {
                        if (rest.length() > 0) {
                           out.add(rest.toString());
                           rest.setLength(0);
                        }

                        out.add(new String(Character.toChars(cp)));
                     } else {
                        rest.appendCodePoint(cp);
                     }
                  }

                  if (rest.length() > 0) {
                     out.add(rest.toString());
                  }
               }
            }
         }

         return out;
      }
   }

   static double blended(String a, String b) {
      double letters = similarity(a, b);
      return Math.max(letters, 0.85 * similarity(sound(a), sound(b)) + 0.15 * letters);
   }

   static boolean han(int codePoint) {
      UnicodeScript s = UnicodeScript.of(codePoint);
      return s == UnicodeScript.HAN || s == UnicodeScript.HIRAGANA || s == UnicodeScript.KATAKANA;
   }

   static double similarity(String a, String b) {
      if (a.isEmpty() && b.isEmpty()) {
         return 1.0;
      } else {
         int d = levenshtein(a, b);
         return 1.0 - (double)d / (double)Math.max(a.length(), b.length());
      }
   }

   static int levenshtein(String a, String b) {
      int[] prev = new int[b.length() + 1];
      int[] cur = new int[b.length() + 1];
      int j = 0;

      while (j <= b.length()) {
         prev[j] = j++;
      }

      for (int i = 1; i <= a.length(); i++) {
         cur[0] = i;

         for (int jx = 1; jx <= b.length(); jx++) {
            int cost = a.charAt(i - 1) == b.charAt(jx - 1) ? 0 : 1;
            cur[jx] = Math.min(Math.min(cur[jx - 1] + 1, prev[jx] + 1), prev[jx - 1] + cost);
         }

         int[] x = prev;
         prev = cur;
         cur = x;
      }

      return prev[b.length()];
   }

   static String sound(String w) {
      String s = w.replace("ph", "f")
         .replace("ck", "k")
         .replace("qu", "kw")
         .replace("wh", "w")
         .replace("tion", "xn")
         .replace("th", "0")
         .replace("sh", "x")
         .replace("ch", "x")
         .replace("gh", "");
      StringBuilder b = new StringBuilder();
      char last = 0;

      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);

         char k = switch (c) {
            case 'a', 'e', 'i', 'o', 'u', 'y' -> 'a';
            case 'b', 'p' -> 'p';
            case 'c', 'g', 'k', 'q' -> 'k';
            case 'd', 't' -> 't';
            case 'f', 'v', 'w' -> 'f';
            case 'h' -> '\u0000';
            default -> c;
            case 'm', 'n' -> 'n';
            case 's', 'z' -> 's';
         };
         if (k != 0 && k != last) {
            b.append(k);
            last = k;
         }
      }

      return b.toString();
   }
}
