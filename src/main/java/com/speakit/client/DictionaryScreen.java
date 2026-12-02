package com.speakit.client;

import com.speakit.ChallengeManager;
import com.speakit.Compat;
import com.speakit.Packets;
import com.speakit.platform.ClientPlatform;
import com.speakit.platform.Platform;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;

public class DictionaryScreen extends Screen {
   private static int lastSaid = -1;
   private static String picked;
   private static long lastSaidAt;
   private static final int ROW = 20;
   private static final int PANEL_W = 300;
   private int scroll;
   private static boolean creatures;
   private static final String[] GROUPS = new String[]{"all", "food", "tools", "blocks", "other", "missed"};
   private static final int MISSED = 5;
   private static final String[] GEAR = new String[]{
      "pickaxe",
      "_axe",
      "shovel",
      "_hoe",
      "sword",
      "bow",
      "crossbow",
      "trident",
      "mace",
      "shield",
      "shears",
      "fishing_rod",
      "helmet",
      "chestplate",
      "leggings",
      "boots",
      "flint_and_steel",
      "brush",
      "spyglass"
   };
   private static int group;
   private static int[] totals;
   private static List<String> filtered;
   private static int filteredGroup = -1;
   private static int filteredFrom = -1;
   private static List<String> filteredSrc;
   private final Map<String, Words.Prompt> cache = new HashMap<>();
   private final Map<String, String> readings = new HashMap<>();

   static int groupOf(String id) {
      Item item = ChallengeManager.item(id);
      if (item == null) {
         return 4;
      } else if (Compat.edible(item)) {
         return 1;
      } else {
         String path = id.substring(id.indexOf(58) + 1);

         for (String g : GEAR) {
            if (path.endsWith(g) || path.equals(g.replace("_", ""))) {
               return 2;
            }
         }

         return item instanceof BlockItem ? 3 : 4;
      }
   }

   private static int[] totals() {
      if (totals == null) {
         int[] t = new int[GROUPS.length];

         for (Item item : BuiltInRegistries.ITEM) {
            String id = ChallengeManager.itemId(item);
            if (!id.equals("minecraft:air")) {
               t[0]++;
               t[groupOf(id)]++;
            }
         }

         totals = t;
      }

      return totals;
   }

   private static List<String> list() {
      if (creatures) {
         return ChallengeSession.mobs;
      } else if (group == 0) {
         return ChallengeSession.words;
      } else if (group == 5) {
         return Mistakes.list(ChallengeSession.language);
      } else {
         if (filtered == null || filteredGroup != group || filteredSrc != ChallengeSession.words || filteredFrom != ChallengeSession.words.size()) {
            filtered = ChallengeSession.words.stream().filter(id -> groupOf(id) == group).toList();
            filteredGroup = group;
            filteredFrom = ChallengeSession.words.size();
            filteredSrc = ChallengeSession.words;
         }

         return filtered;
      }
   }

   private static Component groupLabel() {
      if (group == 5) {
         return Component.translatable("speakit.group.missed").append(" " + list().size());
      } else {
         int learned = group == 0 ? ChallengeSession.words.size() : list().size();
         return Component.translatable("speakit.group." + GROUPS[group]).append(" " + learned + "/" + totals()[group]);
      }
   }

   private static String typeOf(String key) {
      String[] p = key.split("\\.");
      if (key.contains(".species.") && p.length >= 3) {
         return p[0] + ":" + p[2];
      } else {
         return p.length >= 3 ? p[1] + ":" + p[2] : key;
      }
   }

   private Words.Prompt prompt(String id) {
      return this.cache.computeIfAbsent((creatures ? "mob|" : "") + id, k -> creatures ? Words.mob(id, typeOf(id)) : Words.word(id));
   }

   public DictionaryScreen() {
      super(Component.translatable("speakit.dictionary.title"));
   }

   private int rows() {
      return Math.max(3, (this.height - 128) / 20);
   }

