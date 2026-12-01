package com.speakit.client;

import com.speakit.Config;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

public class MicrophoneScreen extends Screen {
   private static final int PER_PAGE = 6;
   private final Screen previous;
   private final Consumer<String> onPick;
   private final List<String> devices = new ArrayList<>();
   private String chosen;
   private int page;
   private boolean testing;
   private boolean testFailed;

   public MicrophoneScreen(Screen previous, String current, Consumer<String> onPick) {
      super(Component.translatable("speakit.mic.title"));
      this.previous = previous;
      this.onPick = onPick;
      this.chosen = current == null ? "" : current;
   }

   protected void init() {
      this.devices.clear();
      this.devices.add("");
      this.devices.addAll(Microphone.devices());
      int pages = Math.max(1, (this.devices.size() + 6 - 1) / 6);
      this.page = Math.min(this.page, pages - 1);
      int x = this.width / 2 - 150;
      int y = this.height / 2 - 78;

      for (int i = 0; i < 6; i++) {
         int idx = this.page * 6 + i;
         if (idx >= this.devices.size()) {
            break;
         }

         String d = this.devices.get(idx);
         this.addRenderableWidget(Button.builder(this.label(d), b -> this.pick(d)).bounds(x, y + i * 22, 300, 20).build());
      }

      int by = y + 132 + 30;
      if (pages > 1) {
         Button prev = Button.builder(Component.literal("<"), b -> {
            this.page--;
            this.rebuildWidgets();
         }).bounds(x, by, 32, 20).build();
         prev.active = this.page > 0;
         this.addRenderableWidget(prev);
         this.addRenderableWidget(
            Button.builder(Component.translatableWithFallback("speakit.settings.detect_mic", "Detectar micrófono"), b -> this.redetect())
               .bounds(x + 36, by, 126, 20)
               .build()
         );
         this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose()).bounds(x + 166, by, 98, 20).build());
         Button next = Button.builder(Component.literal(">"), b -> {
            this.page++;
            this.rebuildWidgets();
         }).bounds(x + 268, by, 32, 20).build();
         next.active = this.page < pages - 1;
         this.addRenderableWidget(next);
      } else {
         this.addRenderableWidget(
            Button.builder(Component.translatableWithFallback("speakit.settings.detect_mic", "Detectar micrófono"), b -> this.redetect())
               .bounds(x, by, 148, 20)
               .build()
         );
         this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose()).bounds(x + 152, by, 148, 20).build());
      }

      this.startTest();
   }

   private void redetect() {
      if (this.testing) {
         Microphone.stop();
         this.testing = false;
      }

      this.page = 0;
      this.rebuildWidgets();
   }

   private Component label(String device) {
      String name = device.isEmpty() ? I18n.get("speakit.settings.mic.default", new Object[0]) : device;
      if (name.startsWith("OpenAL Soft on ")) {
         name = name.substring("OpenAL Soft on ".length());
      }
      if (name.length() > 40) {
         name = name.substring(0, 39) + "…";
      }

      return Component.literal(device.equals(this.chosen) ? "» " + name + " «" : name);
   }

   private void pick(String device) {
      this.chosen = device;
      Config c = Config.get();
      c.microphone = device;
      Config.save(c);
      this.onPick.accept(device);
      this.rebuildWidgets();
   }

   private void startTest() {
      if (ChallengeSession.current == null) {
         this.testing = Microphone.start(this.chosen, (pcm, n) -> {
         });
         this.testFailed = !this.testing;
      }
   }

   public void removed() {
      if (this.testing) {
         Microphone.stop();
         this.testing = false;
      }

      super.removed();
   }

   public boolean isPauseScreen() {
      return false;
   }

   public void onClose() {
      ClientCompat.openScreen(this.minecraft, this.previous);
   }

   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      super.render(g, mouseX, mouseY, partialTick);
      int cx = this.width / 2;
      int x = cx - 150;
      int y = this.height / 2 - 78;
      ClientCompat.centered(g, this.font, this.title.getString(), cx, y - 30, -14006);
      ClientCompat.centered(g, this.font, I18n.get("speakit.mic.hint", new Object[0]), cx, y - 16, -6645078);
      int my = y + 132 + 6;
      String status = ChallengeSession.current != null
         ? I18n.get("speakit.mic.busy", new Object[0])
         : (this.testFailed ? I18n.get("speakit.mic.failed", new Object[0]) : I18n.get("speakit.mic.speak", new Object[0]));
      boolean silent = this.testing && Microphone.deadSilent;
      ClientCompat.text(g, this.font, status, x, my, this.testFailed ? -42406 : -4671288);
      if (silent) {
         ClientCompat.centered(g, this.font, I18n.get(Microphone.silentKey(), new Object[0]), cx, my + 14, -42406);
      }

      int bx = x + 130;
      ClientCompat.fill(g, bx, my + 1, x + 300, my + 8, -13881794);
      float level = this.testing ? Microphone.level : 0.0F;
      int w = (int)((float)(x + 300 - bx) * Math.min(1.0F, level * 2.5F));
      ClientCompat.fill(g, bx, my + 1, bx + w, my + 8, level > 0.04F ? -10755203 : -9803142);
   }
}
