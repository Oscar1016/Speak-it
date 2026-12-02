package com.speakit.platform.neoforge;

import com.speakit.platform.ModPacket;
import com.speakit.platform.ModPacketType;
import com.speakit.platform.Platform;
import com.speakit.platform.Registrar;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.neoforged.neoforge.event.level.BlockEvent.BreakEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent.Post;
import net.neoforged.neoforge.event.tick.ServerTickEvent.Pre;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.RegisterEvent;

public final class NeoForgePlatform implements Platform {
   private static final String NETWORK_VERSION = "1";
   private static IEventBus modEventBus;
   static final List<ModPacketType<?>> CLIENT_PACKETS = new ArrayList<>();
   private static final List<NeoForgePlatform.ServerPacket<?>> SERVER_PACKETS = new ArrayList<>();
   static final Map<ResourceLocation, Consumer<ModPacket>> CLIENT_RECEIVERS = new ConcurrentHashMap<>();
   private static final List<Runnable> AFTER_BREAK = new ArrayList<>();
   private static boolean breakHooked;

   static void bootstrap(IEventBus modBus) {
      modEventBus = modBus;
      modBus.addListener(RegisterPayloadHandlersEvent.class, NeoForgePlatform::registerPackets);
   }

   private static IEventBus modEventBus() {
      if (modEventBus == null) {
         throw new IllegalStateException("NeoForgePlatform.bootstrap(modBus) was not called");
      } else {
         return modEventBus;
      }
   }

   @Override
   public <T> void register(ResourceKey<? extends Registry<T>> registryKey, Consumer<Registrar<T>> group) {
      modEventBus().addListener(RegisterEvent.class, event -> event.register(registryKey, helper -> group.accept(new Registrar<T>() {
               @Override
               public ResourceKey<? extends Registry<T>> registryKey() {
                  return registryKey;
               }

               @Override
               public <V extends T> V register(ResourceKey<T> key, V value) {
                  helper.register(key, value);
                  return value;
               }
            })));
   }

   @Override
   public void registerAttributes(Supplier<? extends EntityType<? extends LivingEntity>> type, Supplier<Builder> registerAttributes) {
      modEventBus().addListener(EntityAttributeCreationEvent.class, event -> event.put(type.get(), registerAttributes.get().build()));
   }

   @Override
   public void addToTab(ResourceKey<CreativeModeTab> tab, Supplier<List<ItemLike>> items) {
      modEventBus().addListener(BuildCreativeModeTabContentsEvent.class, event -> {
         if (event.getTabKey().equals(tab)) {
            for (ItemLike item : items.get()) {
               event.accept(item);
            }
         }
      });
   }

   @Override
   public void onServerTickEnd(Consumer<MinecraftServer> listener) {
      NeoForge.EVENT_BUS.addListener(Post.class, event -> listener.accept(event.getServer()));
   }

