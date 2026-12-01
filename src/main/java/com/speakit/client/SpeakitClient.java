package com.speakit.client;

import com.speakit.ChallengeManager;
import com.speakit.Config;
import com.speakit.DictionaryItem;
import com.speakit.Languages;
import com.speakit.Packets;
import com.speakit.Speakit;
import com.speakit.platform.ClientPlatform;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;

public final class SpeakitClient {
   private static KeyMapping settingsKey;
   private static KeyMapping listenKey;
   private static KeyMapping slowKey;
   private static final KeyMapping[] answerKeys = new KeyMapping[4];
   private static KeyMapping dictionaryKey;
   private static KeyMapping lookKey;
   private static KeyMapping compareKey;
   static KeyMapping peekKey;
   private static String prepared = "";
   private static boolean macHelpShown;

   private SpeakitClient() {
   }

   public static void init() {
      ClientPlatform c = ClientPlatform.I;
      settingsKey = ClientCompat.key("key.speakit.settings", 85);
      c.registerKey(settingsKey);
      listenKey = ClientCompat.key("key.speakit.listen", 73);
      c.registerKey(listenKey);
      slowKey = ClientCompat.key("key.speakit.listen_slow", 75);
      c.registerKey(slowKey);

      for (int i = 0; i < 4; i++) {
         answerKeys[i] = ClientCompat.key("key.speakit.answer" + (i + 1), 321 + i);
         c.registerKey(answerKeys[i]);
      }

      dictionaryKey = ClientCompat.key("key.speakit.dictionary", 79);
      c.registerKey(dictionaryKey);
      lookKey = ClientCompat.key("key.speakit.look", 78);
      c.registerKey(lookKey);
      compareKey = ClientCompat.key("key.speakit.compare", 72);
      c.registerKey(compareKey);
      peekKey = ClientCompat.key("key.speakit.peek", 344);
      c.registerKey(peekKey);
      c.playerLayer(renderer -> new CrownLayer(renderer));
      c.hudLayer(Speakit.id("challenge"), ChallengeHud::render);
      c.onScreenDrawn(ChallengeHud::overScreen);
      c.settingsScreen(SettingsScreen::new);
      c.receivePacket(Packets.Challenge.TYPE, ChallengeSession::start);
      c.receivePacket(Packets.Sync.TYPE, s -> {
         boolean first = !ChallengeSession.synced;
         ChallengeSession.sync(s);
         if (first) {
            Japanese.prepare();
            sendCrownChoice();
            if (ClientPlatform.I.serverHasChannel(Packets.Result.TYPE)) {
               ClientPlatform.I.sendToServer(new Packets.Result(-2027, Config.get().passScore, "pass"));
            }
         }
      });
      c.receivePacket(Packets.Crown.TYPE, p -> CrownLayer.wearer = p.player().isEmpty() ? null : UUID.fromString(p.player()));
      c.receivePacket(Packets.Cancel.TYPE, ChallengeSession::cancel);
      c.receivePacket(Packets.ProgressReply.TYPE, ProgressFiles::reply);
      c.receivePacket(Packets.AskLanguage.TYPE, p -> {
         String code = Languages.ALL.get(new Random().nextInt(Languages.ALL.size())).code();
         ChallengeSession.language = code;
         ChallengeSession.askLanguage = false;
         ClientPlatform.I.sendToServer(new Packets.ChooseLanguage(code));
      });
      c.onWorldLeave(() -> {
         ChallengeSession.stop();
         ChallengeSession.banner = null;
         Immersion.off();
         TeacherTalk.forget();
         Words.forget();
         prepared = "";
         ChallengeSession.server132 = false;
         ChallengeSession.synced = false;
         ChallengeSession.askLanguage = false;
         CrownLayer.wearer = null;
      });
      c.onClientTickEnd(SpeakitClient::tick);
      c.onItemTooltip(SpeakitClient::tooltip);
      DictionaryItem.openScreen = () -> Minecraft.getInstance().execute(() -> ClientCompat.openScreen(Minecraft.getInstance(), new DictionaryScreen()));
   }

