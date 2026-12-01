package com.speakit.client;

import com.speakit.Config;
import com.speakit.Languages;
import com.speakit.Packets;
import com.speakit.Scorer;
import com.speakit.platform.ClientPlatform;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

public final class ChallengeSession {
   public static Packets.Challenge current;
   public static Words.Prompt prompt;
   public static long startedAt;
   private static long pausedAt;
   public static volatile int best;
   public static volatile String heard = "";
   public static volatile String bestHeard = "";
   public static volatile boolean micOk;
   public static volatile boolean micTried;
   private static boolean micRequested;
   private static volatile int generation;
   private static final ExecutorService AUDIO = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "speakit-audio");
      t.setDaemon(true);
      return t;
   });
   private static SpeechEngine engine;
   private static volatile boolean passed;
   public static ChallengeSession.Banner banner;
   public static String language = "en";
   private static String home;
   private static List<String> pool;
   private static long poolAt;
   private static String poolEngine = "";
   private static final long MAX_FROZEN_MS = 15000L;
   private static long frozenMs;
   private static long speakerFrozenMs;
   private static long lastTickMs;
   public static boolean askLanguage;
   public static boolean synced;
   private static List<String> alternatives = List.of();
   public static List<String> words = new ArrayList<>();
   public static List<Integer> scores = new ArrayList<>();
   public static List<Long> due = new ArrayList<>();
   public static List<String> mobs = new ArrayList<>();
   public static List<Integer> goals = List.of(-1, -1, -1);
   public static List<Integer> steps = new ArrayList<>();
   public static int streak;
   public static int level = 2;
   public static String lastTarget = "";
   public static int sentences;
   public static int lost;
   public static List<String> quiz;
   public static boolean quizShown;
   private static volatile boolean answered;
   private static final Set<String> misses = ConcurrentHashMap.newKeySet();
   private static volatile boolean helped;
   private static volatile long helpedAt;
   private static final long SLOW_MS = 8000L;
   private static final Random RANDOM = new Random();
   private static boolean typing;
   private static volatile boolean bestSpoken;
   private static long nextQuiz;
   private static boolean retried;
   private static long nextExam;
   public static boolean server132;

   private ChallengeSession() {
   }

   public static boolean randomizing() {
      return home != null;
   }

   public static int mastery(String itemId) {
      int i = words.indexOf(itemId);
      if (i < 0) {
         return -1;
      } else if (i < due.size() && due.get(i) < 0L) {
         return 3;
      } else {
         int step = i < steps.size() ? steps.get(i) : 0;
         return step <= 0 ? 0 : (step == 1 ? 1 : 2);
      }
   }

   public static void start(Packets.Challenge c) {
      stop();
      if (Config.get().randomLanguage && !c.kind().equals("quiz")) {
         String pick = randomLanguage(c.kind(), c.subject(), c.arg());
         if (pick != null && !pick.equals(language)) {
            home = language;
            language = pick;
            if ((Words.itemKind(c.kind()) && Words.untranslated(c.subject()))
               || (c.kind().equals("mob") && Words.untranslatedKey(c.subject()))
               || (c.kind().equals("sentence") && !Words.hasSentence(c.subject(), c.arg()))) {
               goHome();
            }
         }
      }

      if ((!Words.itemKind(c.kind()) || !Words.untranslated(c.subject())) && (!c.kind().equals("mob") || !Words.untranslatedKey(c.subject()))) {
         if (c.kind().equals("sentence") && !Words.hasSentence(c.subject(), c.arg())) {
            ClientPlatform.I.sendToServer(new Packets.Result(c.id(), -1, ""));
         } else {
            Echo.reset();
            current = c;
            prompt = Words.prompt(c);
            startedAt = System.currentTimeMillis();
            pausedAt = 0L;
            frozenMs = 0L;
            speakerFrozenMs = 0L;
            lastTickMs = 0L;
            best = 0;
            bestSpoken = false;
            heard = "";
            bestHeard = "";
            passed = false;
            misses.clear();
            helped = false;
            retried = false;
            helpedAt = 0L;
            banner = null;
            engine = SpeechEngine.forConfig(Config.get().engine, language);
            engine.prepare(language);
            alternatives = Words.alternatives(c, prompt.target());
            micOk = false;
            micTried = false;
            micRequested = false;
            answered = false;
            quizShown = false;
            quiz = Words.quizKind(c.kind()) ? Words.quizOptions(c, prompt) : null;
            if (quiz == null && prompt != null && !prompt.target().isEmpty()) {
               Speaker.sayQuiet(prompt.target(), language);
            }

            tryListen();
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
               mc.player.playSound((SoundEvent)SoundEvents.NOTE_BLOCK_PLING.value(), 0.4F, 1.4F);
            }
         }
      } else {
         goHome();
         ClientPlatform.I.sendToServer(new Packets.Result(c.id(), 100, ""));
      }
   }

   private static void tryListen() {
      if (!micRequested && current != null && quiz == null && engine.ready()) {
         micRequested = true;
         String target = prompt.target();
         SpeechEngine e = engine;
         int gen = generation;
         SpeechEngine.Request request = new SpeechEngine.Request(language, target, alternatives, guess -> {
            if (gen == generation) {
               offer(guess, target);
            }
         });
         AUDIO.execute(() -> {
            if (gen == generation) {
               e.begin(request);
               boolean ok = Microphone.start(e::feed);
               if (!ok) {
                  e.end();
               }

               if (gen != generation) {
                  Microphone.stop();
                  e.end();
               } else {
                  micOk = ok;
                  micTried = true;
               }
            }
         });
      }
   }

   private static void release() {
      generation++;
      micOk = false;
      SpeechEngine e = engine;
      AUDIO.execute(() -> {
         Microphone.stop();
         if (e != null) {
            e.end();
         }
      });
   }

   private static boolean outOfVocabulary(String picked, String target) {
      List<String> p = Scorer.words(picked);
      List<String> t = Scorer.words(target);
      if (!p.isEmpty() && p.size() < t.size() && t.containsAll(p)) {
         for (String alt : alternatives) {
            if (Scorer.words(alt).equals(p)) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   public static void offer(String text, String target) {
      String reading = Romanizer.plain(target, language);
      if (reading != null && Scorer.score(text, reading, false) > Scorer.score(text, target, false)) {
         target = reading;
      }

      typing = true;

      try {
         offer(new SpeechEngine.Guess(text, -1.0), target);
      } finally {
         typing = false;
      }
   }

   public static void offer(SpeechEngine.Guess guess, String target) {
      if (!Speaker.busy()) {
         String text = guess.text();
         boolean eng = Words.learning().english() || target.chars().allMatch(ch -> ch < 592);
         int s = Scorer.score(text, target, eng);
         if ("ja".equals(language)) {
            s = Math.max(s, Scorer.score(Japanese.katakana(text), Japanese.katakana(target), false));
         } else if (Languages.chinese(language)) {
            int toneScore = Scorer.score(Romanizer.tones(text), Romanizer.tones(target), false);
            String pText = Romanizer.plain(text, language);
            String pTarget = Romanizer.plain(target, language);
            int plainScore = pText != null && pTarget != null ? (int)Math.round((double)Scorer.score(pText, pTarget, false) * 0.92) : 0;
            s = Math.max(s, Math.max(toneScore, plainScore));
         }

         if (guess.confidence() >= 0.0) {
            if (s < 95 && !outOfVocabulary(text, target)) {
               return;
            }

            s = (int)Math.round(Math.min(1.0, guess.confidence()) * 100.0);
         }

         heard = text;
         if (s >= best) {
            best = s;
            bestHeard = text;
            bestSpoken = !typing;
         }

         if (current != null && s >= current.passScore()) {
            passed = true;
         } else if (current != null
            && quiz == null
            && s < 60
            && guess.confidence() == -1.0
            && text.trim().length() > 1
            && misses.add(text.trim().toLowerCase(Locale.ROOT))
            && !helped
            && misses.size() >= (triesMode() ? 2 : 3)
            && Config.get().teacher) {
            helped = true;
            helpedAt = System.currentTimeMillis();
            Minecraft.getInstance().execute(() -> {
               Teacher.talk();
               Speaker.say(Syllables.split(target, language), language, true);
            });
         }
      }
   }

   public static void planQuiz(boolean screenOpen) {
      nextQuiz = 0L;
   }

   public static void answer(int index) {
      if (current != null && quiz != null && index >= 0 && index < quiz.size() && !answered) {
         String pick = quiz.get(index);
         boolean right = pick.equals(prompt.target());
         best = right ? 100 : 0;
         bestHeard = pick;
         heard = pick;
         answered = true;
      }
   }

   public static int secondsTotal() {
      return current == null ? 0 : (triesMode() ? 120 : current.seconds());
   }

   public static boolean triesMode() {
      return current != null && current.seconds() == 0;
   }

   public static int triesLeft() {
      return Math.max(0, 3 - misses.size());
   }

   public static float remaining() {
      if (current == null) {
         return 0.0F;
      } else {
         long now = pausedAt != 0L ? pausedAt : System.currentTimeMillis();
         long elapsed = now - startedAt;
         if (helpedAt > 0L) {
            elapsed -= Math.max(0L, Math.min(8000L, now - helpedAt)) / 2L;
         }

         if (triesMode()) {
            return triesLeft() == 0 ? 0.0F : Math.max(0.0F, 120.0F - (float)elapsed / 1000.0F);
         } else {
            return Math.max(0.0F, (float)current.seconds() - (float)elapsed / 1000.0F);
         }
      }
   }

   public static void pause(boolean paused) {
      if (current != null) {
         if (paused && pausedAt == 0L) {
            pausedAt = System.currentTimeMillis();
         } else if (!paused && pausedAt != 0L) {
            startedAt = startedAt + (System.currentTimeMillis() - pausedAt);
            if (helpedAt > 0L) {
               helpedAt = helpedAt + (System.currentTimeMillis() - pausedAt);
            }

            pausedAt = 0L;
         }
      }
   }

   public static void tick() {
      if (current != null) {
         engine.prepare(language);
         long nowMs = System.currentTimeMillis();
         if (lastTickMs != 0L && quiz == null && pausedAt == 0L) {
            long dt = Math.max(0L, nowMs - lastTickMs);
            String status = engine.statusKey();
            if (!engine.ready()) {
               if ("speakit.hud.downloading".equals(status)) {
                  startedAt += dt;
               } else if ("speakit.hud.loading_model".equals(status) && frozenMs < 15000L) {
                  long d = Math.min(dt, 15000L - frozenMs);
                  startedAt += d;
                  frozenMs += d;
               }
            } else if (Speaker.busy() && speakerFrozenMs < 5000L) {
               long d = Math.min(dt, 5000L - speakerFrozenMs);
               startedAt += d;
               speakerFrozenMs += d;
            }
         }

         lastTickMs = nowMs;
         tryListen();
         long spare = 15000L - frozenMs - (helpedAt > 0L ? 4000L : 0L);
         if (!passed
            && !answered
            && remaining() <= 0.0F
            && !retried
            && quiz == null
            && !triesMode()
            && micOk
            && heard.isEmpty()
            && bestHeard.isEmpty()
            && spare >= 4000L) {
            retried = true;
            startedAt = nowMs - Math.max(0L, (long)current.seconds() * 1000L - spare);
            helpedAt = 0L;
            SpeakitClient.message(Component.translatable("speakit.hud.retry"), true);
         } else {
            if (passed || answered || remaining() <= 0.0F) {
               finish();
            }
         }
      }
   }

   public static void planExam(boolean screenOpen) {
      nextExam = 0L;
   }

   private static void finish() {
      Packets.Challenge c = current;
      release();
      boolean ok = best >= c.passScore();
      if (!bestHeard.isEmpty() && quiz == null) {
         Echo.keep(prompt.target(), language);
      }

      ClientPlatform.I.sendToServer(new Packets.Result(c.id(), best, bestHeard.length() > 200 ? bestHeard.substring(0, 200) : bestHeard));
      banner = new ChallengeSession.Banner(prompt.target(), best, ok, c.kind(), System.currentTimeMillis(), bestSpoken && quiz == null);
      lastTarget = prompt.target();
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         if (Config.get().teacher) {
            mc.player.playSound(ok ? SoundEvents.VILLAGER_YES : SoundEvents.VILLAGER_NO, 0.9F, 1.0F);
         } else {
            mc.player.playSound((SoundEvent)(ok ? SoundEvents.NOTE_BLOCK_CHIME : SoundEvents.NOTE_BLOCK_BASS).value(), 0.8F, ok ? 1.2F : 0.6F);
         }
      }

      Teacher.react(ok);
      if (quiz == null || answered) {
         Mistakes.record(language, c.kind(), c.subject(), ok);
      }

      current = null;
      prompt = null;
      quiz = null;
      goHome();
      if (ClientCompat.currentScreen(mc) instanceof QuizScreen) {
         ClientCompat.openScreen(mc, null);
      }
   }

   public static void cancel(Packets.Cancel c) {
      if (c.id() == -2030) {
         server132 = true;
      } else {
         if (current != null && current.id() == c.id()) {
            lastTarget = prompt.target();
            stop();
         }
      }
   }

   public static void stop() {
      release();
      current = null;
      prompt = null;
      quiz = null;
      goHome();
   }

   private static void goHome() {
      if (home != null) {
         language = home;
         home = null;
      }
   }

   private static String randomLanguage(String kind, String subject, String arg) {
      List<String> candidates = new ArrayList<>();
      boolean isSentence = "sentence".equals(kind);

      for (Languages.Lang l : Languages.ALL) {
         String code = l.code();
         if (!"eo".equals(code) && !"kk".equals(code) && !"uz".equals(code)) {
            if (!isSentence || !Set.of("cs", "vi", "ca", "hi", "et").contains(code)) {
               candidates.add(code);
            }
         }
      }

      if (candidates.size() > 1) {
         candidates.remove(language);
      }

      return candidates.isEmpty() ? null : candidates.get(RANDOM.nextInt(candidates.size()));
   }

   public static void sync(Packets.Sync s) {
      if (!s.language().isEmpty()) {
         if (home != null) {
            home = s.language();
         } else {
            language = s.language();
         }
      }

      synced = true;
      words = new ArrayList<>(s.words());
      scores = new ArrayList<>(s.scores());
      due = new ArrayList<>(s.due());
      steps = new ArrayList<>(s.steps());
      mobs = new ArrayList<>(s.mobs());
      goals = s.goals();
      streak = s.streak();
      level = s.level();
      sentences = s.sentences();
      lost = s.lost();
   }

   public static record Banner(String text, int score, boolean success, String kind, long shownAt, boolean spoken) {
   }
}
