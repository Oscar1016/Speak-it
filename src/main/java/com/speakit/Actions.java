package com.speakit;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;

final class Actions {
   static final String[] STEMS = new String[]{
      "swim", "sprint", "climb", "glide", "horse", "boat", "minecart", "eat", "drink", "cook", "chest", "wake", "place", "break", "meet", "give"
   };
   private static final Set<String> STEM_SET = Set.of(STEMS);
   static final int FEATURES_ID = -2026;
   static final int KNOWS = 1;
   static final int WANTS = 2;
   private static final long GAP = 1800L;
   private static final long SAME = 12000L;
   private static final long WINDOW = 18000L;
   private static final int PER_WINDOW = 5;
   private static final Set<String> HORSES = Set.of("horse", "donkey", "mule", "skeleton_horse", "zombie_horse", "camel");
   private static final Set<String> DRINKS = Set.of("minecraft:potion", "minecraft:milk_bucket", "minecraft:honey_bottle", "minecraft:ominous_bottle");

   private Actions() {
   }

   static boolean isAction(String stem) {
      return STEM_SET.contains(stem);
   }

   static boolean on(Actions.Watch w, String language) {
      return (w.features & 3) == 3 && (language == null || !language.equals(w.missingIn));
   }

   static boolean ready(Actions.Watch w, String stem, long now) {
      while (!w.recent.isEmpty() && now - w.recent.peekFirst() > 18000L) {
         w.recent.pollFirst();
      }

      Long at = w.stemAt.get(stem);
      return now - w.last > 1800L && (at == null || now - at > 12000L) && w.recent.size() < 5;
   }

   static void asked(Actions.Watch w, String stem, long now) {
      w.told.add(stem);
      w.last = now;
      w.stemAt.put(stem, now);
      w.recent.addLast(now);
   }

   private static boolean busy(ServerPlayer p) {
      return p.hurtTime > 0
         || p.getLastHurtByMob() != null
         || p.getHealth() <= 6.0F
         || p.fallDistance > 3.0F
         || p.getLastHurtMob() != null && p.tickCount - p.getLastHurtMobTimestamp() < 200;
   }

   static List<String[]> look(ServerPlayer p, Actions.Watch w, boolean active, Map<Item, Integer> used, Map<Item, Integer> dropped) {
      List<String[]> out = new ArrayList<>();
      Entity ride = p.getVehicle();
      Set<String> now = new HashSet<>();
      if (ride == null && p.isInWater() && (!p.onGround() || p.isSwimming() || p.isUnderWater())) {
         now.add("swim");
      }

      w.sprintLooks = p.isSprinting() ? w.sprintLooks + 1 : 0;
      if (w.sprintLooks >= 2) {
         now.add("sprint");
      }

      if (p.onClimbable() && !p.onGround()) {
         now.add("climb");
      }

      if (p.isFallFlying()) {
         now.add("glide");
      }

      if (ride != null) {
         String path = BuiltInRegistries.ENTITY_TYPE.getKey(ride.getType()).getPath();
         String vehicle = HORSES.contains(path)
            ? "horse"
            : (!path.endsWith("boat") && !path.endsWith("raft") ? (path.contains("minecart") ? "minecart" : "") : "boat");
         if (!vehicle.isEmpty()) {
            now.add(vehicle);
         }
      }

      w.told.retainAll(now);

      for (String stem : now) {
         if (!w.told.contains(stem)) {
            out.add(new String[]{stem, ""});
         }
      }

      boolean sleeping = p.isSleeping();
      if (w.sleeping && !sleeping) {
         out.add(new String[]{"wake", ""});
      }

      w.sleeping = sleeping;
      if (!w.chestSeen && p.containerMenu instanceof ChestMenu) {
         w.chestSeen = true;
         out.add(new String[]{"chest", ""});
      }

      for (ServerPlayer other : p.level().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(8.0))) {
         if (other != p && !other.isSpectator() && w.met.add(other.getUUID())) {
            out.add(new String[]{"meet", ""});
         }
      }

      int food = p.getFoodData().getFoodLevel();
      boolean fed = w.food >= 0 && food > w.food;
      w.food = food;
      List<Item> usedNow = new ArrayList<>();
      List<Item> droppedNow = new ArrayList<>();
      if (used != null && w.used != null) {
         used.forEach((item, u) -> {
            if (u > w.used.getOrDefault(item, 0)) {
               usedNow.add(item);
            }
         });
      }

      if (dropped != null && w.dropped != null) {
         dropped.forEach((item, d) -> {
            if (d > w.dropped.getOrDefault(item, 0)) {
               droppedNow.add(item);
            }
         });
      }

      w.used = used;
      w.dropped = dropped;

      for (Item item : usedNow) {
         String id = ChallengeManager.itemId(item);
         if (DRINKS.contains(id)) {
            out.add(new String[]{"drink", ""});
         } else if (fed) {
            out.add(new String[]{"eat", "item:" + id});
         } else if (item instanceof BlockItem) {
            out.add(new String[]{"place", "item:" + id});
         }
      }

      if (!droppedNow.isEmpty()) {
         for (ServerPlayer otherx : p.level().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(5.0))) {
            if (otherx != p && !otherx.isSpectator()) {
               out.add(new String[]{"give", "item:" + ChallengeManager.itemId(droppedNow.get(0))});
               break;
            }
         }
      }

      if (!active || busy(p)) {
         out.clear();
      }

      return out;
   }

   static boolean cooked(Item item) {
      String path = ChallengeManager.itemId(item);
      path = path.substring(path.indexOf(58) + 1);
      return path.startsWith("cooked_") || path.equals("baked_potato") || path.equals("dried_kelp");
   }

   static final class Watch {
      int features;
      String missingIn;
      boolean sleeping;
      boolean chestSeen;
      int sprintLooks;
      final Set<String> told = new HashSet<>();
      int food = -1;
      Map<Item, Integer> used;
      Map<Item, Integer> dropped;
      final Set<UUID> met = new HashSet<>();
      long last = -4611686018427387904L;
      final Map<String, Long> stemAt = new HashMap<>();
      final Deque<Long> recent = new ArrayDeque<>();
   }
}
