package com.speakit.client;

import com.speakit.Config;
import com.speakit.Languages;
import com.speakit.Speakit;
import com.sun.jna.platform.win32.Kernel32;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.Resource;

public final class Romanizer {
   private static Map<Integer, String> pinyin;
   private static final Map<String, String> ZH_WORDS = Map.ofEntries(
      Map.entry("钻石", "zuàn shí"),
      Map.entry("鑽石", "zuàn shí"),
      Map.entry("箱子", "xiāng zi"),
      Map.entry("东西", "dōng xi"),
      Map.entry("東西", "dōng xi"),
      Map.entry("认识", "rèn shi"),
      Map.entry("認識", "rèn shi"),
      Map.entry("木镐", "mù gǎo"),
      Map.entry("木鎬", "mù gǎo"),
      Map.entry("石镐", "shí gǎo"),
      Map.entry("石鎬", "shí gǎo"),
      Map.entry("铁镐", "tiě gǎo"),
      Map.entry("鐵鎬", "tiě gǎo"),
      Map.entry("金镐", "jīn gǎo"),
      Map.entry("金鎬", "jīn gǎo"),
      Map.entry("钻石镐", "zuàn shí gǎo"),
      Map.entry("鑽石鎬", "zuàn shí gǎo"),
      Map.entry("下合金镐", "xià hé jīn gǎo"),
      Map.entry("什么", "shén me"),
      Map.entry("什麼", "shén me"),
      Map.entry("怎么", "zěn me"),
      Map.entry("怎麼", "zěn me"),
      Map.entry("朋友", "péng you"),
      Map.entry("喜欢", "xǐ huan"),
      Map.entry("喜歡", "xǐ huan")
   );
   private static final int ZH_WORD_MAX = 4;
   private static final String[][] ZY_INITIALS = new String[][]{
      {"zh", "ㄓ"},
      {"ch", "ㄔ"},
      {"sh", "ㄕ"},
      {"b", "ㄅ"},
      {"p", "ㄆ"},
      {"m", "ㄇ"},
      {"f", "ㄈ"},
      {"d", "ㄉ"},
      {"t", "ㄊ"},
      {"n", "ㄋ"},
      {"l", "ㄌ"},
      {"g", "ㄍ"},
      {"k", "ㄎ"},
      {"h", "ㄏ"},
      {"j", "ㄐ"},
      {"q", "ㄑ"},
      {"x", "ㄒ"},
      {"r", "ㄖ"},
      {"z", "ㄗ"},
      {"c", "ㄘ"},
      {"s", "ㄙ"}
   };
   private static final Map<String, String> ZY_FINALS = Map.ofEntries(
      Map.entry("a", "ㄚ"),
      Map.entry("o", "ㄛ"),
      Map.entry("e", "ㄜ"),
      Map.entry("ê", "ㄝ"),
      Map.entry("ai", "ㄞ"),
      Map.entry("ei", "ㄟ"),
      Map.entry("ao", "ㄠ"),
      Map.entry("ou", "ㄡ"),
      Map.entry("an", "ㄢ"),
      Map.entry("en", "ㄣ"),
      Map.entry("ang", "ㄤ"),
      Map.entry("eng", "ㄥ"),
      Map.entry("er", "ㄦ"),
      Map.entry("i", "ㄧ"),
      Map.entry("ia", "ㄧㄚ"),
      Map.entry("ie", "ㄧㄝ"),
      Map.entry("iao", "ㄧㄠ"),
      Map.entry("iu", "ㄧㄡ"),
      Map.entry("iou", "ㄧㄡ"),
      Map.entry("ian", "ㄧㄢ"),
      Map.entry("in", "ㄧㄣ"),
      Map.entry("iang", "ㄧㄤ"),
      Map.entry("ing", "ㄧㄥ"),
      Map.entry("iong", "ㄩㄥ"),
      Map.entry("u", "ㄨ"),
      Map.entry("ua", "ㄨㄚ"),
      Map.entry("uo", "ㄨㄛ"),
      Map.entry("uai", "ㄨㄞ"),
      Map.entry("ui", "ㄨㄟ"),
      Map.entry("uei", "ㄨㄟ"),
      Map.entry("uan", "ㄨㄢ"),
      Map.entry("un", "ㄨㄣ"),
      Map.entry("uen", "ㄨㄣ"),
      Map.entry("uang", "ㄨㄤ"),
      Map.entry("ong", "ㄨㄥ"),
      Map.entry("ueng", "ㄨㄥ"),
      Map.entry("v", "ㄩ"),
      Map.entry("ve", "ㄩㄝ"),
      Map.entry("van", "ㄩㄢ"),
      Map.entry("vn", "ㄩㄣ")
   );
   private static final String[] ZY_TONES = new String[]{"", "", "ˊ", "ˇ", "ˋ", ""};
   private static final String[] RU = new String[]{
      "а",
      "a",
      "б",
      "b",
      "в",
      "v",
      "г",
      "g",
      "д",
      "d",
      "е",
      "e",
      "ё",
      "yo",
      "ж",
      "zh",
      "з",
      "z",
      "и",
      "i",
      "й",
      "y",
      "к",
      "k",
      "л",
      "l",
      "м",
      "m",
      "н",
      "n",
      "о",
      "o",
      "п",
      "p",
      "р",
      "r",
      "с",
      "s",
      "т",
      "t",
      "у",
      "u",
      "ф",
      "f",
      "х",
      "kh",
      "ц",
      "ts",
      "ч",
      "ch",
      "ш",
      "sh",
      "щ",
      "shch",
      "ъ",
      "",
      "ы",
      "y",
      "ь",
      "",
      "э",
      "e",
      "ю",
      "yu",
      "я",
      "ya"
   };
   private static final Map<Character, String> RU_MAP = new HashMap<>();
   private static final String[] KK;
   private static final Map<Character, String> KK_MAP;
   private static final Map<Character, String> HI_CONS;
   private static final Map<Character, String> HI_VOWEL;
   private static final Map<Character, String> HI_SIGN;
   private static final String AR_FROM = "ابتثجحخدذرزسشصضطظعغفقكلمنهوياةءأإآىئؤ";
   private static final String[] AR_TO;
   private static final Map<String, String> AR_WORDS;
   private static final Map<String, Map<String, String>> OWN_AR;
   private static Map<Integer, String> jyutping;
   private static final Map<String, String[][]> OWN_YUE;
   private static Map<String, String> ipa;
   private static final String[] IPA_UNITS;
   private static final Map<String, String> EN_BASE;
   private static final Map<String, Map<String, String>> OWN_EN;
   private static final String[][] EL_PAIRS;
   private static final String EL_FROM = "αβγδεζηθικλμνξοπρσςτυφχψωάέήίόύώϊΐϋΰ";
   private static final String[] EL_TO;
   private static final Map<String, Map<String, String>> OWN_EL;
   private static final Map<String, String[]> OWN;
   private static final String[] UK;
   private static final Map<Character, String> UK_MAP;
   private static final String[] KO_LEAD;
   private static final String[] KO_VOWEL;
   private static final String[] KO_TAIL;
   private static final Map<String, Map<String, String>> OWN_KO;
   private static final String[][] KO_MOVE;
   private static final Set<Integer> KO_K;
   private static final Set<Integer> KO_T;
   private static final Set<Integer> KO_P;

   private Romanizer() {
   }

   public static String of(String text, String language) {
      if (!language.equals("ja") && !Config.get().readings && !peeking()) {
         return null;
      } else {
         return switch (language) {
            case "zh" -> pinyin(text);
            case "zh-TW" -> Config.get().chineseReading.equals("pinyin") ? pinyin(text) : zhuyin(text);
            case "ru" -> ownLetters(russian(text), text);
            case "uk" -> ownLetters(ukrainian(text), text);
            case "el" -> greek(text);
            case "en" -> englishIpa(text);
            case "ar" -> arabic(text);
            case "hi" -> hindi(text);
            case "kk" -> kazakh(text);
            case "yue" -> jyutping(text, true);
            case "ko" -> korean(text);
            case "ja" -> Japanese.line(text);
            default -> null;
         };
      }
   }

