package com.speakit.platform;

import com.speakit.platform.neoforge.NeoForgeClientPlatform;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

public interface ClientPlatform {
   ClientPlatform I = new NeoForgeClientPlatform();

   void onScreenDrawn(ClientPlatform.ScreenDrawer var1);

   <T extends Entity> void entityRenderer(Supplier<? extends EntityType<? extends T>> var1, EntityRendererProvider<T> var2);

   void hudLayer(ResourceLocation var1, ClientPlatform.HudRenderer var2);

   void onClientTickEnd(Runnable var1);

   void onWorldLeave(Runnable var1);

   <T extends ModPacket> void receivePacket(ModPacketType<T> var1, Consumer<T> var2);

   void sendToServer(ModPacket var1);

   boolean serverHasChannel(ModPacketType<?> var1);

   void onItemTooltip(BiConsumer<ItemStack, List<Component>> var1);

   void playerLayer(Function<LivingEntityRenderer, RenderLayer> var1);

   void registerKey(KeyMapping var1);

   void settingsScreen(Function<Screen, Screen> var1);

   @FunctionalInterface
   public interface HudRenderer {
      void draw(GuiGraphics var1, DeltaTracker var2);
   }

   @FunctionalInterface
   public interface ScreenDrawer {
      void draw(Screen var1, GuiGraphics var2);
   }
}
