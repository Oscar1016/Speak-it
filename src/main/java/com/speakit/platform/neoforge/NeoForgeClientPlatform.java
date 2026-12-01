package com.speakit.platform.neoforge;

import com.speakit.platform.ClientPlatform;
import com.speakit.platform.ModPacket;
import com.speakit.platform.ModPacketType;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.PlayerSkin.Model;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.EntityRenderersEvent.AddLayers;
import net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class NeoForgeClientPlatform implements ClientPlatform {
   private static ModContainer container;
   private static final List<NeoForgeClientPlatform.RendererEntry<?>> RENDERERS = new ArrayList<>();
   private static final List<NeoForgeClientPlatform.HudLayer> LAYERS = new ArrayList<>();
   private static final List<KeyMapping> KEY_MAPPINGS = new ArrayList<>();
   private static final List<Function<LivingEntityRenderer, RenderLayer>> PLAYER_LAYERS = new ArrayList<>();

   static void bootstrap(IEventBus modBus, ModContainer modContainer) {
      container = modContainer;
      modBus.addListener(RegisterRenderers.class, event -> RENDERERS.forEach(c -> c.register(event)));
      modBus.addListener(RegisterGuiLayersEvent.class, event -> LAYERS.forEach(k -> event.registerAboveAll(k.name(), k.renderer()::draw)));
      modBus.addListener(RegisterKeyMappingsEvent.class, event -> KEY_MAPPINGS.forEach(event::register));
      modBus.addListener(AddLayers.class, NeoForgeClientPlatform::addPlayerLayers);
   }

   @Override
   public <T extends Entity> void entityRenderer(Supplier<? extends EntityType<? extends T>> type, EntityRendererProvider<T> factory) {
      RENDERERS.add(new NeoForgeClientPlatform.RendererEntry<>(type, factory));
   }

   @Override
   public void hudLayer(ResourceLocation name, ClientPlatform.HudRenderer renderer) {
      LAYERS.add(new NeoForgeClientPlatform.HudLayer(name, renderer));
   }

   @Override
   public void onClientTickEnd(Runnable listener) {
      NeoForge.EVENT_BUS.addListener(Post.class, event -> listener.run());
   }

   @Override
   public void onScreenDrawn(ClientPlatform.ScreenDrawer drawer) {
      NeoForge.EVENT_BUS
         .addListener(net.neoforged.neoforge.client.event.ScreenEvent.Render.Post.class, event -> drawer.draw(event.getScreen(), event.getGuiGraphics()));
   }

   @Override
   public void onWorldLeave(Runnable listener) {
      NeoForge.EVENT_BUS.addListener(LoggingOut.class, event -> Minecraft.getInstance().execute(listener));
   }

   @Override
   public void onItemTooltip(BiConsumer<ItemStack, List<Component>> listener) {
      NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, event -> listener.accept(event.getItemStack(), event.getToolTip()));
   }

   private static void addPlayerLayers(AddLayers event) {
      for (Model skin : event.getSkins()) {
         if (event.getSkin(skin) instanceof LivingEntityRenderer living) {
            PLAYER_LAYERS.forEach(f -> living.addLayer(f.apply(living)));
         }
      }
   }

   @Override
   public void playerLayer(Function<LivingEntityRenderer, RenderLayer> factory) {
      PLAYER_LAYERS.add(factory);
   }

   @Override
   public <T extends ModPacket> void receivePacket(ModPacketType<T> type, Consumer<T> handler) {
      NeoForgePlatform.CLIENT_RECEIVERS.put(type.channel(), packet -> handler.accept((T)packet));
   }

   @Override
   public void sendToServer(ModPacket packet) {
      ClientPacketListener connection = Minecraft.getInstance().getConnection();
      if (connection != null && connection.hasChannel(packet.type())) {
         PacketDistributor.sendToServer(packet, new CustomPacketPayload[0]);
      }
   }

   @Override
   public boolean serverHasChannel(ModPacketType<?> type) {
      ClientPacketListener connection = Minecraft.getInstance().getConnection();
      return connection != null && connection.hasChannel(type.type());
   }

   @Override
   public void registerKey(KeyMapping key) {
      KEY_MAPPINGS.add(key);
   }

   @Override
   public void settingsScreen(Function<Screen, Screen> factory) {
      container.registerExtensionPoint(IConfigScreenFactory.class, (IConfigScreenFactory)(mod, parent) -> factory.apply(parent));
   }

   private static record HudLayer(ResourceLocation name, ClientPlatform.HudRenderer renderer) {
   }

   private static record RendererEntry<T extends Entity>(Supplier<? extends EntityType<? extends T>> type, EntityRendererProvider<T> factory) {
      void register(RegisterRenderers event) {
         event.registerEntityRenderer(this.type.get(), this.factory);
      }
   }
}