   @Override
   public void onLevelTickEnd(Consumer<ServerLevel> listener) {
      NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.LevelTickEvent.Post.class, event -> {
         if (event.getLevel() instanceof ServerLevel level) {
            listener.accept(level);
         }
      });
   }

   @Override
   public void onServerStopped(Consumer<MinecraftServer> listener) {
      NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, event -> listener.accept(event.getServer()));
   }

   @Override
   public void onBlockBroken(Platform.BlockBroken listener) {
      NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, BreakEvent.class, event -> {
         if (event.getLevel() instanceof ServerLevel level && event.getPlayer() instanceof ServerPlayer player) {
            BlockPos var8 = event.getPos().immutable();
            BlockState state = event.getState();
            BlockEntity blockEntity = level.getBlockEntity(var8);
            AFTER_BREAK.add(() -> {
               if (level.getBlockState(var8) != state) {
                  listener.onBroken(level, player, var8, state, blockEntity);
               }
            });
            return;
         }
      });
      if (!breakHooked) {
         breakHooked = true;
         NeoForge.EVENT_BUS.addListener(Pre.class, event -> {
            if (!AFTER_BREAK.isEmpty()) {
               List<Runnable> queue = new ArrayList<>(AFTER_BREAK);
               AFTER_BREAK.clear();
               queue.forEach(Runnable::run);
            }
         });
      }
   }

   @Override
   public void onBlockUse(Platform.BlockUse listener) {
      NeoForge.EVENT_BUS.addListener(RightClickBlock.class, event -> {
         InteractionResult result = listener.onUse(event.getEntity(), event.getLevel(), event.getHand(), event.getHitVec());
         if (result != InteractionResult.PASS) {
            event.setCanceled(true);
            event.setCancellationResult(result);
         }
      });
   }

   @Override
   public void onEntityAction(Platform.EntityAction listener) {
      NeoForge.EVENT_BUS.addListener(AttackEntityEvent.class, event -> {
         if (listener.blocked(event.getEntity(), event.getTarget(), true)) {
            event.setCanceled(true);
         }
      });
      NeoForge.EVENT_BUS.addListener(EntityInteract.class, event -> {
         if (listener.blocked(event.getEntity(), event.getTarget(), false)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
         }
      });
   }

   @Override
   public void onJoin(Consumer<ServerPlayer> listener) {
      NeoForge.EVENT_BUS.addListener(PlayerLoggedInEvent.class, event -> {
         if (event.getEntity() instanceof ServerPlayer player) {
            listener.accept(player);
         }
      });
   }

   @Override
   public void onLeave(Consumer<ServerPlayer> listener) {
      NeoForge.EVENT_BUS.addListener(PlayerLoggedOutEvent.class, event -> {
         if (event.getEntity() instanceof ServerPlayer player) {
            listener.accept(player);
         }
      });
   }

   @Override
   public void commands(Platform.CommandRegistration listener) {
      NeoForge.EVENT_BUS
         .addListener(RegisterCommandsEvent.class, event -> listener.register(event.getDispatcher(), event.getBuildContext(), event.getCommandSelection()));
   }

   @Override
   public void modifyBuiltinLoot(Platform.LootModifier listener) {
      NeoForge.EVENT_BUS.addListener(LootTableLoadEvent.class, event -> listener.modify(event.getName(), pool -> event.getTable().addPool(pool.build())));
   }

   @Override
   public <T extends ModPacket> void clientboundPacket(ModPacketType<T> type) {
      CLIENT_PACKETS.add(type);
   }

   @Override
   public <T extends ModPacket> void serverboundPacket(ModPacketType<T> type, BiConsumer<T, ServerPlayer> handler) {
      SERVER_PACKETS.add(new NeoForgePlatform.ServerPacket<>(type, handler));
   }

   private static void registerPackets(RegisterPayloadHandlersEvent event) {
      PayloadRegistrar registrar = event.registrar("1").optional();

      for (ModPacketType<?> type : CLIENT_PACKETS) {
         registerClientbound(registrar, type);
      }

      for (NeoForgePlatform.ServerPacket<?> packet : SERVER_PACKETS) {
         registerServerbound(registrar, packet);
      }
   }

   private static <T extends ModPacket> void registerClientbound(PayloadRegistrar registrar, ModPacketType<T> type) {
      registrar.playToClient(type.type(), type.codec(), (packet, context) -> dispatchOnClient(packet));
   }

   private static <T extends ModPacket> void registerServerbound(PayloadRegistrar registrar, NeoForgePlatform.ServerPacket<T> packet) {
      registrar.playToServer(packet.type().type(), packet.type().codec(), (incoming, context) -> {
         if (context.player() instanceof ServerPlayer player) {
            packet.handler().accept((T)incoming, player);
         }
      });
   }

   static void dispatchOnClient(ModPacket packet) {
      Consumer<ModPacket> receiver = CLIENT_RECEIVERS.get(packet.type().id());
      if (receiver != null) {
         receiver.accept(packet);
      }
   }

   @Override
   public void sendToPlayer(ServerPlayer player, ModPacket packet) {
      if (player.connection != null && player.connection.hasChannel(packet.type())) {
         PacketDistributor.sendToPlayer(player, packet, new CustomPacketPayload[0]);
      }
   }

   @Override
   public boolean canSendTo(ServerPlayer player, ModPacketType<?> type) {
      return player.connection != null && player.connection.hasChannel(type.type());
   }

   @Override
   public Path configDir() {
      return FMLPaths.CONFIGDIR.get();
   }

   @Override
   public boolean modLoaded(String modId) {
      return ModList.get().isLoaded(modId);
   }

   private static record ServerPacket<T extends ModPacket>(ModPacketType<T> type, BiConsumer<T, ServerPlayer> handler) {
   }
}
