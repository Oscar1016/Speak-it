package com.speakit.platform;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

public interface Registrar<T> {
   ResourceKey<? extends Registry<T>> registryKey();

   <V extends T> V register(ResourceKey<T> var1, V var2);

   default <V extends T> V register(ResourceLocation name, V value) {
      return this.register(ResourceKey.create(this.registryKey(), name), value);
   }
}
