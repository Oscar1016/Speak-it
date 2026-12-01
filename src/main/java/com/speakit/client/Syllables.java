package com.speakit.client;

import com.speakit.Languages;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class Syllables {
   private static final String VOWELS = "aeiouyäöüåæøéèêëáàâãíìîïóòôõúùûąęœαεηιουωάέήίόύώаеёиоуыэюяіїєaeiouy";
   private static final String[] TOGETHER = new String[]{
      "sch", "ch", "sh", "th", "ph", "ck", "ng", "qu", "gh", "sz", "cz", "rz", "dz", "dzs", "cs", "zs", "gy", "ly", "ny", "ty", "ij", "kh", "zh", "ts", "щ"
   };
   private static final String[] ONSETS = new String[]{
      "bl",
      "br",
      "cl",
      "cr",
      "dr",
      "fl",
      "fr",
      "gl",
      "gr",
      "kl",
      "kr",
      "pl",
      "pr",
      "tr",
      "bр",
      "бр",
      "бл",
      "вр",
      "гр",
      "гл",
      "др",
      "кр",
      "кл",
      "пр",
      "пл",
      "тр",
      "фр",
      "хр",
      "ст",
      "st",
      "sp",
      "sk"
   };
   private static final String SOFT = "ьъй";

   private Syllables() {
   }

   private static boolean vowel(char c) {
      return "aeiouyäöüåæøéèêëáàâãíìîïóòôõúùûąęœαεηιουωάέήίόύώаеёиоуыэюяіїєaeiouy".indexOf(Character.toLowerCase(c)) >= 0;
   }

   public static String split(String text, String language) {
      if (text == null || text.isBlank()) {
         return text;
      } else if (language.equals("ja")) {
         return kana(Japanese.katakana(text));
      } else if (!Languages.chinese(language) && !language.equals("ko")) {
         List<String> out = new ArrayList<>();

         for (String word : text.split("[\\s\\-]+")) {
            List<String> parts = word(word);
            if (parts.size() <= 2) {
               out.add(word);
            } else {
               out.addAll(parts);
            }
         }

         return String.join(", ", out);
      } else {
         List<String> parts = new ArrayList<>();
         text.codePoints().filter(cp -> !Character.isWhitespace(cp)).forEach(cp -> parts.add(new String(Character.toChars(cp))));
         return String.join(language.equals("ko") ? ", " : "，", parts);
      }
   }

   private static int cutPoint(String w, int from, int to) {
      String cluster = w.substring(from, to).toLowerCase(Locale.ROOT);
      int n = cluster.length();
      if (n <= 1) {
         return from;
      } else {
         for (String t : TOGETHER) {
            if (cluster.equals(t)) {
               return from;
            }
         }

         int start = 0;

         while (start < n && "ьъй".indexOf(cluster.charAt(start)) >= 0) {
            start++;
         }

         if (n - start <= 1) {
            return from + start;
         } else {
            String rest = cluster.substring(start);
            int sch = rest.indexOf("sch");
            if (sch >= 0) {
               return from + start + sch;
            } else {
               for (String o : ONSETS) {
                  if (rest.endsWith(o) && rest.length() >= o.length()) {
                     int cut = from + start + rest.length() - o.length();
                     return keepTogether(cluster, from, cut);
                  }
               }

               return keepTogether(cluster, from, from + start + 1);
            }
         }
      }
   }

   private static int keepTogether(String cluster, int from, int cut) {
      for (String t : TOGETHER) {
         for (int at = cluster.indexOf(t); at >= 0; at = cluster.indexOf(t, at + 1)) {
            int a = from + at;
            int b = a + t.length();
            if (cut > a && cut < b) {
               return a;
            }
         }
      }

      return cut;
   }

   private static List<String> word(String w) {
      List<String> out = new ArrayList<>();
      List<int[]> nuclei = new ArrayList<>();

      for (int i = 0; i < w.length(); i++) {
         if (vowel(w.charAt(i))) {
            int j = i;

            while (j + 1 < w.length() && vowel(w.charAt(j + 1))) {
               j++;
            }

            nuclei.add(new int[]{i, j});
            i = j;
         }
      }

      if (nuclei.size() <= 1) {
         out.add(w);
         return out;
      } else {
         int start = 0;

         for (int k = 0; k < nuclei.size() - 1; k++) {
            int afterVowel = nuclei.get(k)[1] + 1;
            int nextVowel = nuclei.get(k + 1)[0];
            int cut = cutPoint(w, afterVowel, nextVowel);
            if (cut > start) {
               out.add(w.substring(start, cut));
               start = cut;
            }
         }

         out.add(w.substring(start));
         return out;
      }
   }

   private static String kana(String katakana) {
      List<String> out = new ArrayList<>();
      String attach = "ァィゥェォャュョヮーぁぃぅぇぉゃゅょ";

      for (int i = 0; i < katakana.length(); i++) {
         char c = katakana.charAt(i);
         if (!Character.isWhitespace(c)) {
            if (!out.isEmpty() && attach.indexOf(c) >= 0) {
               out.set(out.size() - 1, out.get(out.size() - 1) + c);
            } else {
               out.add(String.valueOf(c));
            }
         }
      }

      return String.join("、", out);
   }
}
