package com.speakit.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.speakit.Config;
import com.speakit.Speakit;
import com.speakit.platform.Platform;
import java.io.IOException;
import java.io.Reader;
import java.lang.Character.UnicodeScript;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

public final class Japanese {
   private static volatile boolean started;
   private static volatile Object tokenizer;
   private static Method tokenize;
   private static Method surface;
   private static Method reading;
   private static Method partOfSpeech;
   private static final Map<String, String> CACHE = new ConcurrentHashMap<>();
   private static final Map<String, String> LINES = new ConcurrentHashMap<>();
   private static volatile Map<String, String> fixes;
   private static final Map<String, String> KANA = new HashMap<>();

   private Japanese() {
   }

   public static void prepare() {
      if (!started) {
         started = true;
         Thread t = new Thread(Japanese::load, "speakit-kuromoji");
         t.setDaemon(true);
         t.start();
      }
   }

   private static void load() {
      try {
         Class<?> tk = Class.forName("com.atilika.kuromoji.ipadic.Tokenizer", true, Japanese.class.getClassLoader());
         Class<?> token = Class.forName("com.atilika.kuromoji.ipadic.Token", true, Japanese.class.getClassLoader());
         Object instance = tk.getConstructor().newInstance();
         tokenize = tk.getMethod("tokenize", String.class);
         surface = token.getMethod("getSurface");
         reading = token.getMethod("getReading");
         partOfSpeech = token.getMethod("getPartOfSpeechLevel1");
         tokenizer = instance;
         CACHE.clear();
         LINES.clear();
         Speakit.LOGGER.info("Japanese readings ready (Kuromoji)");
         removeOldCopy();
      } catch (Throwable var3) {
         Speakit.LOGGER.warn("Japanese readings unavailable: {}", var3.toString());
      }
   }

   private static void removeOldCopy() {
      Path dir = Platform.I.configDir().resolve("speakit").resolve("kuromoji");

      for (String name : new String[]{"kuromoji-core-0.9.0.jar", "kuromoji-ipadic-0.9.0.jar"}) {
         try {
            Files.deleteIfExists(dir.resolve(name));
         } catch (IOException var7) {
         }
      }

      try {
         Files.deleteIfExists(dir);
      } catch (IOException var6) {
      }
   }

   static boolean hasKanji(String text) {
      return text.codePoints().anyMatch(cp -> UnicodeScript.of(cp) == UnicodeScript.HAN);
   }

   public static String katakana(String text) {
      prepare();
      String fixed = fix(text);
      if (fixed != null) {
         return fixed;
      } else {
         Object tk = tokenizer;
         return tk != null && hasKanji(text) ? CACHE.computeIfAbsent(text, s -> {
            StringBuilder b = new StringBuilder();

            try {
               for (Object t : (List)tokenize.invoke(tk, s)) {
                  String r = (String)reading.invoke(t);
                  b.append(r != null && !r.equals("*") ? r : (String)surface.invoke(t));
               }
            } catch (ReflectiveOperationException var6) {
               return toKatakana(s);
            }

            return toKatakana(b.toString());
         }) : toKatakana(text);
      }
   }

   public static String hiragana(String text) {
      return toHiragana(katakana(text));
   }

   public static String line(String text) {
      String kana = katakana(text);
      if (hasKanji(kana)) {
         return null;
      } else {
         Config c = Config.get();
         boolean spaced = c.japaneseSpaces && fix(text) == null;
         return LINES.computeIfAbsent(c.japaneseReading + spaced + "|" + text, k -> line(text, kana, c, spaced));
      }
   }

   static String fix(String text) {
      Map<String, String> m = fixes;
      if (m == null) {
         m = loadFixes();
         fixes = m;
      }

      return m.get(text);
   }

   public static void forgetFixes() {
      fixes = null;
      LINES.clear();
      CACHE.clear();
   }

   private static Map<String, String> loadFixes() {
      Map<String, String> out = new HashMap<>();

      try {
         ResourceManager resources = Minecraft.getInstance().getResourceManager();

         for (Resource res : resources.getResourceStack(Speakit.id("reading_overrides.json"))) {
            try (Reader r = res.openAsReader()) {
               JsonObject json = JsonParser.parseReader(r).getAsJsonObject();

               for (Entry<String, JsonElement> e : json.entrySet()) {
                  if (!e.getKey().startsWith("_") && e.getValue().isJsonPrimitive()) {
                     out.put(e.getKey(), toKatakana(e.getValue().getAsString()));
                  }
               }
            }
         }
      } catch (Exception var10) {
         Speakit.LOGGER.warn("Could not read the Japanese reading corrections: {}", var10.toString());
      }

      return out;
   }

