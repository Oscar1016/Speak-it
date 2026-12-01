package com.speakit.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

public class TypeAnswerScreen extends Screen {
   private EditBox box;

   public TypeAnswerScreen() {
      super(Component.translatable("speakit.type.title_lang", new Object[]{Component.translatable("speakit.lang." + Words.learning().code())}));
   }

   protected void init() {
      ChallengeSession.pause(true);
      int x = this.width / 2 - 120;
      int y = this.height / 2 - 10;
      this.box = new EditBox(this.font, x, y, 240, 20, Component.translatable("speakit.type.title"));
      this.box.setMaxLength(200);
      this.addRenderableWidget(this.box);
      this.addRenderableWidget(Button.builder(Component.translatable("speakit.type.check"), b -> this.submit()).bounds(x, y + 26, 118, 20).build());
      this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> this.onClose()).bounds(x + 122, y + 26, 118, 20).build());
      this.setInitialFocus(this.box);
   }

   private void submit() {
      if (ChallengeSession.current != null && ChallengeSession.prompt != null && !this.box.getValue().isBlank()) {
         ChallengeSession.offer(this.box.getValue(), ChallengeSession.prompt.target());
      }

      this.onClose();
   }

   public boolean keyPressed(int key, int scan, int mods) {
      if (key != 257 && key != 335) {
         return super.keyPressed(key, scan, mods);
      } else {
         this.submit();
         return true;
      }
   }

   public void removed() {
      ChallengeSession.pause(false);
      super.removed();
   }

   public boolean isPauseScreen() {
      return false;
   }

   public void onClose() {
      ClientCompat.openScreen(this.minecraft, null);
   }

   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      super.render(g, mouseX, mouseY, partialTick);
      int cx = this.width / 2;
      int y = this.height / 2 - 10;
      ClientCompat.centered(g, this.font, this.title.getString(), cx, y - 40, -14006);
      if (ChallengeSession.prompt != null) {
         boolean recall = !Words.gameIsTarget();
         String ask = recall ? ChallengeSession.prompt.nativeText() : ChallengeSession.prompt.target();
         ClientCompat.centered(g, this.font, ask, cx, y - 24, -1);
      } else {
         ClientCompat.centered(g, this.font, I18n.get("speakit.type.nothing", new Object[0]), cx, y - 24, -4671288);
      }
   }
}
