package com.speakit.client;

import com.speakit.Config;
import com.speakit.Languages;
import com.speakit.Packets;
import com.speakit.platform.ClientPlatform;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

public class LanguageScreen extends Screen {
   private final Screen previous;
   private int gridY = 48;

   public LanguageScreen(Screen previous) {
      super(Component.translatable("speakit.language.title"));
      this.previous = previous;
   }

   protected void init() {
      int n = Languages.ALL.size();
      int cols = n > 27 && this.width >= 440 ? 4 : (n > 12 ? 3 : 2);
      int h = n > 27 && cols == 3 ? 18 : 20;
      int gap = n > 18 ? 2 : (n > 15 ? 4 : 6);
      int w = Math.max(60, Math.min(140, (this.width - 8 - (cols - 1) * gap) / cols));
      int x0 = this.width / 2 - (cols * w + (cols - 1) * gap) / 2;
      int rows = (n + cols - 1) / cols;
      int y0 = Math.max(4, Math.min(this.top(), this.height - rows * (h + gap) - (this.previous != null ? 34 : 4)));
      this.gridY = y0;

      for (int i = 0; i < Languages.ALL.size(); i++) {
         Languages.Lang l = Languages.ALL.get(i);
         int x = x0 + i % cols * (w + gap);
         int y = y0 + i / cols * (h + gap);
         String label = l.selfName() + "  ·  " + I18n.get("speakit.lang." + l.code(), new Object[0]);
         if (this.font.width(label) > w - 12) {
            label = l.selfName() + " · " + I18n.get("speakit.lang." + l.code(), new Object[0]);
            if (this.font.width(label) > w - 12) {
               String mine = I18n.get("speakit.lang." + l.code(), new Object[0]);
               label = this.font.width(mine) <= w - 12 ? mine : l.selfName();
            }
         }

         Button b = Button.builder(
               Component.literal(l.code().equals(ChallengeSession.language) && this.previous != null ? "» " + label + " «" : label), btn -> this.choose(l)
            )
            .bounds(x, y, w, h)
            .build();
         this.addRenderableWidget(b);
      }

      if (this.previous != null) {
         this.addRenderableWidget(
            Button.builder(Component.translatable("gui.cancel"), bx -> this.onClose())
               .bounds(this.width / 2 - 75, y0 + (Languages.ALL.size() + cols - 1) / cols * (h + gap) + 10, 150, 20)
               .build()
         );
      }
   }

   private int top() {
      return Math.max(50, this.height / 2 - (Languages.ALL.size() > 27 ? 96 : (Languages.ALL.size() > 18 ? 84 : (Languages.ALL.size() > 15 ? 62 : 52))));
   }

   private void choose(Languages.Lang l) {
      ChallengeSession.language = l.code();
      ChallengeSession.askLanguage = false;
      ChallengeSession.stop();
      Words.forget();
      Config cfg = Config.get();
      boolean askMic = this.previous == null && !cfg.micAsked && !cfg.guideSeen;
      if (!askMic) {
         SpeechEngine.forConfig(cfg.engine, l.code()).prepare(l.code());
      }

      if (this.previous == null) {
         Runnable micTest = () -> ClientCompat.openScreen(this.minecraft, new MicrophoneScreen(null, cfg.microphone, d -> {
            }) {
               @Override
               public void onClose() {
                  super.onClose();
                  ClientPlatform.I.sendToServer(new Packets.ChooseLanguage(l.code()));
               }
            });
         if (askMic) {
            ClientCompat.openScreen(this.minecraft, new MicAskScreen(hasMic -> {
               cfg.micAsked = true;
               if (!hasMic) {
                  cfg.engine = "typing";
               }

               Config.save(cfg);
               if (hasMic) {
                  SpeechEngine.forConfig(cfg.engine, l.code()).prepare(l.code());
                  micTest.run();
               } else {
                  ClientPlatform.I.sendToServer(new Packets.ChooseLanguage(l.code()));
                  ClientCompat.openScreen(this.minecraft, null);
               }
            }));
         } else {
            micTest.run();
         }
      } else {
         ClientPlatform.I.sendToServer(new Packets.ChooseLanguage(l.code()));
         this.onClose();
      }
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
      int y0 = this.gridY;
      ClientCompat.push(g, (float)cx, (float)(y0 - 44), 1.5F);
      ClientCompat.centered(g, this.font, this.title.getString(), 0, 0, -14006);
      ClientCompat.pop(g);
      ClientCompat.centered(g, this.font, I18n.get("speakit.language.hint", new Object[0]), cx, y0 - 22, -6645078);
   }
}
