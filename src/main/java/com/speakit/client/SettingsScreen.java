package com.speakit.client;

import com.speakit.Config;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public class SettingsScreen extends Screen {
   private final Screen previous;

   public SettingsScreen(Screen previous) {
      super(Component.translatable("speakit.settings.title"));
      this.previous = previous;
   }

   @Override
   protected void init() {
      Config c = Config.get();
      int w = 240;
      int x = this.width / 2 - w / 2;
      int y = Math.max(40, this.height / 2 - 44);

      this.addRenderableWidget(
         Button.builder(
               Component.translatableWithFallback("speakit.settings.detect_mic", "Detectar micrófono"),
               b -> ClientCompat.openScreen(this.minecraft, new MicrophoneScreen(this, c.microphone, d -> {
                  c.microphone = d;
                  Config.save(c);
               }))
            )
            .bounds(x, y, w, 20)
            .build()
      );

      this.addRenderableWidget(
         Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
            .bounds(this.width / 2 - 75, y + 58, 150, 20)
            .build()
      );
   }

   private String currentMicText() {
      String m = Config.get().microphone;
      if (m == null || m.isEmpty()) {
         return I18n.get("speakit.settings.mic.default");
      }
      if (m.startsWith("OpenAL Soft on ")) {
         m = m.substring("OpenAL Soft on ".length());
      }
      return m.length() > 34 ? m.substring(0, 33) + "…" : m;
   }

   @Override
   public void onClose() {
      Config c = Config.get();
      c.passScore = 75;
      Config.save(c);
      ClientCompat.openScreen(this.minecraft, this.previous);
   }

   @Override
   public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      super.renderBackground(g, mouseX, mouseY, partialTick);
      int cx = this.width / 2;
      int w = 260;
      int x = cx - w / 2;
      int y = Math.max(40, this.height / 2 - 44);
      ClientCompat.fill(g, x - 12, y - 30, x + w + 12, y + 88, -1609560040);
   }

   @Override
   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      super.render(g, mouseX, mouseY, partialTick);
      int cx = this.width / 2;
      int y = Math.max(40, this.height / 2 - 44);

      ClientCompat.centered(g, this.font, this.title.getString(), cx, y - 20, -14006);

      String micLine = I18n.get("speakit.settings.mic", this.currentMicText());
      ClientCompat.centered(g, this.font, micLine, cx, y + 24, -4671288);

      Component precisionLine = Component.translatableWithFallback("speakit.settings.voice_precision", "Precisión de la voz: %s%%", 75);
      ClientCompat.centered(g, this.font, precisionLine.getString(), cx, y + 38, -4671288);
   }
}
