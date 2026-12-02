package com.speakit.platform.neoforge;

import com.speakit.Speakit;
import com.speakit.client.SpeakitClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

@Mod("speakit")
public class NeoForgeEntrypoint {
   public NeoForgeEntrypoint(IEventBus modBus, ModContainer container, Dist dist) {
      NeoForgePlatform.bootstrap(modBus);
      Speakit.records();
      Speakit.init();
      if (dist.isClient()) {
         NeoForgeClientPlatform.bootstrap(modBus, container);
         SpeakitClient.init();
      }
   }
}