   private static boolean peeking() {
      return SpeakitClient.peekKey != null && SpeakitClient.peekKey.isDown();
   }

   public static String plain(String text, String language) {
      if ("en".equals(language)) {
         return null;
      } else {
         String r = "ja".equals(language)
            ? Japanese.romaji(text)
            : ("yue".equals(language) ? jyutping(text, false).replaceAll("[0-9]", "") : (Languages.chinese(language) ? pinyin(text) : of(text, language)));
         return r == null ? null : Normalizer.normalize(r, Form.NFD).replaceAll("\\p{M}", "").replace("ü", "v");
      }
   }

   private static String pinyin(String text) {
      Map<Integer, String> table = table();
      StringBuilder b = new StringBuilder();
      int[] cps = text.codePoints().toArray();

      for (int i = 0; i < cps.length; i++) {
         int cp = cps[i];
         String word = null;
         int len = 0;

         for (int n = Math.min(4, cps.length - i); n >= 2 && word == null; len = n--) {
            word = ZH_WORDS.get(new String(cps, i, n));
         }

         if (word != null) {
            if (b.length() > 0 && b.charAt(b.length() - 1) != ' ') {
               b.append(' ');
            }

            b.append(word);
            i += len - 1;
         } else {
            String py = table.get(cp);
            if (py != null) {
               if (b.length() > 0 && b.charAt(b.length() - 1) != ' ') {
                  b.append(' ');
               }

               b.append(py);
            } else {
               b.append(switch (cp) {
                  case 12290 -> ".";
                  case 65281 -> "!";
                  case 65288 -> " (";
                  case 65289 -> ")";
                  case 65292 -> ",";
                  case 65306 -> ":";
                  case 65311 -> "?";
                  default -> new String(Character.toChars(cp));
               });
            }
         }
      }

      return b.toString().replaceAll("\\s+", " ").trim();
   }

   private static String zhuyin(String text) {
      StringBuilder b = new StringBuilder();

      for (String syl : pinyin(text).split(" ")) {
         if (b.length() > 0) {
            b.append(' ');
         }

         int end = syl.length();

         while (end > 0 && ".,:!?)".indexOf(syl.charAt(end - 1)) >= 0) {
            end--;
         }

         int start = 0;

         while (start < end && syl.charAt(start) == '(') {
            start++;
         }

         b.append(syl, 0, start).append(zhuyinSyllable(syl.substring(start, end))).append(syl.substring(end));
      }

      return b.toString();
   }

   private static String zhuyinSyllable(String syl) {
      String n = Normalizer.normalize(syl.toLowerCase(Locale.ROOT), Form.NFD);
      int tone = n.indexOf(772) >= 0 ? 1 : (n.indexOf(769) >= 0 ? 2 : (n.indexOf(780) >= 0 ? 3 : (n.indexOf(768) >= 0 ? 4 : 5)));
      n = n.replace("ü", "v").replaceAll("\\p{M}", "");
      if (!n.isEmpty() && n.chars().allMatch(Character::isLetter)) {
         if (n.startsWith("yu")) {
            n = "v" + n.substring(2);
         } else if (n.startsWith("yi")) {
            n = n.substring(1);
         } else if (n.startsWith("y")) {
            n = "i" + n.substring(1);
         } else if (n.startsWith("wu")) {
            n = n.substring(1);
         } else if (n.startsWith("w")) {
            n = "u" + n.substring(1);
         }

         String initial = "";
         String rest = n;

         for (String[] in : ZY_INITIALS) {
            if (n.startsWith(in[0])) {
               initial = in[1];
               rest = n.substring(in[0].length());
               break;
            }
         }

         if ((initial.equals("ㄐ") || initial.equals("ㄑ") || initial.equals("ㄒ")) && rest.startsWith("u")) {
            rest = "v" + rest.substring(1);
         }

         String fin;
         if (rest.equals("i") && "ㄓㄔㄕㄖㄗㄘㄙ".contains(initial) && !initial.isEmpty()) {
            fin = "";
         } else {
            fin = ZY_FINALS.get(rest);
            if (fin == null) {
               return syl;
            }
         }

         String mark = ZY_TONES[tone];
         return tone == 5 && !initial.isEmpty() ? "˙" + initial + fin : initial + fin + mark;
      } else {
         return syl;
      }
   }

   public static String tones(String text) {
      StringBuilder b = new StringBuilder();

      for (String syl : pinyin(text).split(" ")) {
         String n = Normalizer.normalize(syl, Form.NFD).replace("ü", "v");
         int tone = n.indexOf(772) >= 0 ? 1 : (n.indexOf(769) >= 0 ? 2 : (n.indexOf(780) >= 0 ? 3 : (n.indexOf(768) >= 0 ? 4 : 5)));
         n = n.replaceAll("\\p{M}", "");
         b.append(n);
         if (!n.isEmpty() && Character.isLetter(n.charAt(n.length() - 1))) {
            b.append(tone);
         }

         b.append(' ');
      }

      return b.toString().trim();
   }

   public static List<String> homophones(String ch) {
      return readAlike(ch, true);
   }

   public static List<String> soundalikes(String ch) {
      return readAlike(ch, false);
   }

   private static List<String> readAlike(String ch, boolean sameTone) {
      String key = tones(ch);
      List<String> out = new ArrayList<>();
      if (!key.isEmpty() && Character.isDigit(key.charAt(key.length() - 1))) {
         if (!sameTone) {
            key = key.substring(0, key.length() - 1);
         }

         for (Entry<Integer, String> e : table().entrySet()) {
            String c = new String(Character.toChars(e.getKey()));
            String k = tones(c);
            if (!sameTone && !k.isEmpty()) {
               k = k.substring(0, k.length() - 1);
            }

            if (!c.equals(ch) && key.equals(k)) {
               out.add(c);
            }
         }

         return out;
      } else {
         return out;
      }
   }

   private static synchronized Map<Integer, String> table() {
      if (pinyin != null) {
         return pinyin;
      } else {
         Map<Integer, String> m = new HashMap<>();

         try {
            Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(Speakit.id("pinyin.txt"));
            if (res.isPresent()) {
               String line;
               try (
                  InputStream in = res.get().open();
                  BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
               ) {
                  while ((line = r.readLine()) != null) {
                     if (!line.isEmpty() && !line.startsWith("#")) {
                        int cp = line.codePointAt(0);
                        m.put(cp, line.substring(Character.charCount(cp)));
                     }
                  }
               }
            }
         } catch (Exception var10) {
            Speakit.LOGGER.warn("Could not read the pinyin table: {}", var10.toString());
         }

         m.put(37804, "gǎo");
         pinyin = m;
         return m;
      }
   }

   private static String russian(String text) {
      StringBuilder b = new StringBuilder();
      char prev = ' ';

      for (char ch : text.toCharArray()) {
         char low = Character.toLowerCase(ch);
         String t = RU_MAP.get(low);
         if (t == null) {
            b.append(ch);
         } else {
            if (low == 1077 && (!Character.isLetter(prev) || "аеёиоуыэюяъь".indexOf(Character.toLowerCase(prev)) >= 0)) {
               t = "ye";
            }

            if (Character.isUpperCase(ch) && !t.isEmpty()) {
               t = Character.toUpperCase(t.charAt(0)) + t.substring(1);
            }

            b.append(t);
         }

         prev = ch;
      }

      return b.toString();
   }

   private static String kazakh(String text) {
      StringBuilder b = new StringBuilder();

      for (char ch : text.toCharArray()) {
         String t = KK_MAP.get(Character.toLowerCase(ch));
         if (t == null) {
            b.append(ch);
         } else {
            b.append(Character.isUpperCase(ch) && !t.isEmpty() ? Character.toUpperCase(t.charAt(0)) + t.substring(1) : t);
         }
      }

      return b.toString();
   }

