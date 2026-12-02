package com.speakit.platform;

import com.mojang.brigadier.CommandDispatcher;
import com.speakit.platform.neoforge.NeoForgePlatform;
import java.nio.file.Path;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands.CommandSelection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public interface Platform {
   Platform I = new NeoForgePlatform();

   <T> void register(ResourceKey<? extends Registry<T>> var1, Consumer<Registrar<T>> var2);

   void registerAttributes(Supplier<? extends EntityType<? extends LivingEntity>> var1, Supplier<Builder> var2);

   void addToTab(ResourceKey<CreativeModeTab> var1, Supplier<List<ItemLike>> var2);

   void onServerTickEnd(Consumer<MinecraftServer> var1);

   void onLevelTickEnd(Consumer<ServerLevel> var1);

   void onServerStopped(Consumer<MinecraftServer> var1);

   void onBlockBroken(Platform.BlockBroken var1);

   void onBlockUse(Platform.BlockUse var1);

   void onEntityAction(Platform.EntityAction var1);

   void onJoin(Consumer<ServerPlayer> var1);

   void onLeave(Consumer<ServerPlayer> var1);

   void commands(Platform.CommandRegistration var1);

   void modifyBuiltinLoot(Platform.LootModifier var1);

   <T extends ModPacket> void clientboundPacket(ModPacketType<T> var1);

   <T extends ModPacket> void serverboundPacket(ModPacketType<T> var1, BiConsumer<T, ServerPlayer> var2);

   void sendToPlayer(ServerPlayer var1, ModPacket var2);

   boolean canSendTo(ServerPlayer var1, ModPacketType<?> var2);

   Path configDir();

   boolean modLoaded(String var1);

   @FunctionalInterface
   public interface BlockBroken {
      void onBroken(Level var1, Player var2, BlockPos var3, BlockState var4, BlockEntity var5);
   }

   @FunctionalInterface
   public interface BlockUse {
      InteractionResult onUse(Player var1, Level var2, InteractionHand var3, BlockHitResult var4);
   }

   @FunctionalInterface
   public interface CommandRegistration {
      void register(CommandDispatcher<CommandSourceStack> var1, CommandBuildContext var2, CommandSelection var3);
   }

   @FunctionalInterface
   public interface EntityAction {
      boolean blocked(Player var1, Entity var2, boolean var3);
   }

   @FunctionalInterface
   public interface LootModifier {
      void modify(ResourceLocation var1, Consumer<net.minecraft.world.level.storage.loot.LootPool.Builder> var2);
   }
}
