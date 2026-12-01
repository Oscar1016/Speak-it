package com.speakit.client;

import com.speakit.ChallengeManager;
import com.speakit.Config;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class TeacherTalk {
   private static String lastHeld = "";
   private static long nextTalk;
   private static Boolean wasRaining;
   private static Boolean wasNight;
   private static Words.Prompt pending;
   private static String lastAction = "";
   private static final Map<String, Long> SAID = new HashMap<>();
   private static long pendingAt;
   private static String pendingKey;

   private TeacherTalk() {
   }

   static void tick(Minecraft mc) {
      Config c = Config.get();
      if (c.teacherTalk > 0
         && c.teacher
         && !c.paused
         && mc.player != null
         && mc.level != null
         && ChallengeSession.synced
         && !ChallengeSession.askLanguage
         && ChallengeSession.current == null
         && ClientCompat.currentScreen(mc) == null) {
         long now = System.currentTimeMillis();
         boolean raining = mc.level.isRaining();
         boolean night = mc.level.isNight();
         String stem = null;
         if (wasRaining != null && raining && !wasRaining) {
            stem = "rain";
         } else if (wasNight != null && night && !wasNight) {
            stem = "night";
         }

         wasRaining = raining;
         wasNight = night;
         if (stem != null && c.talkWeather && Words.hasSentence(stem, "")) {
            offer(Words.sentence(stem, ""));
         }

         ItemStack held = mc.player.getMainHandItem();
         String id = held.isEmpty() ? "" : ChallengeManager.itemId(held.getItem());
         if (!id.equals(lastHeld)) {
            lastHeld = id;
            if (c.talkItems && !id.isEmpty() && ChallengeSession.words.contains(id) && !Words.untranslated(id)) {
               offer(Words.word(id));
            }
         }

         String[] action = action(mc);
         String key = action == null ? "" : action[0] + action[1];
         if (!key.equals(lastAction)) {
            lastAction = key;
            if (action != null && now - SAID.getOrDefault(key, 0L) > 60000L) {
               String var12 = action[0];

               boolean on = switch (var12) {
                  case "swim", "sprint", "climb", "glide" -> c.talkMoves;
                  case "horse", "boat", "minecart" -> c.talkRides;
                  default -> c.talkFood;
               };
               if (on && Words.hasSentence(action[0], action[1])) {
                  offer(Words.sentence(action[0], action[1]));
                  pendingKey = key;
               }
            }
         }

         if (pending != null && now - pendingAt > 8000L) {
            pending = null;
         }

         if (pending != null && now >= nextTalk && !Speaker.busy()) {
            Words.Prompt p = pending;
            pending = null;
            if (pendingKey != null) {
               SAID.put(pendingKey, now);
            }

            talk(p, now, c);
         }
      } else {
         pending = null;
      }
   }

   private static void offer(Words.Prompt p) {
      if (p != null && !p.target().isEmpty() && !p.target().startsWith("speakit.")) {
         pending = p;
         pendingAt = System.currentTimeMillis();
         pendingKey = null;
      }
   }

   private static String[] action(Minecraft mc) {
      LocalPlayer player = mc.player;
      if (player.getVehicle() != null) {
         String type = BuiltInRegistries.ENTITY_TYPE.getKey(player.getVehicle().getType()).getPath();
         if (type.contains("horse") || type.contains("donkey") || type.contains("mule") || type.contains("camel")) {
            return new String[]{"horse", ""};
         } else if (type.contains("boat") || type.contains("raft")) {
            return new String[]{"boat", ""};
         } else {
            return type.contains("minecart") ? new String[]{"minecart", ""} : null;
         }
      } else {
         if (player.isUsingItem()) {
            String anim = player.getUseItem().getUseAnimation().name();
            String item = ChallengeManager.itemId(player.getUseItem().getItem());
            if (anim.equals("DRINK")) {
               return new String[]{"drink", "item:" + item};
            }

            if (anim.equals("EAT")) {
               return new String[]{"eat", "item:" + item};
            }
         }

         if (player.isFallFlying()) {
            return new String[]{"glide", ""};
         } else if (!player.isSwimming() && (!player.isInWater() || player.onGround())) {
            if (player.onClimbable() && !player.onGround()) {
               return new String[]{"climb", ""};
            } else {
               return player.isSprinting() ? new String[]{"sprint", ""} : null;
            }
         } else {
            return new String[]{"swim", ""};
         }
      }
   }

   private static void talk(Words.Prompt p, long now, Config c) {
      nextTalk = now + (long)(c.teacherTalk >= 2 ? 15000 : '꿈');
      Teacher.talk();
      Speaker.say(p.target(), ChallengeSession.language);
      String reading = Words.reading(p.target());
      StringBuilder line = new StringBuilder("\ud83d\udde3 ").append(p.target());
      if (!reading.isEmpty()) {
         line.append(" · ").append(reading);
      }

      if (!Words.gameIsTarget() && !p.nativeText().equals(p.target())) {
         line.append("  (").append(p.nativeText()).append(")");
      }

      SpeakitClient.message(Component.literal(line.toString()).withStyle(ChatFormatting.YELLOW), true);
   }

   static void forget() {
      lastHeld = "";
      wasRaining = null;
      wasNight = null;
   }
}