   private static String hindi(String text) {
      StringBuilder b = new StringBuilder();
      int n = text.length();

      for (int i = 0; i < n; i++) {
         char ch = text.charAt(i);
         String cons = HI_CONS.get(ch);
         if (cons != null) {
            int j = i + 1;
            if (j < n && text.charAt(j) == 2364) {
               cons = switch (ch) {
                  case 'क' -> "q";
                  case 'ख' -> "kh";
                  case 'ग' -> "gh";
                  default -> cons;
                  case 'ज' -> "z";
                  case 'ड' -> "r";
                  case 'ढ' -> "rh";
                  case 'फ' -> "f";
               };
               j++;
            }

            b.append(cons);
            char next = j < n ? text.charAt(j) : 32;
            if (next == 2381) {
               i = j;
            } else if (HI_SIGN.containsKey(next)) {
               b.append(HI_SIGN.get(next));
               i = j;
            } else {
               boolean end = j >= n || !Character.isLetter(next) && next != 2305 && next != 2306;
               if (!end) {
                  b.append('a');
               }

               i = j - 1;
            }
         } else if (HI_VOWEL.containsKey(ch)) {
            b.append(HI_VOWEL.get(ch));
         } else if (ch == 2306 || ch == 2305) {
            b.append('n');
         } else if (ch == 2307) {
            b.append('h');
         } else if (!HI_SIGN.containsKey(ch) && ch != 2381 && ch != 2364) {
            b.append(ch);
         }
      }

      String r = b.toString();
      return r.isEmpty() ? r : Character.toUpperCase(r.charAt(0)) + r.substring(1);
   }

