package com.speakit.client;

import com.speakit.Languages;
import com.speakit.Speakit;
import java.io.IOException;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public class LanguageManagerScreen extends Screen {
   private static final int W = 400;
   private final Screen previous;
   private final int page;
   private int perPage = 8;
   private String state = "";
   private final Map<String, Boolean> installed = new HashMap<>();
   private int ticks;

   public LanguageManagerScreen(Screen previous, int page) {
      super(Component.translatable("speakit.manager.title"));
      this.previous = previous;
      this.page = page;
   }

   private List<Languages.Lang> shown() {
      int from = this.page * this.perPage;
      return Languages.ALL.subList(Math.min(from, Languages.ALL.size()), Math.min(from + this.perPage, Languages.ALL.size()));
   }

   private int pages() {
      return (Languages.ALL.size() + this.perPage - 1) / this.perPage;
   }

   private int top() {
      return Math.max(36, this.height / 2 - this.perPage * 22 / 2 - 8);
   }

   protected void init() {
      this.perPage = Math.max(4, Math.min(10, (this.height - 96) / 22));
      this.installed.clear();

      for (Languages.Lang l : this.shown()) {
         this.installed.put(l.code(), ModelStore.installed(l));
      }

      int x = this.width / 2 - 200;
      int y = this.top();

      for (Languages.Lang l : this.shown()) {
         Button b;
         if (this.installed.get(l.code())) {
            b = Button.builder(Component.translatable(ModelStore.removable(l) ? "speakit.manager.remove" : "speakit.manager.in_use"), btn -> {
               ModelStore.remove(l);
               this.reopen();
            }).bounds(x + 400 - 76, y, 76, 20).build();
            b.active = ModelStore.removable(l);
         } else {
            b = Button.builder(Component.translatable("speakit.manager.install"), btn -> {
               ModelStore.install(l);
               btn.active = false;
            }).bounds(x + 400 - 76, y, 76, 20).build();
            Integer p = ModelStore.PROGRESS.get(l.code());
            b.active = p == null || p < 0;
         }

         this.addRenderableWidget(b);
         y += 22;
      }

      int by = Math.min(this.height - 26, this.top() + this.perPage * 22 + 8);
      Button prev = (Button)this.addRenderableWidget(Button.builder(Component.literal("<"), b -> this.open(this.page - 1)).bounds(x, by, 24, 20).build());
      prev.active = this.page > 0;
      Button next = (Button)this.addRenderableWidget(Button.builder(Component.literal(">"), b -> this.open(this.page + 1)).bounds(x + 28, by, 24, 20).build());
      next.active = this.page < this.pages() - 1;
      this.addRenderableWidget(Button.builder(Component.translatable("speakit.manager.folder"), b -> {
         try {
            Files.createDirectories(ModelStore.folder());
         } catch (IOException var2x) {
            Speakit.LOGGER.warn("Could not make the model folder: {}", var2x.toString());
         }

         ClientCompat.openLink(ModelStore.folder().toUri().toString());
      }).bounds(x + 58, by, 130, 20).build());
      this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose()).bounds(x + 400 - 136, by, 136, 20).build());
      this.state = this.snapshot();
   }

   private String snapshot() {
      StringBuilder s = new StringBuilder();

      for (Languages.Lang l : this.shown()) {
         Integer p = ModelStore.PROGRESS.get(l.code());
         s.append((char)(ModelStore.installed(l) ? 'i' : '-')).append(p == null ? "" : (p < 0 ? "x" : "d")).append(',');
      }

      return s.toString();
   }

   public void tick() {
      super.tick();
      if (++this.ticks % 20 == 0 && !this.snapshot().equals(this.state)) {
         this.reopen();
      }
   }

   private void reopen() {
      this.open(this.page);
   }

   private void open(int p) {
      ClientCompat.openScreen(this.minecraft, new LanguageManagerScreen(this.previous, Math.max(0, Math.min(p, this.pages() - 1))));
   }

   public void onClose() {
      ClientCompat.openScreen(this.minecraft, this.previous);
   }

   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      super.render(g, mouseX, mouseY, partialTick);
      int cx = this.width / 2;
      int x = cx - 200;
      int y = this.top();
      ClientCompat.centered(g, this.font, this.title.getString() + "  (" + (this.page + 1) + "/" + this.pages() + ")", cx, y - 30, -14006);
      ClientCompat.centered(g, this.font, I18n.get("speakit.manager.hint", new Object[0]), cx, y - 16, -6645078);

      for (Languages.Lang l : this.shown()) {
         boolean current = l.code().equals(ChallengeSession.language);
         String name = (current ? "» " : "") + l.selfName() + " · " + I18n.get("speakit.lang." + l.code(), new Object[0]);

         while (name.length() > 4 && this.font.width(name) > 144) {
            name = name.substring(0, name.length() - 2) + "…";
         }

         ClientCompat.text(g, this.font, name, x, y + 6, current ? -8064 : -2039576);
         Integer p = ModelStore.PROGRESS.get(l.code());
         boolean in = this.installed.getOrDefault(l.code(), false);
         int shared = ModelStore.sharedBy(l);
         String status = p != null
            ? (p < 0 ? I18n.get("speakit.manager.failed", new Object[0]) : I18n.get("speakit.manager.downloading", new Object[]{p}))
            : (in ? "✔ " + I18n.get("speakit.manager.installed", new Object[0]) + " · " : "")
               + ModelStore.size(l)
               + (shared > 1 ? " · ×" + shared : "")
               + (in ? "" : " · " + ModelStore.host(l));

         while (status.length() > 4 && this.font.width(status) > 168) {
            status = status.substring(0, status.length() - 2) + "…";
         }

         int color = p != null && p < 0 ? -40864 : (in ? -9379696 : -6645078);
         ClientCompat.text(g, this.font, status, x + 150, y + 6, color);
         y += 22;
      }
   }
}
