package com.speakit;

import java.util.Random;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.level.block.Block;

public final class Compat {
   private Compat() {
   }

   public static AbstractVillager tradingWith(ServerPlayer player) {
      for (AbstractVillager v : player.level().getEntitiesOfClass(AbstractVillager.class, player.getBoundingBox().inflate(10.0))) {
         if (v.getTradingPlayer() == player) {
            return v;
         }
      }

      return null;
   }

   public static int traderLevel(AbstractVillager v) {
      return v instanceof Villager villager ? villager.getVillagerData().getLevel() : 0;
   }

   public static boolean edible(Item item) {
      return new ItemStack(item).has(DataComponents.FOOD);
   }

   public static ResourceLocation mc(String path) {
      return ResourceLocation.withDefaultNamespace(path);
   }

   public static Properties itemProperties(ResourceKey<Item> key) {
      return new Properties();
   }

   public static Properties blockItemProperties(ResourceKey<Item> key) {
      return itemProperties(key);
   }

   public static net.minecraft.world.level.block.state.BlockBehaviour.Properties blockProperties(ResourceKey<Block> key) {
      return net.minecraft.world.level.block.state.BlockBehaviour.Properties.of();
   }

   public static void randomEffect(ServerPlayer player, boolean good, Random random) {
      int pick = random.nextInt(good ? 5 : 6);
      int seconds = good ? 20 + random.nextInt(21) : 12 + random.nextInt(9);

      MobEffectInstance e = switch (good ? pick : pick + 5) {
         case 0 -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, seconds * 20, 1);
         case 1 -> new MobEffectInstance(MobEffects.JUMP, seconds * 20, 1);
         case 2 -> new MobEffectInstance(MobEffects.DIG_SPEED, seconds * 20, 1);
         case 3 -> new MobEffectInstance(MobEffects.LUCK, seconds * 20, 0);
         case 4 -> new MobEffectInstance(MobEffects.REGENERATION, 160, 0);
         case 5 -> new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, seconds * 20, 1);
         case 6 -> new MobEffectInstance(MobEffects.DIG_SLOWDOWN, seconds * 20, 1);
         case 7 -> new MobEffectInstance(MobEffects.WEAKNESS, seconds * 20, 0);
         case 8 -> new MobEffectInstance(MobEffects.HUNGER, seconds * 20, 1);
         case 9 -> new MobEffectInstance(MobEffects.BLINDNESS, 80, 0);
         default -> new MobEffectInstance(MobEffects.GLOWING, seconds * 20, 0);
      };
      player.addEffect(e);
   }

   public static boolean spawn(ServerPlayer player, String id, double x, double y, double z) {
      EntityType<?> type = (EntityType<?>)BuiltInRegistries.ENTITY_TYPE.get(mc(id));
      Entity e = type.create(player.level());
      if (e == null) {
         return false;
      } else {
         e.setPos(x, y, z);
         if ((id.equals("skeleton") || id.equals("stray")) && e instanceof Mob m) {
            m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
         }

         return player.level().addFreshEntity(e);
      }
   }

   public static void explode(ServerPlayer player) {
      ((ServerLevel)player.level()).explode(null, player.getX(), player.getY() + 0.5, player.getZ(), 1.6F, ExplosionInteraction.NONE);
   }

   public static void damage(ServerPlayer player, float amount) {
      player.hurt(player.damageSources().magic(), amount);
   }
}
