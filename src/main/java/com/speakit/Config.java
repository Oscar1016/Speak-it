package com.speakit;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.speakit.platform.Platform;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Config {
   public static final String[] PENALTIES = new String[]{"delete", "drop", "wipe", "effects", "hearts", "explosion", "mobs", "none"};
   public static final List<Config.Preset> PRESETS = List.of(
      new Config.Preset("beginner", "none", "none", 0, 30, 60),
      new Config.Preset("normal", "delete", "none", 0, 12, 75),
      new Config.Preset("hard", "delete", "effects", 0, 8, 80),
      new Config.Preset("hardcore", "wipe", "hearts", 3, 8, 85),
      new Config.Preset("challenge", "delete", "none", 0, 12, 80)
   );
   public static final String[] UNLOCKS = new String[]{"permanent", "every", "held"};
   public static final int[] EXAM_MINUTES = new int[]{0, 10, 20, 30};
   public static final int[] STRIKES = new int[]{0, 1, 3, 5};
   public static final int[] QUIZ = new int[]{0, 25, 50, 100};
   public static final int[] ANSWER_SECONDS = new int[]{8, 12, 20, 30, 0};
   public static final int TRIES = 3;
   public static final int NO_TIMER_LIMIT = 120;
   public static final String[] EXTRA_PENALTIES = new String[]{"none", "effects", "hearts", "explosion", "mobs"};
   public static final String[] REPEATS = new String[]{"normal", "often"};
   public static final int[] LOOK_CHANCES = new int[]{0, 10, 25, 50};
   public static final String[] TTS_ENGINES = new String[]{"piper", "system", "elevenlabs"};
   public static final String[] VOICE_TYPES = new String[]{"woman", "man", "child", "elder"};
   public static final String ELEVEN_DEFAULT_VOICE = "JBFqnCBsd6RMkjVDRZzb";
   public static final String[] HUD_POSITIONS = new String[]{"top_left", "top_center", "top_right", "middle_left", "middle_right"};
   public static final String[] ENGINES = new String[]{"vosk", "groq", "typing"};
   public static final String[] MODES = new String[]{"read", "recall"};
   public static final String[] JAPANESE_READINGS = new String[]{"both", "furigana", "romaji", "none"};
   public String penalty = "delete";
   public String unlock = "permanent";
   public int examMinutes = 0;
   public String extraPenalty = "none";
   public boolean creatureLock = false;
   public boolean trades = false;
   public String readingLetters = "own";
   public String chineseReading = "pinyin";
   public String repeat = "normal";
   public int lookChance = 0;
   public boolean rewards = true;
   public int strikes = 0;
   public int wordSeconds = 12;
   public int sentenceSeconds = 16;
   public int passScore = 75;
   public boolean sentences = false;
   public int sentenceCooldown = 120;
   public boolean actions = false;
   public int sentenceXp = 7;
   public boolean reviews = false;
   public int reviewCooldown = 300;
   public boolean numbers = false;
   public boolean colors = false;
   public boolean biomes = false;
   public boolean creatures = false;
   public boolean crown = true;
   public boolean giveDictionary = false;
   public boolean dictionaryOnRespawn = false;
   public boolean dailyGoals = true;
   public boolean guideSeen = true;
   public boolean micAsked = true;
   public boolean joinTips = false;
   public boolean streakRewards = true;
   public List<String> exempt = new ArrayList<>(List.of("minecraft:air"));
   public String engine = "vosk";
   public String mode = "read";
   public String japaneseReading = "both";
   public boolean japaneseSpaces = false;
   public boolean readings = true;
   public int teacherTalk = 0;
   public boolean paused = false;
   public boolean wearCrown = true;
   public int quiz = 0;
   public boolean teacher = true;
   public boolean quizMouse = false;
   public String hudPosition = "top_left";
   public float hudX = 0.0F;
   public float hudY = 0.0F;
   public boolean teacherFree = false;
   public float teacherX = 0.0F;
   public float teacherY = 0.0F;
   public boolean highlight = true;
   public String ttsEngine = "system";
   public boolean piperConsent = false;
   public boolean modelConsent = true;
   public boolean talkWeather = true;
   public boolean talkItems = true;
   public boolean talkMoves = true;
   public boolean talkRides = true;
   public boolean talkFood = true;
   public boolean updateNotice = false;
   public String voiceType = "woman";
   public String elevenKey = "";
   public String elevenVoice = "";
   public boolean immersion = false;
   public Map<String, String> dialects = new HashMap<>();
   public boolean randomLanguage = true;
   public boolean customDefaults = false;
   public int customVersion = 0;
   public Map<String, String> voices = new HashMap<>();
   public String microphone = "";
   public String groqKey = "";
   public String groqModel = "whisper-large-v3-turbo";
   public String voskModelBase = "https://alphacephei.com/vosk/models/";
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static Config instance;

   public String preset() {
      for (Config.Preset p : PRESETS) {
         if (p.matches(this)) {
            return p.name();
         }
      }

      return "custom";
   }

   public static synchronized Config get() {
      if (instance == null) {
         instance = load();
      }

      return instance;
   }

   public String effectiveGroqKey() {
      if (this.groqKey != null && !this.groqKey.isBlank()) {
         return this.groqKey.trim();
      } else {
         String env = System.getenv("GROQ_API_KEY");
         return env == null ? "" : env.trim();
      }
   }

   private static Path file() {
      return Platform.I.configDir().resolve("speakit.json");
   }

   private static Config load() {
      Path f = file();
      Config c = null;
      if (Files.exists(f)) {
         try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
            c = (Config)GSON.fromJson(r, Config.class);
         } catch (RuntimeException | IOException var7) {
            Speakit.LOGGER.warn("Could not read {}, using defaults: {}", f, var7.getMessage());
         }
      }

      if (c == null) {
         c = new Config();
      }

      c.clamp();
      save(c);
      return c;
   }

   private void clamp() {
      if (!List.of(PENALTIES).contains(this.penalty)) {
         this.penalty = "delete";
      }

      if (!List.of(EXTRA_PENALTIES).contains(this.extraPenalty)) {
         this.extraPenalty = "none";
      }

      if (!List.of(UNLOCKS).contains(this.unlock)) {
         this.unlock = "permanent";
      }

      this.examMinutes = Math.max(0, Math.min(120, this.examMinutes));
      if (!List.of(REPEATS).contains(this.repeat)) {
         this.repeat = "normal";
      }

      this.lookChance = Math.max(0, Math.min(100, this.lookChance));
      if (this.voices == null) {
         this.voices = new HashMap<>();
      }

      if (this.dialects == null) {
         this.dialects = new HashMap<>();
      }

      if (!List.of(TTS_ENGINES).contains(this.ttsEngine)) {
         this.ttsEngine = "system";
      }

      if (!List.of(VOICE_TYPES).contains(this.voiceType)) {
         this.voiceType = "woman";
      }

      if (this.elevenKey == null) {
         this.elevenKey = "";
      }

      if (this.elevenVoice == null) {
         this.elevenVoice = "";
      }

      if (!List.of(ENGINES).contains(this.engine)) {
         this.engine = "vosk";
      }

      if (!List.of(MODES).contains(this.mode)) {
         this.mode = "read";
      }

      if (!List.of(JAPANESE_READINGS).contains(this.japaneseReading)) {
         this.japaneseReading = "both";
      }

      if (!List.of(HUD_POSITIONS).contains(this.hudPosition) && !"custom".equals(this.hudPosition)) {
         this.hudPosition = "top_left";
      }

      this.hudX = Math.max(0.0F, Math.min(1.0F, this.hudX));
      this.hudY = Math.max(0.0F, Math.min(1.0F, this.hudY));
      this.teacherX = Math.max(0.0F, Math.min(1.0F, this.teacherX));
      this.teacherY = Math.max(0.0F, Math.min(1.0F, this.teacherY));
      this.wordSeconds = this.wordSeconds == 0 ? 0 : Math.max(4, Math.min(60, this.wordSeconds));
      this.sentenceSeconds = this.wordSeconds == 0 ? 0 : Math.max(5, Math.min(90, this.sentenceSeconds));
      this.passScore = Math.max(30, Math.min(100, this.passScore));
      this.sentenceCooldown = Math.max(15, this.sentenceCooldown);
      this.reviewCooldown = Math.max(30, this.reviewCooldown);
      this.strikes = Math.max(0, Math.min(10, this.strikes));
      this.quiz = Math.max(0, Math.min(100, this.quiz));
      if (this.exempt == null) {
         this.exempt = new ArrayList<>();
      }

      if (this.microphone == null) {
         this.microphone = "";
      }

      if (this.groqKey == null) {
         this.groqKey = "";
      }

      if (!this.customDefaults || this.customVersion < 4) {
         this.randomLanguage = true;
         this.chineseReading = "pinyin";
         this.guideSeen = true;
         this.micAsked = true;
         this.modelConsent = true;
         this.updateNotice = false;
         this.joinTips = false;
         this.examMinutes = 0;
         this.quiz = 0;
         this.biomes = false;
         this.sentences = false;
         this.actions = false;
         this.reviews = false;
         this.trades = false;
         this.numbers = false;
         this.colors = false;
         this.creatures = false;
         this.lookChance = 0;
         this.teacherTalk = 0;
         this.giveDictionary = false;
         this.dictionaryOnRespawn = false;
         this.paused = false;
         this.customDefaults = true;
         this.customVersion = 4;
      }
      this.paused = false;
      this.randomLanguage = true;
   }

   public static synchronized void save(Config c) {
      instance = c;
      Path f = file();

      try {
         Files.createDirectories(f.getParent());

         try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
            GSON.toJson(c, w);
         }
      } catch (IOException var7) {
         Speakit.LOGGER.warn("Could not write {}: {}", f, var7.getMessage());
      }
   }

   public static record Preset(String name, String penalty, String extraPenalty, int strikes, int seconds, int passScore) {
      public boolean matches(Config c) {
         return c.penalty.equals(this.penalty)
            && c.extraPenalty.equals(this.extraPenalty)
            && c.strikes == this.strikes
            && c.wordSeconds == this.seconds
            && c.passScore == this.passScore;
      }

      public void apply(Config c) {
         c.penalty = this.penalty;
         c.extraPenalty = this.extraPenalty;
         c.strikes = this.strikes;
         c.wordSeconds = this.seconds;
         c.sentenceSeconds = Math.max(5, Math.min(90, Math.round((float)(this.seconds * 4) / 3.0F)));
         c.passScore = this.passScore;
      }
   }
}