   protected void init() {
      int x = this.width / 2 - 150;
      int y = this.height - 30;
      this.addRenderableWidget(Button.builder(Component.translatable("speakit.dictionary.practice"), b -> {
         ClientPlatform.I.sendToServer(new Packets.Practice(0, !creatures && picked != null ? picked : ""));
         this.onClose();
      }).tooltip(Tooltip.create(Component.translatable("speakit.dictionary.practice_tip"))).bounds(x, y, 72, 20).build());
      this.addRenderableWidget(Button.builder(Component.translatable(creatures ? "speakit.dictionary.items" : "speakit.dictionary.creatures"), b -> {
         creatures = !creatures;
         this.scroll = 0;
         this.clearWidgets();
         this.init();
      }).bounds(x + 76, y, 72, 20).build());
      this.addRenderableWidget(
         Button.builder(Component.translatable("speakit.dictionary.settings"), b -> ClientCompat.openScreen(this.minecraft, new SettingsScreen(this)))
            .bounds(x + 152, y, 72, 20)
            .build()
      );
      this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> this.onClose()).bounds(x + 228, y, 72, 20).build());
      if (!creatures) {
         this.addRenderableWidget(Button.builder(groupLabel(), b -> {
            group = (group + 1) % GROUPS.length;
            this.scroll = 0;
            this.clearWidgets();
            this.init();
         }).tooltip(Tooltip.create(Component.translatable("speakit.group.tip"))).bounds(x, 8, 100, 16).build());
      }

      this.addRenderableWidget(
         Button.builder(Component.translatable("speakit.dictionary.export").append(" ⤓"), b -> this.exportAnki())
            .tooltip(Tooltip.create(Component.translatable("speakit.dictionary.export_tip")))
            .bounds(x + 300 - 76, 8, 76, 16)
            .build()
      );
   }

   public boolean mouseScrolled(double mx, double my, double dx, double dy) {
      int max = Math.max(0, list().size() - this.rows());
      this.scroll = Math.max(0, Math.min(max, this.scroll - (int)Math.signum(dy)));
      return true;
   }

   public boolean mouseClicked(double mx, double my, int button) {
      if (super.mouseClicked(mx, my, button)) {
         return true;
      } else {
         int x = this.width / 2 - 150;
         int top = 64;
         if (mx >= (double)x && mx <= (double)(x + 300) && my >= (double)top && my < (double)(top + this.rows() * 20)) {
            int idx = this.scroll + (int)((my - (double)top) / 20.0);
            if (idx >= 0 && idx < list().size()) {
               Words.Prompt p = this.prompt(list().get(idx));
               long now = System.currentTimeMillis();
               boolean slow = idx == lastSaid && now - lastSaidAt < 3000L;
               lastSaid = slow ? -1 : idx;
               if (!creatures) {
                  picked = list().get(idx);
               }

               lastSaidAt = now;
               Speaker.say(p.target(), ChallengeSession.language, slow);
               return true;
            }
         }

         return false;
      }
   }

   private void exportAnki() {
      String lang = ChallengeSession.language;
      StringBuilder b = new StringBuilder("#separator:tab\n#html:false\n#columns:Front\tReading\tBack\n#tags column:4\n");
      int n = 0;

      for (String id : ChallengeSession.words) {
         n += card(b, Words.word(id), "speakit item");
      }

      for (String key : ChallengeSession.mobs) {
         n += card(b, Words.mob(key, typeOf(key)), "speakit creature");
      }

      try {
         Path dir = Platform.I.configDir().resolve("speakit").resolve("export");
         Files.createDirectories(dir);
         Path file = dir.resolve("speakit-" + lang + "-" + LocalDate.now() + ".txt");
         Files.writeString(file, b.toString(), StandardCharsets.UTF_8);
         SpeakitClient.message(
            Component.translatable("speakit.dictionary.exported", new Object[]{n, file.toAbsolutePath().toString()}).withStyle(ChatFormatting.GREEN),
            false
         );
      } catch (IOException var6) {
         SpeakitClient.message(Component.literal("Export failed: " + var6.getMessage()), false);
      }

      this.onClose();
   }

   private static int card(StringBuilder b, Words.Prompt p, String tag) {
      String front = clean(p.target());
      if (front.isBlank()) {
         return 0;
      } else {
         String reading = Romanizer.of(p.target(), ChallengeSession.language);
         b.append(front)
            .append('\t')
            .append(reading == null ? "" : clean(reading))
            .append('\t')
            .append(clean(p.nativeText()))
            .append('\t')
            .append(tag)
            .append('\n');
         return 1;
      }
   }

   private static String clean(String s) {
      return s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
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
      int x = cx - 150;
      ClientCompat.centered(g, this.font, this.title.getString(), cx, 14, -14006);
      ClientCompat.centered(
         g,
         this.font,
         I18n.get("speakit.dictionary.stats", new Object[]{ChallengeSession.words.size(), ChallengeSession.sentences, ChallengeSession.lost}),
         cx,
         28,
         -4671288
      );
      long now = System.currentTimeMillis();
      int mastered = 0;
      int dueNow = 0;

      for (long d : ChallengeSession.due) {
         if (d < 0L) {
            mastered++;
         } else if (d > 0L && d <= now) {
            dueNow++;
         }
      }

      ClientCompat.centered(
         g, this.font, I18n.get("speakit.dictionary.progress", new Object[]{mastered, dueNow, ChallengeSession.streak}), cx, 40, -7351297
      );
      List<Integer> goals = ChallengeSession.goals;
      if (goals.get(0) >= 0 && !creatures) {
         int[] need = new int[]{5, 2, 3};
         boolean all = true;

         for (int i = 0; i < 3; i++) {
            all &= goals.get(i) >= need[i];
         }

         String line = I18n.get(
            "speakit.dictionary.goals",
            new Object[]{Math.min(goals.get(0), need[0]), need[0], Math.min(goals.get(1), need[1]), need[1], Math.min(goals.get(2), need[2]), need[2]}
         );
         ClientCompat.centered(g, this.font, line, cx, 50, all ? -10755203 : -4671288);
      }

      int top = 64;
      ClientCompat.fill(g, x - 4, top - 4, x + 300 + 4, top + this.rows() * 20 + 2, -1341124584);
      if (creatures) {
         ClientCompat.centered(g, this.font, I18n.get("speakit.dictionary.creature_count", new Object[]{list().size()}), cx, top - 12, -14006);
      }

      if (list().isEmpty()) {
         ClientCompat.centered(
            g, this.font, I18n.get(creatures ? "speakit.dictionary.no_creatures" : "speakit.dictionary.empty", new Object[0]), cx, top + 20, -7697766
         );
      } else {
         boolean sameLanguage = Words.gameIsTarget();

         for (int i = 0; i < this.rows(); i++) {
            int idx = this.scroll + i;
            if (idx >= list().size()) {
               break;
            }

            String id = list().get(idx);
            Words.Prompt p = this.prompt(id);
            int y = top + i * 20;
            if (!creatures && id.equals(picked)) {
               ClientCompat.fill(g, x - 2, y - 2, x + 300 + 2, y + 20 - 2, 1090504773);
            }

            if (!p.icon().isEmpty()) {
               ClientCompat.item(g, p.icon(), x, y);
            }

            String reading = this.readings.get(id);
            if (reading == null) {
               reading = Romanizer.of(p.target(), Words.learning().code());
               if (reading != null) {
                  this.readings.put(id, reading);
               } else {
                  reading = "";
               }
            }

            if (reading.isEmpty()) {
               ClientCompat.text(g, this.font, p.target(), x + 22, y + 4, -1);
            } else {
               ClientCompat.text(g, this.font, p.target(), x + 22, y, -1);
               ClientCompat.push(g, (float)(x + 22), (float)(y + 10), 0.75F);
               ClientCompat.text(g, this.font, reading, 0, 0, -7351297);
               ClientCompat.pop(g);
            }

            if (!sameLanguage) {
               ClientCompat.text(g, this.font, p.nativeText(), x + 150, y, -6645078);
            }

            if (!creatures) {
               if (group == 5) {
                  String m = I18n.get("speakit.dictionary.missed_n", new Object[]{Mistakes.count(ChallengeSession.language, id)});
                  ClientCompat.text(g, this.font, m, x + 300 - this.font.width(m), y, -30118);
               }

               int wi = ChallengeSession.words.indexOf(id);
               if (wi >= 0) {
                  long dx = wi < ChallengeSession.due.size() ? ChallengeSession.due.get(wi) : 0L;
                  String when = dx < 0L
                     ? I18n.get("speakit.dictionary.mastered", new Object[0])
                     : (
                        dx == 0L
                           ? ""
                           : (
                              dx <= now
                                 ? I18n.get("speakit.dictionary.due_now", new Object[0])
                                 : I18n.get("speakit.dictionary.due_in", new Object[]{Math.max(1L, (dx - now + 86399999L) / 86400000L)})
                           )
                     );
                  if (!when.isEmpty()) {
                     ClientCompat.push(g, (float)(x + 150), (float)(y + 10), 0.75F);
                     ClientCompat.text(g, this.font, when, 0, 0, dx < 0L ? -14006 : (dx <= now ? -10755203 : -8750454));
                     ClientCompat.pop(g);
                  }

                  if (group != 5 && wi < ChallengeSession.scores.size()) {
                     int score = ChallengeSession.scores.get(wi);
                     String s = score + "%";
                     ClientCompat.text(g, this.font, s, x + 300 - this.font.width(s), y, score >= 90 ? -10755203 : (score >= 75 ? -14006 : -30118));
                  }

                  int level = ChallengeSession.mastery(id);
                  if (level >= 0) {
                     String badge = (level == 3 ? "★ " : "") + I18n.get("speakit.mastery." + level, new Object[0]);
                     int[] colors = new int[]{-6645078, -8603393, -10755203, -14006};
                     ClientCompat.push(g, (float)(x + 300) - (float)this.font.width(badge) * 0.75F, (float)(y + 10), 0.75F);
                     ClientCompat.text(g, this.font, badge, 0, 0, colors[level]);
                     ClientCompat.pop(g);
                  }
               }
            }
         }
      }
   }
}
