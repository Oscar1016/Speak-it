package com.speakit.platform;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public final class ModPacketType<T extends ModPacket> {
   private final Type<T> type;
   private final StreamCodec<? super RegistryFriendlyByteBuf, T> codec;

   public ModPacketType(Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
      this.type = type;
      this.codec = codec;
   }

   public Type<T> type() {
      return this.type;
   }

   public StreamCodec<? super RegistryFriendlyByteBuf, T> codec() {
      return this.codec;
   }

   public ResourceLocation channel() {
      return this.type.id();
   }
}
