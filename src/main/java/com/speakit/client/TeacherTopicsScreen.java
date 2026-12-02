package com.speakit.client;

import com.speakit.Config;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public class TeacherTopicsScreen extends Screen {
   private final Screen previous;

   public TeacherTopicsScreen(Screen previous) {
      super(Component.translatable("speakit.topics.title"));
      this.previous = previous;
   }

   private static Component onOff(boolean b) {
      return CommonComponents.optionStatus(b);
   }

   protected void init() {
      Config c = Config.get();
      int x = this.width / 2 - 150;
      int y = Math.max(40, this.height / 2 - 70);
      String[] keys = new String[]{"weather", "items", "moves", "rides", "food"};

      for (int i = 0; i < keys.length; i++) {
         String k = keys[i];
         this.addRenderableWidget(Button.builder(label(k), b -> {
            switch (k) {
               case "weather":
                  c.talkWeather = !c.talkWeather;
                  break;
               case "items":
                  c.talkItems = !c.talkItems;
                  break;
               case "moves":
                  c.talkMoves = !c.talkMoves;
                  break;
               case "rides":
                  c.talkRides = !c.talkRides;
                  break;
               default:
                  c.talkFood = !c.talkFood;
            }

            b.setMessage(label(k));
         }).bounds(x, y + i * 24, 300, 20).build());
      }

      this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose()).bounds(x + 75, y + keys.length * 24 + 8, 150, 20).build());
   }

   private static Component label(String k) {
      Config c = Config.get();

      boolean on = switch (k) {
         case "weather" -> c.talkWeather;
         case "items" -> c.talkItems;
         case "moves" -> c.talkMoves;
         case "rides" -> c.talkRides;
         default -> c.talkFood;
      };
      return Component.translatable("speakit.topics." + k, new Object[]{onOff(on)});
   }

   public void onClose() {
      Config.save(Config.get());
      ClientCompat.openScreen(this.minecraft, this.previous);
   }

   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      super.render(g, mouseX, mouseY, partialTick);
      ClientCompat.centered(g, this.font, this.title.getString(), this.width / 2, Math.max(40, this.height / 2 - 70) - 20, -14006);
   }
}