   private static String line(String text, String kana, Config c, boolean spaced) {
      List<Japanese.Word> words = spaced ? words(text) : List.of(new Japanese.Word(kana, false));
      String romaji = String.join(" ", words.stream().map(Japanese.Word::romaji).toList());
      String furigana = hasKanji(text) ? String.join(" ", words.stream().map(w -> toHiragana(w.kana())).toList()) : "";
      String var7 = c.japaneseReading;

      return switch (var7) {
         case "none" -> "";
         case "romaji" -> romaji;
         case "furigana" -> furigana;
         default -> furigana.isEmpty() ? romaji : furigana + " · " + romaji;
      };
   }

   static List<Japanese.Word> words(String text) {
      Object tk = tokenizer;
      if (tk == null) {
         return List.of(new Japanese.Word(katakana(text), false));
      } else {
         List<Japanese.Word> out = new ArrayList<>();
         boolean lastKatakana = false;

         try {
            for (Object t : (List)tokenize.invoke(tk, text)) {
               String s = (String)surface.invoke(t);
               String r = (String)reading.invoke(t);
               String w = toKatakana(r != null && !r.equals("*") ? r : s).trim();
               if (!w.isEmpty()) {
                  String pos = (String)partOfSpeech.invoke(t);
                  boolean katakanaWord = s.codePoints().allMatch(cp -> cp >= 12449 && cp <= 12540);
                  boolean joins = !out.isEmpty()
                     && (pos.equals("助動詞") || pos.equals("記号") || katakanaWord && lastKatakana || out.get(out.size() - 1).kana().endsWith("ッ"));
                  if (joins) {
                     Japanese.Word prev = out.remove(out.size() - 1);
                     out.add(new Japanese.Word(prev.kana() + w, false));
                  } else {
                     out.add(new Japanese.Word(w, pos.equals("助詞")));
                  }

                  lastKatakana = katakanaWord;
               }
            }
         } catch (ReflectiveOperationException var13) {
            return List.of(new Japanese.Word(katakana(text), false));
         }

         return out.isEmpty() ? List.of(new Japanese.Word(katakana(text), false)) : out;
      }
   }

   private static String toHiragana(String katakana) {
      StringBuilder b = new StringBuilder();

      for (int cp : katakana.codePoints().toArray()) {
         b.appendCodePoint(cp >= 12449 && cp <= 12534 ? cp - 96 : cp);
      }

      return b.toString();
   }

   private static String toKatakana(String s) {
      StringBuilder b = new StringBuilder();

      for (int cp : s.codePoints().toArray()) {
         b.appendCodePoint(cp >= 12353 && cp <= 12438 ? cp + 96 : cp);
      }

      return b.toString();
   }

   public static String romaji(String text) {
      return romajiOf(katakana(text));
   }

   private static String romajiOf(String k) {
      StringBuilder b = new StringBuilder();
      boolean doubleNext = false;

      for (int i = 0; i < k.length(); i++) {
         char ch = k.charAt(i);
         if (ch == 12483) {
            doubleNext = true;
         } else if (ch == 12540) {
            for (int j = b.length() - 1; j >= 0; j--) {
               if ("aeiou".indexOf(b.charAt(j)) >= 0) {
                  b.append(b.charAt(j));
                  break;
               }
            }
         } else {
            String r = i + 1 < k.length() ? KANA.get(k.substring(i, i + 2)) : null;
            if (r != null) {
               i++;
            } else {
               r = KANA.get(String.valueOf(ch));
            }

            if (r == null) {
               r = switch (ch) {
                  case '　', '・' -> " ";
                  case '、' -> ",";
                  case '。' -> ".";
                  default -> String.valueOf(ch);
               };
            } else if (doubleNext) {
               r = (r.startsWith("ch") ? "t" : r.substring(0, 1)) + r;
            }

            doubleNext = false;
            b.append(r);
         }
      }

      return b.toString();
   }