   private static String arabic(String text) {
      String whole = AR_WORDS.get(text.trim());
      if (whole != null) {
         return whole;
      } else if (text.indexOf(32) > 0) {
         StringBuilder out = new StringBuilder();

         for (String w : text.split(" ")) {
            if (out.length() > 0) {
               out.append(' ');
            }

            String core = w.replaceAll("[.،؟!:]+$", "");
            String known = AR_WORDS.get(core);
            out.append(known != null ? known + w.substring(core.length()).replace('،', ',').replace('؟', '?') : arabic(w));
         }

         return out.toString();
      } else {
         String own = ownLanguage();
         Map<String, String> arOwn = own == null ? Map.of() : OWN_AR.getOrDefault(own, Map.of());
         StringBuilder b = new StringBuilder();

         for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int k = "ابتثجحخدذرزسشصضطظعغفقكلمنهوياةءأإآىئؤ".indexOf(c);
            if (k < 0) {
               if (c < 1611 || c > 1631) {
                  b.append(c);
               }
            } else {
               String t = AR_TO[k];
               if (arOwn.containsKey(t)) {
                  t = arOwn.get(t);
               }

               boolean prevLetter = i > 0 && "ابتثجحخدذرزسشصضطظعغفقكلمنهوياةءأإآىئؤ".indexOf(text.charAt(i - 1)) >= 0;
               if ((c == 1608 || c == 1610) && prevLetter) {
                  t = c == 1608 ? "u" : "i";
               }

               b.append(t);
            }
         }

         return b.toString();
      }
   }

   private static String jyutping(String text, boolean ownLetters) {
      if (jyutping == null) {
         Map<Integer, String> m = new HashMap<>();

         try {
            Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(Speakit.id("jyutping.txt"));
            if (res.isPresent()) {
               String line;
               try (BufferedReader r = new BufferedReader(new InputStreamReader(res.get().open(), StandardCharsets.UTF_8))) {
                  while ((line = r.readLine()) != null) {
                     if (!line.isEmpty() && !line.startsWith("#")) {
                        int cp = line.codePointAt(0);
                        m.put(cp, line.substring(Character.charCount(cp)));
                     }
                  }
               }
            }
         } catch (Exception var17) {
            Speakit.LOGGER.warn("Could not read the Jyutping table: {}", var17.toString());
         }

         m.put(34315, "ping4");
         m.put(21602, "ni1");
         jyutping = m;
      }

      StringBuilder b = new StringBuilder();

      for (int cp : text.codePoints().toArray()) {
         String j = jyutping.get(cp);
         if (j != null) {
            if (b.length() > 0 && b.charAt(b.length() - 1) != ' ') {
               b.append(' ');
            }

            b.append(j);
         } else if (!Character.isWhitespace(cp)) {
            b.appendCodePoint(cp);
         }
      }

      String out = b.toString().trim();
      String own = ownLetters ? ownLanguage() : null;
      if (own == null) {
         return out;
      } else {
         out = out.replaceAll("[0-9]", "");
         String[][] rules = OWN_YUE.get(own);
         if (rules == null) {
            return out;
         } else {
            StringBuilder w = new StringBuilder();

            for (String syl : out.split(" ")) {
               for (String[] r : rules) {
                  syl = syl.replace(r[0], r[1]);
               }

               w.append(w.length() > 0 ? " " : "").append(syl);
            }

            return w.toString();
         }
      }
   }

   private static String englishIpa(String text) {
      if (ipa == null) {
         Map<String, String> m = new HashMap<>();

         try {
            Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(Speakit.id("ipa_en.txt"));
            if (res.isPresent()) {
               String line;
               try (BufferedReader r = new BufferedReader(new InputStreamReader(res.get().open(), StandardCharsets.UTF_8))) {
                  while ((line = r.readLine()) != null) {
                     int tab = line.indexOf(9);
                     if (tab > 0 && !line.startsWith("#")) {
                        m.put(line.substring(0, tab), line.substring(tab + 1));
                     }
                  }
               }
            }
         } catch (Exception var9) {
            Speakit.LOGGER.warn("Could not read the English pronunciations: {}", var9.toString());
         }

         ipa = m;
      }

      List<String> out = new ArrayList<>();

      for (String w : text.toLowerCase(Locale.ROOT).split("[^a-z']+")) {
         String p = ipa.get(w.replaceAll("^'+|'+$", ""));
         if (p != null) {
            out.add(p);
         }
      }

      if (out.isEmpty()) {
         return null;
      } else {
         String own = ownLanguage();
         Map<String, String> m = own == null ? null : OWN_EN.get(own);
         if (m == null) {
            return "/" + String.join(" ", out) + "/";
         } else {
            List<String> said = new ArrayList<>();

            for (String wx : out) {
               said.add(respell(wx, m));
            }

            return String.join(" ", said);
         }
      }
   }

   private static Map<String, String> m(String... kv) {
      Map<String, String> out = new HashMap<>();

      for (int i = 0; i + 1 < kv.length; i += 2) {
         out.put(kv[i], kv[i + 1]);
      }

      return out;
   }

   private static String respell(String word, Map<String, String> own) {
      StringBuilder b = new StringBuilder();
      int i = 0;

      while (i < word.length()) {
         String unit = null;

         for (String u : IPA_UNITS) {
            if (word.startsWith(u, i)) {
               unit = u;
               break;
            }
         }

         if (unit == null) {
            unit = String.valueOf(word.charAt(i));
         }

         i += unit.length();
         if (!unit.equals("ː")) {
            String t = own.get(unit);
            if (t == null && unit.endsWith("ː")) {
               String shortU = unit.substring(0, unit.length() - 1);
               t = own.getOrDefault(shortU, EN_BASE.getOrDefault(shortU, shortU));
            }

            if (t == null) {
               t = EN_BASE.getOrDefault(unit, unit);
            }

            b.append(t);
         }
      }

      return b.toString();
   }

   private static String ownLanguage() {
      return !Config.get().readingLetters.equals("own") ? null : mother();
   }

   static String mother() {
      String game = Minecraft.getInstance().getLanguageManager().getSelected();
      String l = game.length() >= 2 ? game.substring(0, 2) : game;
      if (l.equals("en")) {
         String device = System.getProperty("user.language.format", System.getProperty("user.language", ""));
         if (device.isEmpty() || device.equals("en")) {
            device = System.getProperty("user.language", "");
         }

         if ((device.isEmpty() || device.equals("en")) && System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            device = windowsLanguage();
         }

         if (device != null && device.length() >= 2) {
            l = device.substring(0, 2);
         }
      }

      return !l.equals("nb") && !l.equals("nn") ? l : "no";
   }

   private static String windowsLanguage() {
      try {
         int primary = Kernel32.INSTANCE.GetUserDefaultLCID().intValue() & 1023;

         return switch (primary) {
            case 1 -> "ar";
            case 4 -> "zh";
            case 6 -> "da";
            case 7 -> "de";
            case 8 -> "el";
            case 10 -> "es";
            case 11 -> "fi";
            case 12 -> "fr";
            case 14 -> "hu";
            case 16 -> "it";
            case 17 -> "ja";
            case 18 -> "ko";
            case 19 -> "nl";
            case 20 -> "no";
            case 21 -> "pl";
            case 22 -> "pt";
            case 25 -> "ru";
            case 29 -> "sv";
            case 31 -> "tr";
            case 34 -> "uk";
            case 100 -> "fil";
            default -> "";
         };
      } catch (Throwable var1) {
         return "";
      }
   }

   private static String greek(String text) {
      String own = ownLanguage();
      Map<String, String> letters = own == null ? Map.of() : OWN_EL.getOrDefault(own, Map.of());
      StringBuilder b = new StringBuilder();
      String low = text.toLowerCase(Locale.ROOT);
      int i = 0;

      while (i < text.length()) {
         boolean upper = Character.isUpperCase(text.charAt(i));
         String t = null;
         int used = 1;
         int v = i + 1 < low.length() ? "αεηάέή".indexOf(low.charAt(i)) : -1;
         if (v >= 0 && "υύ".indexOf(low.charAt(i + 1)) >= 0) {
            boolean stress = v >= 3 || low.charAt(i + 1) == 973;
            String vowel = new String[]{"a", "e", "i"}[v % 3];
            if (stress) {
               vowel = accent(vowel);
            }

            char next = i + 2 < low.length() ? low.charAt(i + 2) : 32;
            boolean voiceless = "θκξπστφχψς".indexOf(next) >= 0 || !Character.isLetter(next);
            t = vowel + (voiceless ? "f" : "v");
            used = 2;
         }

         for (String[] p : t == null ? EL_PAIRS : new String[0][]) {
            if (low.startsWith(p[0], i)) {
               boolean start = i == 0 || !Character.isLetter(low.charAt(i - 1));
               t = !start && p[0].equals("μπ") ? "mb" : (!start && p[0].equals("ντ") ? "nd" : p[1]);
               if (p[0].startsWith("ου") && letters.containsKey("ου")) {
                  t = p[0].equals("ού") ? accent(letters.get("ου")) : letters.get("ου");
               }

               used = 2;
               break;
            }
         }

         if (t == null) {
            String own1 = letters.get(String.valueOf(low.charAt(i) == 962 ? 'σ' : low.charAt(i)));
            int k = "αβγδεζηθικλμνξοπρσςτυφχψωάέήίόύώϊΐϋΰ".indexOf(low.charAt(i));
            t = own1 != null ? own1 : (k >= 0 ? EL_TO[k] : String.valueOf(text.charAt(i)));
         }

         if (upper && !t.isEmpty()) {
            t = Character.toUpperCase(t.charAt(0)) + t.substring(1);
         }

         b.append(t);
         i += used;
      }

      return b.toString();
   }

   private static String ownLetters(String standard, String text) {
      if (!Config.get().readingLetters.equals("own")) {
         return standard;
      } else {
         String[] own = OWN.get(mother());
         if (own == null) {
            return standard;
         } else {
            boolean ukrainian = text.codePoints().anyMatch(cp -> "іїєґ".indexOf(cp) >= 0);
            StringBuilder b = new StringBuilder();
            char prev = ' ';

            for (char ch : text.toCharArray()) {
               char low = Character.toLowerCase(ch);
               int k = "жхцчшщ".indexOf(low);
               String j = own[6];
               boolean afterVowel = "аеёиоуыэюяіїєъь".indexOf(Character.toLowerCase(prev)) >= 0 || !Character.isLetter(prev);
               String t;
               if (k >= 0) {
                  t = own[k];
               } else if (low == 1091) {
                  t = own[7];
               } else if (low == 1074) {
                  t = own[8];
               } else if (low != 1099 && (!ukrainian || low != 1080)) {
                  if (low == 1103) {
                     t = j + "a";
                  } else if (low == 1102) {
                     t = j + own[7];
                  } else if (low == 1105) {
                     t = j + "o";
                  } else if (low == 1108) {
                     t = j + "e";
                  } else if (low == 1111) {
                     t = j + "i";
                  } else if (low == 1081) {
                     t = j.equals("i") ? "ï" : j;
                  } else if (low == 1077 && !ukrainian && afterVowel) {
                     t = j + "e";
                  } else {
                     Map<Character, String> map = ukrainian ? UK_MAP : RU_MAP;
                     t = map.get(low);
                     if (t == null) {
                        t = String.valueOf(ch);
                     } else if (low == 1077 && !ukrainian) {
                        t = "e";
                     }
                  }
               } else {
                  t = own[9];
               }

               if (Character.isUpperCase(ch) && !t.isEmpty()) {
                  t = Character.toUpperCase(t.charAt(0)) + t.substring(1);
               }

               b.append(t);
               prev = ch;
            }

            return b.toString();
         }
      }
   }

   private static String accent(String s) {
      int last = s.length() - 1;
      char c = s.charAt(last);

      String acc = switch (c) {
         case 'a' -> "á";
         case 'e' -> "é";
         case 'i' -> "í";
         case 'o' -> "ó";
         case 'u' -> "ú";
         default -> String.valueOf(c);
      };
      return s.substring(0, last) + acc;
   }

   private static String ukrainian(String text) {
      StringBuilder b = new StringBuilder();

      for (char ch : text.toCharArray()) {
         String t = UK_MAP.get(Character.toLowerCase(ch));
         if (t == null) {
            b.append(ch);
         } else {
            if (Character.isUpperCase(ch) && !t.isEmpty()) {
               t = Character.toUpperCase(t.charAt(0)) + t.substring(1);
            }

            b.append(t);
         }
      }

      return b.toString();
   }

   private static boolean in(Set<Integer> set, int tail) {
      return set.contains(tail);
   }

   private static String korean(String text) {
      String own = ownLanguage();
      Map<String, String> m = own == null ? Map.of() : OWN_KO.getOrDefault(own, Map.of());
      int[] cps = text.codePoints().toArray();
      int n = cps.length;
      String[] lead = new String[n];
      String[] tail = new String[n];
      int[] li = new int[n];
      int[] ti = new int[n];

      for (int k = 0; k < n; k++) {
         if (cps[k] >= 44032 && cps[k] <= 55203) {
            int i = cps[k] - 44032;
            li[k] = i / 588;
            ti[k] = i % 28;
            lead[k] = KO_LEAD[li[k]];
            tail[k] = KO_TAIL[ti[k]];
         }
      }

      for (int kx = 0; kx + 1 < n; kx++) {
         if (lead[kx] != null && lead[kx + 1] != null && ti[kx] != 0) {
            int t = ti[kx];
            int l = li[kx + 1];
            if (l == 11) {
               tail[kx] = KO_MOVE[t][0];
               if (!KO_MOVE[t][1].isEmpty() || t == 27) {
                  lead[kx + 1] = KO_MOVE[t][1];
               }
            } else if (l != 2 && l != 6) {
               if (l == 5) {
                  if (t != 8 && t != 4) {
                     lead[kx + 1] = "n";
                     if (in(KO_K, t)) {
                        tail[kx] = "ng";
                     } else if (in(KO_P, t)) {
                        tail[kx] = "m";
                     }
                  } else {
                     tail[kx] = "l";
                     lead[kx + 1] = "l";
                  }
               } else if (t != 27 || l != 0 && l != 3 && l != 12) {
                  if (l == 18 && (in(KO_K, t) || in(KO_T, t) || in(KO_P, t))) {
                     lead[kx + 1] = in(KO_K, t) ? "k" : (in(KO_P, t) ? "p" : (t == 22 ? "ch" : "t"));
                     tail[kx] = "";
                  }
               } else {
                  tail[kx] = "";
                  lead[kx + 1] = l == 0 ? "k" : (l == 3 ? "t" : "ch");
               }
            } else if (in(KO_K, t)) {
               tail[kx] = "ng";
            } else if (in(KO_T, t)) {
               tail[kx] = "n";
            } else if (in(KO_P, t)) {
               tail[kx] = "m";
            } else if (t == 8 && l == 2) {
               lead[kx + 1] = "l";
            }
         }
      }

      StringBuilder b = new StringBuilder();

      for (int kxx = 0; kxx < n; kxx++) {
         if (lead[kxx] == null) {
            b.appendCodePoint(cps[kxx]);
         } else {
            String ld = lead[kxx];
            String vowel = KO_VOWEL[(cps[kxx] - 44032) % 588 / 28];
            if (!m.isEmpty()) {
               ld = m.getOrDefault(ld, ld);
               String glide = vowel.startsWith("y") ? m.getOrDefault("y", "y") : "";
               String rest = vowel.startsWith("y") ? vowel.substring(1) : vowel;
               vowel = glide + m.getOrDefault(rest, rest);
            }

            b.append(ld).append(vowel).append(tail[kxx]);
         }
      }

      return b.toString();
   }

   static {
      for (int i = 0; i < RU.length; i += 2) {
         RU_MAP.put(RU[i].charAt(0), RU[i + 1]);
      }

      KK = new String[]{
         "а",
         "a",
         "ә",
         "ä",
         "б",
         "b",
         "в",
         "v",
         "г",
         "g",
         "ғ",
         "ğ",
         "д",
         "d",
         "е",
         "e",
         "ё",
         "io",
         "ж",
         "j",
         "з",
         "z",
         "и",
         "i",
         "й",
         "i",
         "к",
         "k",
         "қ",
         "q",
         "л",
         "l",
         "м",
         "m",
         "н",
         "n",
         "ң",
         "ñ",
         "о",
         "o",
         "ө",
         "ö",
         "п",
         "p",
         "р",
         "r",
         "с",
         "s",
         "т",
         "t",
         "у",
         "u",
         "ұ",
         "ū",
         "ү",
         "ü",
         "ф",
         "f",
         "х",
         "h",
         "һ",
         "h",
         "ц",
         "ts",
         "ч",
         "ch",
         "ш",
         "ş",
         "щ",
         "şş",
         "ъ",
         "",
         "ы",
         "y",
         "і",
         "ı",
         "ь",
         "",
         "э",
         "e",
         "ю",
         "iu",
         "я",
         "ia"
      };
      KK_MAP = new HashMap<>();

      for (int i = 0; i < KK.length; i += 2) {
         KK_MAP.put(KK[i].charAt(0), KK[i + 1]);
      }

      HI_CONS = new HashMap<>();
      HI_VOWEL = new HashMap<>();
      HI_SIGN = new HashMap<>();
      String[] c = new String[]{
         "क",
         "k",
         "ख",
         "kh",
         "ग",
         "g",
         "घ",
         "gh",
         "ङ",
         "n",
         "च",
         "ch",
         "छ",
         "chh",
         "ज",
         "j",
         "झ",
         "jh",
         "ञ",
         "n",
         "ट",
         "t",
         "ठ",
         "th",
         "ड",
         "d",
         "ढ",
         "dh",
         "ण",
         "n",
         "त",
         "t",
         "थ",
         "th",
         "द",
         "d",
         "ध",
         "dh",
         "न",
         "n",
         "प",
         "p",
         "फ",
         "ph",
         "ब",
         "b",
         "भ",
         "bh",
         "म",
         "m",
         "य",
         "y",
         "र",
         "r",
         "ल",
         "l",
         "व",
         "v",
         "श",
         "sh",
         "ष",
         "sh",
         "स",
         "s",
         "ह",
         "h",
         "ळ",
         "l"
      };

      for (int i = 0; i < c.length; i += 2) {
         HI_CONS.put(c[i].charAt(0), c[i + 1]);
      }

      String[] nukta = new String[]{"q", "kh", "gh", "z", "r", "rh", "f"};

      for (int i = 0; i < nukta.length; i++) {
         HI_CONS.put((char)(2392 + i), nukta[i]);
      }

      String[] v = new String[]{
         "ऑ",
         "o",
         "ऍ",
         "e",
         "ऎ",
         "e",
         "ऒ",
         "o",
         "अ",
         "a",
         "आ",
         "aa",
         "इ",
         "i",
         "ई",
         "ee",
         "उ",
         "u",
         "ऊ",
         "oo",
         "ऋ",
         "ri",
         "ए",
         "e",
         "ऐ",
         "ai",
         "ओ",
         "o",
         "औ",
         "au"
      };

      for (int i = 0; i < v.length; i += 2) {
         HI_VOWEL.put(v[i].charAt(0), v[i + 1]);
      }

      String[] s = new String[]{
         "ॉ", "o", "ॅ", "e", "ॆ", "e", "ॊ", "o", "ा", "aa", "ि", "i", "ी", "ee", "ु", "u", "ू", "oo", "ृ", "ri", "े", "e", "ै", "ai", "ो", "o", "ौ", "au"
      };

      for (int i = 0; i < s.length; i += 2) {
         HI_SIGN.put(s[i].charAt(0), s[i + 1]);
      }

      AR_TO = new String[]{
         "a",
         "b",
         "t",
         "th",
         "j",
         "h",
         "kh",
         "d",
         "dh",
         "r",
         "z",
         "s",
         "sh",
         "s",
         "d",
         "t",
         "z",
         "'",
         "gh",
         "f",
         "q",
         "k",
         "l",
         "m",
         "n",
         "h",
         "w",
         "y",
         "a",
         "a",
         "'",
         "a",
         "i",
         "aa",
         "a",
         "'",
         "'"
      };
      AR_WORDS = Map.ofEntries(
         Map.entry("تفاحة", "tuffaha"),
         Map.entry("خبز", "khubz"),
         Map.entry("دلو ماء", "dalw ma'"),
         Map.entry("شعلة", "shu'la"),
         Map.entry("صندوق", "sunduq"),
         Map.entry("الصندوق", "as-sunduq"),
         Map.entry("طاولة النجارة", "tawilat an-nijara"),
         Map.entry("فرن", "furn"),
         Map.entry("معول خشبي", "mi'wal khashabi"),
         Map.entry("سيف حديدي", "sayf hadidi"),
         Map.entry("ألماس", "almas"),
         Map.entry("جذع البلوط", "jidh' al-ballut"),
         Map.entry("حصاة الرصف", "hasat ar-rasf"),
         Map.entry("سرير أحمر", "sarir ahmar"),
         Map.entry("عصا", "'asa"),
         Map.entry("فحم", "fahm"),
         Map.entry("بيضة", "bayda"),
         Map.entry("بقرة", "baqara"),
         Map.entry("خنزير", "khinzir"),
         Map.entry("خروف", "kharuf"),
         Map.entry("دجاجة", "dajaja"),
         Map.entry("حصان", "hisan"),
         Map.entry("ذئب", "dhi'b"),
         Map.entry("قطة", "qitta"),
         Map.entry("قروي", "qarawi"),
         Map.entry("زومبي", "zombi"),
         Map.entry("هيكل عظمي", "haykal 'azmi"),
         Map.entry("كريبر", "kribar"),
         Map.entry("عنكبوت", "'ankabut"),
         Map.entry("غابة", "ghaba"),
         Map.entry("صحراء", "sahra'"),
         Map.entry("السهول", "as-suhul"),
         Map.entry("محيط", "muhit"),
         Map.entry("أدغال", "adghal"),
         Map.entry("مستنقع", "mustanqa'"),
         Map.entry("أحمر", "ahmar"),
         Map.entry("أزرق", "azraq"),
         Map.entry("أخضر", "akhdar"),
         Map.entry("أصفر", "asfar"),
         Map.entry("أسود", "aswad"),
         Map.entry("أبيض", "abyad"),
         Map.entry("واحد", "wahid"),
         Map.entry("اثنان", "ithnan"),
         Map.entry("ثلاثة", "thalatha"),
         Map.entry("أربعة", "arba'a"),
         Map.entry("خمسة", "khamsa"),
         Map.entry("ستة", "sitta"),
         Map.entry("سبعة", "sab'a"),
         Map.entry("ثمانية", "thamaniya"),
         Map.entry("تسعة", "tis'a"),
         Map.entry("عشرة", "'ashara"),
         Map.entry("أنا", "ana"),
         Map.entry("أسبح", "asbah"),
         Map.entry("أركض", "arkud"),
         Map.entry("أركب", "arkab"),
         Map.entry("حصانًا", "hisanan"),
         Map.entry("في", "fi"),
         Map.entry("قارب", "qarib"),
         Map.entry("أفتح", "aftah"),
         Map.entry("صباح", "sabah"),
         Map.entry("الخير", "al-khayr"),
         Map.entry("خير", "khayr"),
         Map.entry("مرحبًا", "marhaban"),
         Map.entry("كيف", "kayfa"),
         Map.entry("حالك", "haluk"),
         Map.entry("تشرفت", "tasharraftu"),
         Map.entry("بمعرفتك", "bi-ma'rifatik"),
         Map.entry("إنها", "innaha"),
         Map.entry("تمطر", "tumtir"),
         Map.entry("الجو", "al-jaww"),
         Map.entry("مظلم", "muzlim"),
         Map.entry("الخارج", "al-kharij"),
         Map.entry("الشمس", "ash-shams"),
         Map.entry("مشرقة", "mushriqa"),
         Map.entry("تصبح", "tusbih"),
         Map.entry("على", "'ala"),
         Map.entry("أراك", "araka"),
         Map.entry("غدا", "ghadan"),
         Map.entry("اصطدت", "istadtu"),
         Map.entry("سمكة", "samaka"),
         Map.entry("أحتاج", "ahtaj"),
         Map.entry("أن", "an"),
         Map.entry("آكل", "akul"),
         Map.entry("شيئا", "shay'an"),
         Map.entry("حار", "harr"),
         Map.entry("جدا", "jiddan"),
         Map.entry("هنا", "huna"),
         Map.entry("تاجرت", "tajartu"),
         Map.entry("مع", "ma'a")
      );
      OWN_AR = Map.ofEntries(
         Map.entry("tr", Map.of("sh", "ş", "kh", "h", "j", "c", "gh", "ğ", "th", "s", "dh", "z")),
         Map.entry("de", Map.of("sh", "sch", "kh", "ch", "j", "dsch", "y", "j", "th", "s", "dh", "s", "w", "u")),
         Map.entry("es", Map.of("j", "y", "kh", "j", "th", "z", "dh", "d", "w", "u", "h", "j")),
         Map.entry("fr", Map.of("sh", "ch", "j", "dj", "w", "ou", "th", "s", "dh", "z")),
         Map.entry("pl", Map.of("sh", "sz", "kh", "ch", "j", "dż", "y", "j", "w", "ł")),
         Map.entry("hu", Map.of("sh", "s", "s", "sz", "kh", "h", "j", "dzs", "y", "j", "w", "v")),
         Map.entry("nl", Map.of("sh", "sj", "kh", "ch", "j", "dj", "y", "j")),
         Map.entry("it", Map.of("sh", "sc", "j", "gi", "y", "i")),
         Map.entry("pt", Map.of("sh", "ch", "j", "dj", "y", "i", "kh", "rr")),
         Map.entry("sv", Map.of("sh", "sj", "j", "dj", "y", "j")),
         Map.entry("no", Map.of("sh", "sj", "j", "dj", "y", "j")),
         Map.entry("da", Map.of("sh", "sj", "j", "dj", "y", "j")),
         Map.entry("fi", Map.of("sh", "š", "j", "dž", "y", "j", "kh", "h"))
      );
      OWN_YUE = Map.ofEntries(
         Map.entry(
            "tr",
            new String[][]{
               {"aa", "A"},
               {"eoi", "öy"},
               {"eo", "ö"},
               {"oe", "ö"},
               {"yu", "ü"},
               {"j", "y"},
               {"z", "ts"},
               {"c", "ç"},
               {"ei", "ey"},
               {"ai", "ay"},
               {"ui", "uy"},
               {"oi", "oy"},
               {"A", "a"}
            }
         ),
         Map.entry(
            "de",
            new String[][]{
               {"aa", "A"}, {"eoi", "öü"}, {"eo", "ö"}, {"oe", "ö"}, {"yu", "ü"}, {"z", "ts"}, {"c", "tsch"}, {"ei", "ej"}, {"ai", "ai"}, {"A", "a"}
            }
         ),
         Map.entry("es", new String[][]{{"aa", "A"}, {"eoi", "oi"}, {"eo", "o"}, {"oe", "o"}, {"yu", "iu"}, {"j", "y"}, {"z", "ts"}, {"c", "ch"}, {"A", "a"}}),
         Map.entry(
            "fr",
            new String[][]{
               {"aa", "A"}, {"eoi", "eui"}, {"eo", "eu"}, {"oe", "eu"}, {"yu", "u"}, {"u", "ou"}, {"j", "y"}, {"z", "ts"}, {"c", "tch"}, {"A", "a"}
            }
         ),
         Map.entry("it", new String[][]{{"aa", "A"}, {"eo", "o"}, {"oe", "o"}, {"yu", "iu"}, {"j", "i"}, {"z", "ts"}, {"c", "ci"}, {"A", "a"}}),
         Map.entry("pt", new String[][]{{"aa", "A"}, {"eo", "ô"}, {"oe", "ô"}, {"yu", "iu"}, {"j", "i"}, {"z", "ts"}, {"c", "tch"}, {"A", "a"}}),
         Map.entry("pl", new String[][]{{"aa", "A"}, {"eo", "o"}, {"oe", "o"}, {"yu", "ju"}, {"z", "c"}, {"c", "cz"}, {"A", "a"}}),
         Map.entry("hu", new String[][]{{"aa", "A"}, {"eo", "ö"}, {"oe", "ö"}, {"yu", "ü"}, {"z", "c"}, {"c", "cs"}, {"s", "sz"}, {"A", "a"}}),
         Map.entry("fi", new String[][]{{"aa", "A"}, {"eo", "ö"}, {"oe", "ö"}, {"yu", "y"}, {"z", "ts"}, {"c", "tš"}, {"A", "aa"}}),
         Map.entry("sv", new String[][]{{"aa", "A"}, {"eo", "ö"}, {"oe", "ö"}, {"yu", "y"}, {"u", "o"}, {"z", "ts"}, {"c", "tj"}, {"A", "a"}}),
         Map.entry("no", new String[][]{{"aa", "A"}, {"eo", "ø"}, {"oe", "ø"}, {"yu", "y"}, {"u", "o"}, {"z", "ts"}, {"c", "tsj"}, {"A", "a"}}),
         Map.entry("da", new String[][]{{"aa", "A"}, {"eo", "ø"}, {"oe", "ø"}, {"yu", "y"}, {"z", "ts"}, {"c", "tj"}, {"A", "a"}}),
         Map.entry("nl", new String[][]{{"aa", "A"}, {"eo", "eu"}, {"oe", "eu"}, {"yu", "uu"}, {"u", "oe"}, {"z", "ts"}, {"c", "tsj"}, {"A", "aa"}})
      );
      IPA_UNITS = new String[]{"tʃ", "dʒ", "eɪ", "aɪ", "oʊ", "aʊ", "ɔɪ", "iː", "uː", "ɑː", "ɔː", "ɜː"};
      EN_BASE = Map.ofEntries(
         Map.entry("ɡ", "g"),
         Map.entry("ɑ", "a"),
         Map.entry("ɔ", "o"),
         Map.entry("ʊ", "u"),
         Map.entry("ɪ", "i"),
         Map.entry("ɛ", "e"),
         Map.entry("æ", "e"),
         Map.entry("ʌ", "a"),
         Map.entry("ə", "e"),
         Map.entry("ɜ", "er"),
         Map.entry("ŋ", "ng"),
         Map.entry("θ", "t"),
         Map.entry("ð", "d"),
         Map.entry("ʃ", "sh"),
         Map.entry("ʒ", "zh"),
         Map.entry("tʃ", "ch"),
         Map.entry("dʒ", "j"),
         Map.entry("eɪ", "ei"),
         Map.entry("aɪ", "ai"),
         Map.entry("oʊ", "ou"),
         Map.entry("aʊ", "au"),
         Map.entry("ɔɪ", "oi")
      );
      OWN_EN = Map.ofEntries(
         Map.entry(
            "tr",
            m(
               "tʃ",
               "ç",
               "dʒ",
               "c",
               "ʃ",
               "ş",
               "ʒ",
               "j",
               "j",
               "y",
               "w",
               "v",
               "ə",
               "ı",
               "æ",
               "e",
               "ɜ",
               "ö",
               "eɪ",
               "ey",
               "aɪ",
               "ay",
               "oʊ",
               "o",
               "aʊ",
               "av",
               "ɔɪ",
               "oy"
            )
         ),
         Map.entry(
            "de",
            m(
               "tʃ",
               "tsch",
               "dʒ",
               "dsch",
               "ʃ",
               "sch",
               "ʒ",
               "sch",
               "v",
               "w",
               "z",
               "s",
               "æ",
               "ä",
               "ɜ",
               "ö",
               "iː",
               "ie",
               "eɪ",
               "ej",
               "aɪ",
               "ei",
               "oʊ",
               "ou",
               "aʊ",
               "au",
               "ɔɪ",
               "eu",
               "θ",
               "s"
            )
         ),
         Map.entry("es", m("tʃ", "ch", "dʒ", "y", "ʃ", "sh", "ʒ", "y", "j", "y", "w", "u", "z", "s", "h", "j", "θ", "z", "æ", "a", "ə", "a", "ɜ", "er")),
         Map.entry(
            "fr",
            m(
               "tʃ",
               "tch",
               "dʒ",
               "dj",
               "ʃ",
               "ch",
               "ʒ",
               "j",
               "j",
               "y",
               "w",
               "ou",
               "u",
               "ou",
               "uː",
               "ou",
               "ʊ",
               "ou",
               "æ",
               "a",
               "ɛ",
               "è",
               "ɜ",
               "eu",
               "aɪ",
               "aï",
               "oʊ",
               "o",
               "aʊ",
               "aou",
               "ɔɪ",
               "oï",
               "θ",
               "s",
               "ð",
               "z"
            )
         ),
         Map.entry("it", m("tʃ", "ci", "dʒ", "gi", "ʃ", "sc", "j", "i", "w", "u", "z", "s", "æ", "e", "ɜ", "er")),
         Map.entry(
            "pt", m("tʃ", "tch", "dʒ", "dj", "ʃ", "ch", "ʒ", "j", "j", "i", "w", "u", "h", "rr", "æ", "é", "ɛ", "é", "ɔ", "ó", "ə", "a", "ɜ", "êr", "ɔɪ", "ói")
         ),
         Map.entry("pl", m("tʃ", "cz", "dʒ", "dż", "ʃ", "sz", "ʒ", "ż", "w", "ł", "v", "w", "ɪ", "y", "eɪ", "ej", "aɪ", "aj", "ɔɪ", "oj")),
         Map.entry(
            "hu",
            m(
               "tʃ",
               "cs",
               "dʒ",
               "dzs",
               "ʃ",
               "s",
               "s",
               "sz",
               "ʒ",
               "zs",
               "w",
               "v",
               "ə",
               "ö",
               "ɑ",
               "á",
               "iː",
               "í",
               "uː",
               "ú",
               "ɜ",
               "ö",
               "eɪ",
               "éj",
               "aɪ",
               "áj",
               "ɔɪ",
               "oj"
            )
         ),
         Map.entry("fi", m("tʃ", "tš", "dʒ", "dž", "ʃ", "š", "ʒ", "ž", "w", "v", "z", "s", "æ", "ä", "iː", "ii", "uː", "uu", "ɑː", "aa", "ɔː", "oo", "ɜ", "ö")),
         Map.entry(
            "sv",
            m("tʃ", "tj", "dʒ", "dj", "ʃ", "sj", "ʒ", "sj", "z", "s", "u", "o", "uː", "o", "ʊ", "o", "æ", "ä", "ɜ", "ö", "eɪ", "ej", "aɪ", "aj", "ɔɪ", "åj")
         ),
         Map.entry(
            "no",
            m("tʃ", "tsj", "dʒ", "dsj", "ʃ", "sj", "ʒ", "sj", "z", "s", "u", "o", "uː", "o", "ʊ", "o", "æ", "æ", "ɜ", "ø", "eɪ", "ei", "aɪ", "ai", "ɔɪ", "åi")
         ),
         Map.entry("da", m("tʃ", "tj", "dʒ", "dj", "ʃ", "sj", "ʒ", "sj", "z", "s", "æ", "æ", "ɜ", "ø", "eɪ", "ej", "aɪ", "aj", "ɔɪ", "oj")),
         Map.entry("nl", m("tʃ", "tsj", "dʒ", "dzj", "ʃ", "sj", "ʒ", "zj", "u", "oe", "uː", "oe", "ʊ", "oe", "iː", "ie", "ɜ", "eu", "eɪ", "ee", "oʊ", "oo")),
         Map.entry(
            "ru",
            m(
               "p",
               "п",
               "b",
               "б",
               "t",
               "т",
               "d",
               "д",
               "k",
               "к",
               "ɡ",
               "г",
               "f",
               "ф",
               "v",
               "в",
               "θ",
               "с",
               "ð",
               "з",
               "s",
               "с",
               "z",
               "з",
               "ʃ",
               "ш",
               "ʒ",
               "ж",
               "tʃ",
               "ч",
               "dʒ",
               "дж",
               "h",
               "х",
               "m",
               "м",
               "n",
               "н",
               "ŋ",
               "нг",
               "l",
               "л",
               "r",
               "р",
               "j",
               "й",
               "w",
               "у",
               "i",
               "и",
               "ɪ",
               "и",
               "e",
               "э",
               "ɛ",
               "э",
               "æ",
               "э",
               "a",
               "а",
               "ɑ",
               "а",
               "ʌ",
               "а",
               "ə",
               "а",
               "o",
               "о",
               "ɔ",
               "о",
               "u",
               "у",
               "ʊ",
               "у",
               "ɜ",
               "ё",
               "eɪ",
               "эй",
               "aɪ",
               "ай",
               "oʊ",
               "оу",
               "aʊ",
               "ау",
               "ɔɪ",
               "ой"
            )
         ),
         Map.entry(
            "uk",
            m(
               "p",
               "п",
               "b",
               "б",
               "t",
               "т",
               "d",
               "д",
               "k",
               "к",
               "ɡ",
               "ґ",
               "f",
               "ф",
               "v",
               "в",
               "θ",
               "с",
               "ð",
               "з",
               "s",
               "с",
               "z",
               "з",
               "ʃ",
               "ш",
               "ʒ",
               "ж",
               "tʃ",
               "ч",
               "dʒ",
               "дж",
               "h",
               "г",
               "m",
               "м",
               "n",
               "н",
               "ŋ",
               "нг",
               "l",
               "л",
               "r",
               "р",
               "j",
               "й",
               "w",
               "у",
               "i",
               "і",
               "ɪ",
               "і",
               "e",
               "е",
               "ɛ",
               "е",
               "æ",
               "е",
               "a",
               "а",
               "ɑ",
               "а",
               "ʌ",
               "а",
               "ə",
               "а",
               "o",
               "о",
               "ɔ",
               "о",
               "u",
               "у",
               "ʊ",
               "у",
               "ɜ",
               "ьо",
               "eɪ",
               "ей",
               "aɪ",
               "ай",
               "oʊ",
               "оу",
               "aʊ",
               "ау",
               "ɔɪ",
               "ой"
            )
         )
      );
      EL_PAIRS = new String[][]{
         {"ου", "ou"},
         {"ού", "oú"},
         {"αι", "e"},
         {"αί", "é"},
         {"ει", "i"},
         {"εί", "í"},
         {"οι", "i"},
         {"οί", "í"},
         {"μπ", "b"},
         {"ντ", "d"},
         {"γκ", "g"},
         {"γγ", "ng"},
         {"τσ", "ts"},
         {"τζ", "tz"}
      };
      EL_TO = new String[]{
         "a",
         "v",
         "g",
         "d",
         "e",
         "z",
         "i",
         "th",
         "i",
         "k",
         "l",
         "m",
         "n",
         "x",
         "o",
         "p",
         "r",
         "s",
         "s",
         "t",
         "i",
         "f",
         "ch",
         "ps",
         "o",
         "á",
         "é",
         "í",
         "í",
         "ó",
         "í",
         "ó",
         "i",
         "í",
         "i",
         "í"
      };
      OWN_EL = Map.ofEntries(
         Map.entry("tr", Map.of("χ", "h", "ξ", "ks", "ου", "u")),
         Map.entry("de", Map.of("χ", "ch", "ου", "u")),
         Map.entry("pl", Map.of("χ", "ch", "ξ", "ks", "ου", "u")),
         Map.entry("hu", Map.of("χ", "h", "ξ", "ksz", "ου", "u", "σ", "sz", "ψ", "psz")),
         Map.entry("nl", Map.of("χ", "ch", "ξ", "ks", "ου", "oe")),
         Map.entry("fi", Map.of("χ", "h", "ξ", "ks", "ου", "u")),
         Map.entry("sv", Map.of("χ", "ch", "ξ", "ks", "ου", "o")),
         Map.entry("no", Map.of("χ", "kh", "ξ", "ks", "ου", "o")),
         Map.entry("da", Map.of("χ", "kh", "ξ", "ks", "ου", "u")),
         Map.entry("es", Map.of("χ", "j", "ου", "u")),
         Map.entry("it", Map.of("χ", "kh", "ου", "u")),
         Map.entry("pt", Map.of("χ", "kh", "ου", "u")),
         Map.entry("fr", Map.of("χ", "kh"))
      );
      OWN = Map.ofEntries(
         Map.entry("tr", new String[]{"j", "h", "ts", "ç", "ş", "şç", "y", "u", "v", "ı"}),
         Map.entry("de", new String[]{"sch", "ch", "z", "tsch", "sch", "schtsch", "j", "u", "w", "y"}),
         Map.entry("pl", new String[]{"ż", "ch", "c", "cz", "sz", "szcz", "j", "u", "w", "y"}),
         Map.entry("fr", new String[]{"j", "kh", "ts", "tch", "ch", "chtch", "i", "ou", "v", "y"}),
         Map.entry("es", new String[]{"zh", "j", "ts", "ch", "sh", "shch", "i", "u", "v", "y"}),
         Map.entry("pt", new String[]{"j", "kh", "ts", "tch", "ch", "chtch", "i", "u", "v", "y"}),
         Map.entry("it", new String[]{"j", "kh", "z", "c", "sc", "sc", "i", "u", "v", "y"}),
         Map.entry("hu", new String[]{"zs", "h", "c", "cs", "s", "scs", "j", "u", "v", "i"}),
         Map.entry("nl", new String[]{"zj", "ch", "ts", "tsj", "sj", "sjtsj", "j", "oe", "v", "y"}),
         Map.entry("sv", new String[]{"zj", "ch", "ts", "tj", "sj", "sjtj", "j", "u", "v", "y"}),
         Map.entry("no", new String[]{"sj", "kh", "ts", "tsj", "sj", "sjtsj", "j", "u", "v", "y"}),
         Map.entry("da", new String[]{"zj", "kh", "ts", "tj", "sj", "sjtj", "j", "u", "v", "y"}),
         Map.entry("fi", new String[]{"ž", "h", "ts", "tš", "š", "štš", "j", "u", "v", "y"})
      );
      UK = new String[]{
         "а",
         "a",
         "б",
         "b",
         "в",
         "v",
         "г",
         "h",
         "ґ",
         "g",
         "д",
         "d",
         "е",
         "e",
         "є",
         "ye",
         "ж",
         "zh",
         "з",
         "z",
         "и",
         "y",
         "і",
         "i",
         "ї",
         "yi",
         "й",
         "y",
         "к",
         "k",
         "л",
         "l",
         "м",
         "m",
         "н",
         "n",
         "о",
         "o",
         "п",
         "p",
         "р",
         "r",
         "с",
         "s",
         "т",
         "t",
         "у",
         "u",
         "ф",
         "f",
         "х",
         "kh",
         "ц",
         "ts",
         "ч",
         "ch",
         "ш",
         "sh",
         "щ",
         "shch",
         "ь",
         "",
         "ю",
         "yu",
         "я",
         "ya",
         "'",
         "",
         "’",
         ""
      };
      UK_MAP = new HashMap<>();

      for (int i = 0; i < UK.length; i += 2) {
         UK_MAP.put(UK[i].charAt(0), UK[i + 1]);
      }

      KO_LEAD = new String[]{"g", "kk", "n", "d", "tt", "r", "m", "b", "pp", "s", "ss", "", "j", "jj", "ch", "k", "t", "p", "h"};
      KO_VOWEL = new String[]{"a", "ae", "ya", "yae", "eo", "e", "yeo", "ye", "o", "wa", "wae", "oe", "yo", "u", "wo", "we", "wi", "yu", "eu", "ui", "i"};
      KO_TAIL = new String[]{
         "", "k", "k", "k", "n", "n", "n", "t", "l", "k", "m", "l", "l", "l", "p", "l", "m", "p", "p", "t", "t", "ng", "t", "t", "k", "t", "p", "t"
      };
      OWN_KO = Map.ofEntries(
         Map.entry("tr", Map.of("j", "c", "jj", "cc", "ch", "ç", "eo", "o", "eu", "ı", "ae", "e", "oe", "ö", "ui", "ıi")),
         Map.entry("de", Map.of("j", "dsch", "jj", "tsch", "ch", "tsch", "eo", "o", "eu", "ü", "ae", "ä", "oe", "ö", "y", "j")),
         Map.entry("pl", Map.of("j", "dż", "jj", "cz", "ch", "cz", "eo", "o", "eu", "y", "ae", "e", "oe", "we", "y", "j")),
         Map.entry("hu", Map.of("j", "dzs", "jj", "cs", "ch", "cs", "s", "sz", "ss", "sz", "eo", "o", "eu", "ü", "ae", "e", "oe", "ö", "y", "j")),
         Map.entry("nl", Map.of("j", "dj", "jj", "tj", "ch", "tsj", "eo", "o", "eu", "u", "ae", "e", "u", "oe", "y", "j")),
         Map.entry("fi", Map.of("j", "dž", "jj", "tš", "ch", "tš", "eo", "o", "eu", "y", "ae", "ä", "oe", "ö", "y", "j")),
         Map.entry("sv", Map.of("j", "dj", "jj", "tj", "ch", "tj", "eo", "å", "eu", "y", "ae", "ä", "oe", "ö", "y", "j")),
         Map.entry("no", Map.of("j", "dj", "jj", "tj", "ch", "tsj", "eo", "å", "eu", "y", "ae", "æ", "oe", "ø", "y", "j")),
         Map.entry("da", Map.of("j", "dj", "jj", "tj", "ch", "tj", "eo", "å", "eu", "y", "ae", "æ", "oe", "ø", "y", "j")),
         Map.entry("fr", Map.of("j", "dj", "jj", "tch", "ch", "tch", "eo", "o", "ae", "è", "u", "ou", "y", "i")),
         Map.entry("es", Map.of("j", "y", "jj", "ch", "eo", "o", "eu", "u", "ae", "e", "y", "i")),
         Map.entry("pt", Map.of("j", "dj", "jj", "tch", "ch", "tch", "eo", "ó", "eu", "u", "ae", "é", "y", "i")),
         Map.entry("it", Map.of("eo", "o", "eu", "u", "ae", "e", "y", "i"))
      );
      KO_MOVE = new String[][]{
         {"", ""},
         {"", "g"},
         {"", "kk"},
         {"k", "s"},
         {"", "n"},
         {"n", "j"},
         {"", "n"},
         {"", "d"},
         {"", "r"},
         {"l", "g"},
         {"l", "m"},
         {"l", "b"},
         {"l", "s"},
         {"l", "t"},
         {"l", "p"},
         {"", "r"},
         {"", "m"},
         {"", "b"},
         {"p", "s"},
         {"", "s"},
         {"", "ss"},
         {"ng", ""},
         {"", "j"},
         {"", "ch"},
         {"", "k"},
         {"", "t"},
         {"", "p"},
         {"", ""}
      };
      KO_K = Set.of(1, 2, 3, 9, 24);
      KO_T = Set.of(7, 19, 20, 22, 23, 25, 27);
      KO_P = Set.of(14, 17, 18, 26);
   }
}