   private static void tooltip(ItemStack stack, List<Component> lines) {
      if (!stack.isEmpty()
         && !lines.isEmpty()
         && ChallengeSession.synced
         && ChallengeSession.words.contains(ChallengeManager.itemId(stack.getItem()))
         && !Words.gameIsTarget()) {
         String name = Words.inTarget(stack.getItem());
         if (name != null) {
            String reading = Romanizer.of(name, Words.learning().code());
            String text;
            if (Immersion.base() != null) {
               String own = Words.local(stack.getHoverName());
               text = (reading != null && !reading.isEmpty() ? reading + " · " : "") + own;
            } else {
               text = reading != null && !reading.isEmpty() ? name + " · " + reading : name;
            }

            lines.add(1, Component.literal(text).withStyle(ChatFormatting.AQUA));
         }
      }
   }

   private static void tick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         if (Microphone.deadSilent && !macHelpShown && Microphone.silentKey().endsWith("_mac")) {
            macHelpShown = true;
            message(Component.translatable("speakit.mic.mac_terminal", new Object[]{"/Applications/Minecraft.app/Contents/MacOS/launcher"}), false);
         }

         if (ChallengeSession.synced && !prepared.equals(ChallengeSession.language) && !ChallengeSession.randomizing()) {
            prepared = ChallengeSession.language;
            Words.preload();
         }

         DownloadAsk.tick(mc);
         if (ChallengeSession.synced) {
            UpdateNotice.check();
         }

         if (mc.level != null && mc.level.getGameTime() % 20L == 0L) {
            Immersion.update();
         }

         if (ChallengeSession.synced && !ChallengeSession.askLanguage && (!Config.get().randomLanguage || ChallengeSession.current != null)) {
            SpeechEngine.forConfig(Config.get().engine, ChallengeSession.language).prepare(ChallengeSession.language);
         }

         for (int i = 0; i < 4; i++) {
            while (answerKeys[i].consumeClick()) {
               if (ChallengeSession.quiz != null) {
                  ChallengeSession.answer(i);
               }
            }
         }

         while (lookKey.consumeClick()) {
            if (ChallengeSession.synced) {
               lookName(mc);
            }
         }

         while (dictionaryKey.consumeClick()) {
            if (ChallengeSession.synced && ClientCompat.currentScreen(mc) == null) {
               ClientCompat.openScreen(mc, new DictionaryScreen());
            }
         }

         if (Config.get().quizMouse && ChallengeSession.quiz != null && !ChallengeSession.quizShown && ClientCompat.currentScreen(mc) == null) {
            ChallengeSession.quizShown = true;
            ClientCompat.openScreen(mc, new QuizScreen());
         }

         CrownLayer.tick(mc);

         while (listenKey.consumeClick()) {
            listen(false);
         }

         while (compareKey.consumeClick()) {
            Echo.play();
         }

         while (slowKey.consumeClick()) {
            listen(true);
         }

         while (settingsKey.consumeClick()) {
            if (ClientCompat.currentScreen(mc) == null) {
               ClientCompat.openScreen(mc, new SettingsScreen(null));
            }
         }

