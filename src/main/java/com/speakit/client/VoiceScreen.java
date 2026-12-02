package com.speakit.client;

import com.speakit.Config;
import com.speakit.Speakit;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public class VoiceScreen extends Screen {
   private final Screen previous;
   private final String lang = ChallengeSession.language;
   private String engine;
   private String type = Config.get().voiceType;
   private String voice;
   private EditBox keyBox;
   private EditBox voiceIdBox;
   private Button voiceButton;
   private String typedKey;
   private String typedVoice;

   public VoiceScreen(Screen previous) {
      super(Component.translatable("speakit.voice.title"));
      this.previous = previous;
      Config c = Config.get();
      this.engine = c.ttsEngine;
      this.voice = c.voices.getOrDefault(this.lang, "");
   }

   protected void init() {
      int x = this.width / 2 - 150;
      int y = this.height / 2 - 50;
      this.addRenderableWidget(Button.builder(this.engineLabel(), b -> {
         int i = Arrays.asList(Config.TTS_ENGINES).indexOf(this.engine);
         this.engine = Config.TTS_ENGINES[(i + 1) % Config.TTS_ENGINES.length];
         ClientCompat.openScreen(this.minecraft, this.keep());
      }).bounds(x, y, 148, 20).build());
      this.addRenderableWidget(Button.builder(this.typeLabel(), b -> {
         int i = Arrays.asList(Config.VOICE_TYPES).indexOf(this.type);
         this.type = Config.VOICE_TYPES[(i + 1) % Config.VOICE_TYPES.length];
         b.setMessage(this.typeLabel());
      }).bounds(x + 152, y, 148, 20).build());
      if (this.engine.equals("system")) {
         this.voiceButton = (Button)this.addRenderableWidget(Button.builder(this.voiceLabel(), b -> {
            List<String> all = new ArrayList<>();
            all.add("");
            all.addAll(Speaker.voices(this.lang));
            this.voice = all.get((all.indexOf(this.voice) + 1) % all.size());
            b.setMessage(this.voiceLabel());
            Speaker.sayWith(Words.voiceSample(), this.lang, false, this.voice);
         }).bounds(x, y + 24, 300, 20).build());
         this.voiceButton.active = false;
         Speaker.loadVoices(this.lang, () -> this.voiceButton.active = !Speaker.voices(this.lang).isEmpty());
      } else if (this.engine.equals("elevenlabs")) {
         this.keyBox = new EditBox(this.font, x, y + 24, 300, 20, Component.translatable("speakit.voice.key"));
         this.keyBox.setMaxLength(200);
         this.keyBox.setHint(Component.translatable("speakit.voice.key"));
         this.keyBox.setValue(this.typedKey != null ? this.typedKey : Config.get().elevenKey);
         this.addRenderableWidget(this.keyBox);
         this.voiceIdBox = new EditBox(this.font, x, y + 48, 300, 20, Component.translatable("speakit.voice.id"));
         this.voiceIdBox.setMaxLength(64);
         this.voiceIdBox.setHint(Component.translatable("speakit.voice.id"));
         this.voiceIdBox.setValue(this.typedVoice != null ? this.typedVoice : Config.get().elevenVoice);
         this.addRenderableWidget(this.voiceIdBox);
      }

      int by = y + 96;
      this.addRenderableWidget(Button.builder(Component.translatable("speakit.voice.try"), b -> {
         Config saved = snapshot();
         this.apply(Config.get());
         Speaker.say(Words.voiceSample(), this.lang);
         this.restoreLater(saved);
      }).bounds(x, by - 24, 300, 20).build());
      this.addRenderableWidget(Button.builder(Component.translatable("speakit.settings.save"), b -> {
         if (!this.engine.equals("piper") || !Piper.systemOk() || Piper.allowed() && Piper.installed()) {
            this.save();
         } else {
            this.askPiper();
         }
      }).bounds(x, by, 148, 20).build());
      this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> this.onClose()).bounds(x + 152, by, 148, 20).build());
   }

   private void save() {
      this.store();
      this.onClose();
   }

   private void store() {
      Config c = Config.get();
      this.apply(c);
      Config.save(c);
      if (c.ttsEngine.equals("piper")) {
         Piper.startDownload(this.lang);
      }
   }

   private void askPiper() {
      VoiceScreen back = this.keep();
      String text = I18n.get("speakit.piper_setup.text", new Object[]{Piper.archiveName()});
      ClientCompat.openScreen(
         this.minecraft,
         new AskScreen(
            Component.translatable("speakit.piper_setup.title"),
            text,
            List.of(new AskScreen.Choice(Component.translatable("speakit.piper_setup.page"), () -> {
               this.minecraft.keyboardHandler.setClipboard("https://github.com/rhasspy/piper/releases/tag/2023.11.14-2");
               ClientCompat.openLink("https://github.com/rhasspy/piper/releases/tag/2023.11.14-2");
            }), new AskScreen.Choice(Component.translatable("speakit.piper_setup.folder"), () -> {
               try {
                  Files.createDirectories(Piper.folder());
               } catch (IOException var1x) {
                  Speakit.LOGGER.warn("Could not make the Piper folder: {}", var1x.toString());
               }

               ClientCompat.openLink(Piper.folder().toUri().toString());
            }), new AskScreen.Choice(Component.translatable("speakit.piper_setup.done"), () -> {
               Config.get().piperConsent = true;
               back.store();
               ClientCompat.openScreen(this.minecraft, this.previous);
            }), new AskScreen.Choice(CommonComponents.GUI_CANCEL, () -> {
               back.engine = "system";
               ClientCompat.openScreen(this.minecraft, back);
            }))
         )
      );
   }

   private VoiceScreen keep() {
      VoiceScreen s = new VoiceScreen(this.previous);
      s.engine = this.engine;
      s.voice = this.voice;
      s.type = this.type;
      s.typedKey = this.keyBox != null ? this.keyBox.getValue() : this.typedKey;
      s.typedVoice = this.voiceIdBox != null ? this.voiceIdBox.getValue() : this.typedVoice;
      return s;
   }

   private void apply(Config c) {
      c.ttsEngine = this.engine;
      c.voiceType = this.type;
      if (this.voice.isEmpty()) {
         c.voices.remove(this.lang);
      } else {
         c.voices.put(this.lang, this.voice);
      }

      if (this.keyBox != null) {
         c.elevenKey = this.keyBox.getValue().trim();
         c.elevenVoice = this.voiceIdBox.getValue().trim();
      }
   }

   private static Config snapshot() {
      Config c = Config.get();
      Config s = new Config();
      s.ttsEngine = c.ttsEngine;
      s.voiceType = c.voiceType;
      s.voices = new HashMap<>(c.voices);
      s.elevenKey = c.elevenKey;
      s.elevenVoice = c.elevenVoice;
      return s;
   }

   private void restoreLater(Config saved) {
      Thread t = new Thread(() -> {
         try {
            Thread.sleep(400L);
         } catch (InterruptedException var3) {
         }

         this.minecraft.execute(() -> {
            Config c = Config.get();
            c.ttsEngine = saved.ttsEngine;
            c.voiceType = saved.voiceType;
            c.voices = saved.voices;
            c.elevenKey = saved.elevenKey;
            c.elevenVoice = saved.elevenVoice;
         });
      }, "speakit-voice-try");
      t.setDaemon(true);
      t.start();
   }

   private Component typeLabel() {
      return Component.translatable("speakit.voice.type", new Object[]{Component.translatable("speakit.voice.type." + this.type)});
   }

   private Component engineLabel() {
      return Component.translatable("speakit.voice.engine", new Object[]{Component.translatable("speakit.voice.engine." + this.engine)});
   }

   private Component voiceLabel() {
      Component name = this.voice.isEmpty()
         ? Component.translatable("speakit.settings.voice.default")
         : Component.literal(this.voice.length() > 34 ? this.voice.substring(0, 33) + "…" : this.voice);
      return Component.translatable("speakit.settings.voice", new Object[]{name});
   }

   private String hint() {
      String var1 = this.engine;

      return switch (var1) {
         case "piper" -> I18n.get(Piper.supports(this.lang) ? "speakit.voice.hint.piper" : "speakit.voice.hint.piper_none", new Object[0]);
         case "elevenlabs" -> I18n.get("speakit.voice.hint.elevenlabs", new Object[0]);
         default -> I18n.get("speakit.voice.hint.system", new Object[0]);
      };
   }

   public void onClose() {
      ClientCompat.openScreen(this.minecraft, this.previous);
   }

   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      super.render(g, mouseX, mouseY, partialTick);
      int cx = this.width / 2;
      int y = this.height / 2 - 50;
      ClientCompat.centered(g, this.font, this.title.getString(), cx, y - 40, -14006);
      ClientCompat.centered(g, this.font, this.hint(), cx, y - 22, -6645078);
   }
}