   static {
      String[] t = new String[]{
         "ア",
         "a",
         "イ",
         "i",
         "ウ",
         "u",
         "エ",
         "e",
         "オ",
         "o",
         "カ",
         "ka",
         "キ",
         "ki",
         "ク",
         "ku",
         "ケ",
         "ke",
         "コ",
         "ko",
         "サ",
         "sa",
         "シ",
         "shi",
         "ス",
         "su",
         "セ",
         "se",
         "ソ",
         "so",
         "タ",
         "ta",
         "チ",
         "chi",
         "ツ",
         "tsu",
         "テ",
         "te",
         "ト",
         "to",
         "ナ",
         "na",
         "ニ",
         "ni",
         "ヌ",
         "nu",
         "ネ",
         "ne",
         "ノ",
         "no",
         "ハ",
         "ha",
         "ヒ",
         "hi",
         "フ",
         "fu",
         "ヘ",
         "he",
         "ホ",
         "ho",
         "マ",
         "ma",
         "ミ",
         "mi",
         "ム",
         "mu",
         "メ",
         "me",
         "モ",
         "mo",
         "ヤ",
         "ya",
         "ユ",
         "yu",
         "ヨ",
         "yo",
         "ラ",
         "ra",
         "リ",
         "ri",
         "ル",
         "ru",
         "レ",
         "re",
         "ロ",
         "ro",
         "ワ",
         "wa",
         "ヰ",
         "i",
         "ヱ",
         "e",
         "ヲ",
         "o",
         "ン",
         "n",
         "ガ",
         "ga",
         "ギ",
         "gi",
         "グ",
         "gu",
         "ゲ",
         "ge",
         "ゴ",
         "go",
         "ザ",
         "za",
         "ジ",
         "ji",
         "ズ",
         "zu",
         "ゼ",
         "ze",
         "ゾ",
         "zo",
         "ダ",
         "da",
         "ヂ",
         "ji",
         "ヅ",
         "zu",
         "デ",
         "de",
         "ド",
         "do",
         "バ",
         "ba",
         "ビ",
         "bi",
         "ブ",
         "bu",
         "ベ",
         "be",
         "ボ",
         "bo",
         "パ",
         "pa",
         "ピ",
         "pi",
         "プ",
         "pu",
         "ペ",
         "pe",
         "ポ",
         "po",
         "ヴ",
         "vu",
         "ァ",
         "a",
         "ィ",
         "i",
         "ゥ",
         "u",
         "ェ",
         "e",
         "ォ",
         "o",
         "ャ",
         "ya",
         "ュ",
         "yu",
         "ョ",
         "yo",
         "ヮ",
         "wa",
         "キャ",
         "kya",
         "キュ",
         "kyu",
         "キョ",
         "kyo",
         "シャ",
         "sha",
         "シュ",
         "shu",
         "ショ",
         "sho",
         "シェ",
         "she",
         "チャ",
         "cha",
         "チュ",
         "chu",
         "チョ",
         "cho",
         "チェ",
         "che",
         "ニャ",
         "nya",
         "ニュ",
         "nyu",
         "ニョ",
         "nyo",
         "ヒャ",
         "hya",
         "ヒュ",
         "hyu",
         "ヒョ",
         "hyo",
         "ミャ",
         "mya",
         "ミュ",
         "myu",
         "ミョ",
         "myo",
         "リャ",
         "rya",
         "リュ",
         "ryu",
         "リョ",
         "ryo",
         "ギャ",
         "gya",
         "ギュ",
         "gyu",
         "ギョ",
         "gyo",
         "ジャ",
         "ja",
         "ジュ",
         "ju",
         "ジョ",
         "jo",
         "ジェ",
         "je",
         "ビャ",
         "bya",
         "ビュ",
         "byu",
         "ビョ",
         "byo",
         "ピャ",
         "pya",
         "ピュ",
         "pyu",
         "ピョ",
         "pyo",
         "ファ",
         "fa",
         "フィ",
         "fi",
         "フェ",
         "fe",
         "フォ",
         "fo",
         "ティ",
         "ti",
         "ディ",
         "di",
         "トゥ",
         "tu",
         "ドゥ",
         "du",
         "ウィ",
         "wi",
         "ウェ",
         "we",
         "ウォ",
         "wo",
         "ヴァ",
         "va",
         "ヴィ",
         "vi",
         "ヴェ",
         "ve",
         "ヴォ",
         "vo",
         "ツァ",
         "tsa"
      };

      for (int i = 0; i < t.length; i += 2) {
         KANA.put(t[i], t[i + 1]);
      }
   }

   static record Word(String kana, boolean particle) {
      String romaji() {
         if (this.particle && this.kana.equals("ハ")) {
            return "wa";
         } else {
            return this.particle && this.kana.equals("ヘ") ? "e" : Japanese.romajiOf(this.kana);
         }
      }
   }
}
