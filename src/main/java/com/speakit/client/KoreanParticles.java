package com.speakit.client;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class KoreanParticles {
   private static final Pattern MARKER = Pattern.compile(
      "\\(을\\)를|을\\(를\\)|이\\(가\\)|\\(이\\)가|\\(은\\)는|은\\(는\\)|\\(으\\)로|\\(과\\)와|과\\(와\\)|\\(와\\)과|\\(이\\)나|\\(아\\)야|\\(이\\)에요"
   );

   private KoreanParticles() {
   }

   public static String resolve(String text) {
      if (text != null && text.indexOf(40) >= 0) {
         Matcher m = MARKER.matcher(text);
         if (!m.find()) {
            return text;
         } else {
            StringBuilder out = new StringBuilder();
            int last = 0;

            do {
               out.append(text, last, m.start());
               int final_ = finalConsonant(text, m.start());
               boolean closed = final_ > 0;
               String var7 = m.group();

               String pick = switch (var7) {
                  case "(을)를", "을(를)" -> closed ? "을" : "를";
                  case "이(가)", "(이)가" -> closed ? "이" : "가";
                  case "(은)는", "은(는)" -> closed ? "은" : "는";
                  case "(으)로" -> closed && final_ != 8 ? "으로" : "로";
                  case "(과)와", "과(와)", "(와)과" -> closed ? "과" : "와";
                  case "(이)나" -> closed ? "이나" : "나";
                  case "(아)야" -> closed ? "아" : "야";
                  case "(이)에요" -> closed ? "이에요" : "예요";
                  default -> m.group();
               };
               out.append(pick);
               last = m.end();
            } while (m.find());

            out.append(text, last, text.length());
            return out.toString();
         }
      } else {
         return text;
      }
   }

   private static int finalConsonant(String text, int end) {
      for (int i = end - 1; i >= 0; i--) {
         char c = text.charAt(i);
         if (i > 0 && text.charAt(i - 1) == 167) {
            i--;
         } else if (!Character.isWhitespace(c) && c != 167) {
            return c >= 44032 && c <= 55203 ? (c - 44032) % 28 : -1;
         }
      }

      return -1;
   }
}