         ChallengeSession.tick();
      }
   }

   public static void listen(boolean slow) {
      String text = ChallengeSession.lastTarget;
      if (ChallengeSession.current != null && ChallengeSession.prompt != null) {
         boolean recall = Config.get().mode.equals("recall") && !Words.gameIsTarget();
         if (recall && ChallengeSession.remaining() / (float)Math.max(1, ChallengeSession.secondsTotal()) >= 0.5F) {
            message(Component.translatable("speakit.tts.after_hint"), true);
            return;
         }

         text = ChallengeSession.prompt.target();
      }

      Speaker.say(text, ChallengeSession.language, slow);
   }

   public static void message(Component text, boolean overHotbar) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         mc.player.displayClientMessage(text, overHotbar);
      }
   }

   public static void sendCrownChoice() {
      if (ClientPlatform.I.serverHasChannel(Packets.SetCrown.TYPE)) {
         ClientPlatform.I.sendToServer(new Packets.SetCrown(Config.get().wearCrown, -1));
      }

      sendFeatures();
      sendPause();
   }

   public static void sendFeatures() {
      if (ClientPlatform.I.serverHasChannel(Packets.Result.TYPE)) {
         ClientPlatform.I.sendToServer(new Packets.Result(-2026, 1 | (Config.get().actions ? 2 : 0), "features"));
      }
   }

   public static void setPaused(boolean paused) {
      Config c = Config.get();
      c.paused = paused;
      Config.save(c);
      sendPause();
      if (paused) {
         ChallengeSession.stop();
      }

      message(Component.translatable(paused ? "speakit.chat.paused" : "speakit.chat.resumed", new Object[]{"B"}), true);
   }

   private static void sendPause() {
      if (Minecraft.getInstance().getConnection() != null && ClientPlatform.I.serverHasChannel(Packets.SetPause.TYPE)) {
         ClientPlatform.I.sendToServer(new Packets.SetPause(Config.get().paused));
      }
   }

   public static String listenKeyName() {
      return listenKey == null ? "I" : listenKey.getTranslatedKeyMessage().getString();
   }

   private static void lookName(Minecraft mc) {
      Component name;
      HitResult hit;
      label61: {
         name = null;
         hit = mc.hitResult;
         if (hit instanceof BlockHitResult b && hit.getType() == Type.BLOCK && mc.level != null) {
            name = mc.level.getBlockState(b.getBlockPos()).getBlock().getName();
            break label61;
         }

         if (hit instanceof EntityHitResult e) {
            name = e.getEntity().getType().getDescription();
         }
      }

      if (name == null) {
         message(Component.translatable("speakit.look.nothing"), true);
      } else {
         String target = Words.inTarget(name);
         if (target != null && !target.isEmpty()) {
            boolean far = mc.player != null && hit.getLocation().distanceTo(mc.player.getEyePosition()) > 5.0;
            String template = Words.ownText(far ? "speakit.look.that" : "speakit.look.this");
            if (template != null && template.contains("%s")) {
               String filled = String.format(Locale.ROOT, template, Words.learning().english() ? Words.withArticle(target) : target);
               target = KoreanParticles.resolve(filled);
            }

            String reading = Words.reading(target);
            String own = Words.local(name);
            StringBuilder line = new StringBuilder(target);
            if (!reading.isEmpty()) {
               line.append(" · ").append(reading);
            }

            if (!Words.gameIsTarget() && !own.equals(target)) {
               line.append("  (").append(own).append(")");
            }

            message(Component.literal(line.toString()).withStyle(ChatFormatting.GOLD), true);
            Speaker.say(target, ChallengeSession.language);
         }
      }
   }

   private static String keyName(String shown, int number) {
      Matcher m = Pattern.compile("key\\.keyboard\\.(\\d+)").matcher(shown);
      if (!m.matches()) {
         return shown.startsWith("key.") ? String.valueOf(number) : shown;
      } else {
         int code = Integer.parseInt(m.group(1));
         return code >= 320 && code <= 329 ? "Num " + (code - 320) : String.valueOf(number);
      }
   }

   public static String answerKeysName() {
      String[] n = new String[4];

      for (int i = 0; i < 4; i++) {
         n[i] = answerKeys[i] == null ? String.valueOf(i + 1) : keyName(answerKeys[i].getTranslatedKeyMessage().getString(), i + 1);
      }

      String prefix = n[0].isEmpty() ? "" : n[0].substring(0, n[0].length() - 1);
      boolean same = true;

      for (int i = 0; i < 4; i++) {
         same &= n[i].equals(prefix + (i + 1));
      }

      return same ? prefix + "1-4" : String.join(" / ", n);
   }

   public static String settingsKeyName() {
      return settingsKey == null ? "U" : settingsKey.getTranslatedKeyMessage().getString();
   }
}
