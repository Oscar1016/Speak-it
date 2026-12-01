package com.speakit;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;

public class DictionaryItem extends Item {
   public static Runnable openScreen = () -> {
   };

   public DictionaryItem(Properties properties) {
      super(properties);
   }

   public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
      if (level.isClientSide()) {
         openScreen.run();
      }

      return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
   }
}
