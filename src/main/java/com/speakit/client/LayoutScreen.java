package com.speakit.client;

import com.speakit.Config;
import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class LayoutScreen extends Screen {
   private static final int PW = 210;
   private static final int PH = 52;
   private static final int PANEL = -803726810;
   private static final int GOLD = -14006;
   private static final int GRAY = -4671288;
   private static final int DIM = -7697766;
   private final Screen previous;
   private final Config draft = new Config();
   private int dragging;
   private double offX;
   private double offY;
   private Button presetButton;
   private Button teacherButton;

   public LayoutScreen(Screen previous) {
      super(Component.translatable("speakit.layout.title"));
      this.previous = previous;
      Config c = Config.get();
      this.draft.hudPosition = c.hudPosition;
      this.draft.hudX = c.hudX;
      this.draft.hudY = c.hudY;
      this.draft.teacher = c.teacher;
      this.draft.teacherFree = c.teacherFree;
      this.draft.teacherX = c.teacherX;
      this.draft.teacherY = c.teacherY;
   }

   protected void init() {
      int x = this.width / 2 - 150;
      int y = this.height - 52;
      this.presetButton = Button.builder(this.presetLabel(), b -> {
         int i = Arrays.asList(Config.HUD_POSITIONS).indexOf(this.draft.hudPosition);
         this.draft.hudPosition = Config.HUD_POSITIONS[(i + 1) % Config.HUD_POSITIONS.length];
         b.setMessage(this.presetLabel());
      }).bounds(x, y, 148, 20).build();
      this.addRenderableWidget(this.presetButton);
      this.teacherButton = Button.builder(this.teacherLabel(), b -> {
         this.draft.teacherFree = !this.draft.teacherFree;
         if (this.draft.teacherFree) {
            int[] p = HudLayout.panel(this.draft, this.width, this.height, 210, 52);
            this.setTeacherAt((double)(p[0] + 210 + 6), (double)(p[1] + 2));
         }

         b.setMessage(this.teacherLabel());
      }).bounds(x + 152, y, 148, 20).build();
      this.addRenderableWidget(this.teacherButton);
      this.addRenderableWidget(Button.builder(Component.translatable("speakit.settings.save"), b -> {
         Config c = Config.get();
         c.hudPosition = this.draft.hudPosition;
         c.hudX = this.draft.hudX;
         c.hudY = this.draft.hudY;
         c.teacherFree = this.draft.teacherFree;
         c.teacherX = this.draft.teacherX;
         c.teacherY = this.draft.teacherY;
         Config.save(c);
         this.onClose();
      }).bounds(x, y + 24, 148, 20).build());
      this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> this.onClose()).bounds(x + 152, y + 24, 148, 20).build());
   }

   private Component presetLabel() {
      return Component.translatable("speakit.settings.panel", new Object[]{Component.translatable("speakit.panel." + this.draft.hudPosition)});
   }

   private Component teacherLabel() {
      return Component.translatable(this.draft.teacherFree ? "speakit.layout.teacher_free" : "speakit.layout.teacher_locked");
   }

   private void setTeacherAt(double tx, double ty) {
      this.draft.teacherX = clamp((float)((tx - 2.0) / (double)Math.max(1, this.width - 24 - 4)));
      this.draft.teacherY = clamp((float)((ty - 2.0) / (double)Math.max(1, this.height - 33 - 4)));
   }

   private static float clamp(float f) {
      return Math.max(0.0F, Math.min(1.0F, f));
   }

   private boolean onPanel(double mx, double my) {
      int[] p = HudLayout.panel(this.draft, this.width, this.height, 210, 52);
      return mx >= (double)p[0] && mx < (double)(p[0] + 210) && my >= (double)p[1] && my < (double)(p[1] + 52);
   }

   private boolean onTeacher(double mx, double my) {
      int[] p = HudLayout.panel(this.draft, this.width, this.height, 210, 52);
      int[] t = HudLayout.teacher(this.draft, this.width, this.height, p[0], p[1], 210);
      return mx >= (double)(t[0] - 2) && mx < (double)(t[0] + 24 + 2) && my >= (double)(t[1] - 2) && my < (double)(t[1] + 33 + 2);
   }

   private boolean press(double mx, double my) {
      int[] p = HudLayout.panel(this.draft, this.width, this.height, 210, 52);
      if (this.draft.teacher && this.onTeacher(mx, my)) {
         int[] t = HudLayout.teacher(this.draft, this.width, this.height, p[0], p[1], 210);
         if (!this.draft.teacherFree) {
            this.draft.teacherFree = true;
            this.teacherButton.setMessage(this.teacherLabel());
         }

         this.dragging = 2;
         this.offX = mx - (double)t[0];
         this.offY = my - (double)t[1];
         return true;
      } else if (this.onPanel(mx, my)) {
         this.dragging = 1;
         this.offX = mx - (double)p[0];
         this.offY = my - (double)p[1];
         return true;
      } else {
         return false;
      }
   }

   private void follow(int mx, int my) {
      if (this.dragging == 1) {
         this.draft.hudPosition = "custom";
         this.draft.hudX = clamp((float)(((double)mx - this.offX) / (double)Math.max(1, this.width - 210)));
         this.draft.hudY = clamp((float)(((double)my - this.offY) / (double)Math.max(1, this.height - 52)));
         this.presetButton.setMessage(this.presetLabel());
      } else if (this.dragging == 2) {
         this.setTeacherAt((double)mx - this.offX, (double)my - this.offY);
      }
   }

   public boolean mouseClicked(double mx, double my, int button) {
      return super.mouseClicked(mx, my, button) ? true : button == 0 && this.press(mx, my);
   }

   public boolean mouseReleased(double mx, double my, int button) {
      this.dragging = 0;
      return super.mouseReleased(mx, my, button);
   }

   public void onClose() {
      ClientCompat.openScreen(this.minecraft, this.previous);
   }

   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      super.render(g, mouseX, mouseY, partialTick);
      this.follow(mouseX, mouseY);
      int cx = this.width / 2;
      ClientCompat.centered(g, this.font, I18n.get("speakit.layout.hint", new Object[0]), cx, this.height - 68, -7697766);
      int[] p = HudLayout.panel(this.draft, this.width, this.height, 210, 52);
      int x = p[0];
      int y = p[1];
      ClientCompat.fill(g, x, y, x + 210, y + 52, -803726810);
      ClientCompat.fill(g, x, y, x + 2, y + 52, -14006);
      if (this.dragging == 1) {
         ClientCompat.fill(g, x, y + 52 - 1, x + 210, y + 52, -14006);
      }

      ItemStack stone = new ItemStack(Items.STONE);
      ClientCompat.item(g, stone, x + 8, y + 14);
      String lang = I18n.get("speakit.lang." + Words.learning().code(), new Object[0]);
      ClientCompat.text(g, this.font, I18n.get("speakit.hud.say_word", new Object[]{lang}), x + 30, y + 5, -7697766);
      ClientCompat.push(g, (float)(x + 30), (float)(y + 16), 1.5F);
      ClientCompat.text(g, this.font, Words.inTarget(stone.getItem()), 0, 0, -14006);
      ClientCompat.pop(g);
      ClientCompat.text(g, this.font, Words.local(stone.getHoverName()), x + 30, y + 32, -4671288);
      ClientCompat.fill(g, x + 30, y + 44, x + 210 - 6, y + 46, -14006);
      if (this.draft.teacher) {
         int[] t = HudLayout.teacher(this.draft, this.width, this.height, x, y, 210);
         Teacher.preview = true;

         try {
            Teacher.draw(g, t[0], t[1]);
         } finally {
            Teacher.preview = false;
         }
      }
   }
}
