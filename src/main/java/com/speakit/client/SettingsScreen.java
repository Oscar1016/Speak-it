package com.speakit.client;

import com.speakit.Config;
import com.speakit.Packets;
import com.speakit.platform.ClientPlatform;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public class SettingsScreen extends Screen {
   private static final int MIN_SCORE = 30;
   private static final int MAX_SCORE = 100;
   private final Screen previous;
   private final int pass0;

   public SettingsScreen(Screen previous) {
      super(Component.translatable("speakit.settings.title"));
      this.previous = previous;
      this.pass0 = Config.get().passScore;
   }

   @Override
   protected void init() {
      Config c = Config.get();
      int w = 240;
      int x = this.width / 2 - w / 2;
      int y = Math.max(40, this.height / 2 - 58);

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

      this.addRenderableWidget(new PrecisionSlider(x, y + 38, w, 20, c.passScore));

      this.addRenderableWidget(
         Button.builder(randomLabel(c.randomLanguage), b -> {
            c.randomLanguage = !c.randomLanguage;
            Config.save(c);
            b.setMessage(randomLabel(c.randomLanguage));
         }).bounds(x, y + 66, w, 20).build()
      );

      this.addRenderableWidget(
         Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
            .bounds(this.width / 2 - 75, y + 102, 150, 20)
            .build()
      );
   }

   private static Component randomLabel(boolean on) {
      return Component.translatableWithFallback(
         "speakit.settings.random_simple",
         "Idioma aleatorio: %s",
         on ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF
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
      Config.save(c);
      if (this.minecraft != null && this.minecraft.getConnection() != null && c.passScore != this.pass0) {
         ClientPlatform.I.sendToServer(new Packets.Result(-2027, c.passScore, "pass"));
      }

      ClientCompat.openScreen(this.minecraft, this.previous);
   }

   @Override
   public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      super.renderBackground(g, mouseX, mouseY, partialTick);
      int cx = this.width / 2;
      int w = 260;
      int x = cx - w / 2;
      int y = Math.max(40, this.height / 2 - 58);
      ClientCompat.fill(g, x - 12, y - 30, x + w + 12, y + 146, -1609560040);
   }

   @Override
   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      super.render(g, mouseX, mouseY, partialTick);
      int cx = this.width / 2;
      int y = Math.max(40, this.height / 2 - 58);

      ClientCompat.centered(g, this.font, this.title.getString(), cx, y - 20, -14006);

      String micLine = I18n.get("speakit.settings.mic", this.currentMicText());
      ClientCompat.centered(g, this.font, micLine, cx, y + 24, -4671288);

      Component remake = Component.translatableWithFallback("speakit.settings.remake", "Speakit es un remake de SayIt, del creador SpicesFire");
      ClientCompat.centered(g, this.font, remake.getString(), cx, y + 130, -6645078);
   }

   private static final class PrecisionSlider extends AbstractSliderButton {
      PrecisionSlider(int x, int y, int width, int height, int initialScore) {
         super(x, y, width, height, Component.empty(), toSliderValue(initialScore));
         this.updateMessage();
      }

      private static double toSliderValue(int score) {
         int clamped = Math.max(MIN_SCORE, Math.min(MAX_SCORE, score));
         return (double)(clamped - MIN_SCORE) / (double)(MAX_SCORE - MIN_SCORE);
      }

      private int score() {
         return MIN_SCORE + (int)Math.round(this.value * (double)(MAX_SCORE - MIN_SCORE));
      }

      @Override
      protected void updateMessage() {
         this.setMessage(
            Component.translatableWithFallback("speakit.settings.voice_precision", "Precisión de la voz: %s%%", this.score())
         );
      }

      @Override
      protected void applyValue() {
         Config c = Config.get();
         c.passScore = this.score();
         Config.save(c);
      }
   }
}
