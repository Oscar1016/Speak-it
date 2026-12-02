package com.speakit.client;

import com.speakit.ChallengeManager;
import com.speakit.Compat;
import com.speakit.Config;
import com.speakit.Languages;
import com.speakit.Packets;
import com.speakit.Speakit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class Words {
   private static final Random RANDOM = new Random();
   private static Language target;
   private static String targetCode;
   private static boolean filesMissing;
   private static String warned;
   private static String targetDialect;
   private static String ownDialect;
   private static Language english;
   private static final Object SWAP = new Object();
   private static Language real;
   private static Language own;
   private static String ownCode;

   private Words() {
   }

   public static Languages.Lang learning() {
      return Languages.of(ChallengeSession.language);
   }

   public static List<String> files(Languages.Lang l) {
      List<String> region = Languages.DIALECTS.get(l.code());
      String chosen = Config.get().dialects.get(l.code());
      if (region != null && chosen != null && region.contains(chosen) && !l.mcFiles().contains(chosen)) {
         List<String> out = new ArrayList<>(l.mcFiles());
         out.add(chosen);
         return out;
      } else {
         return l.mcFiles();
      }
   }

   private static String dialect(Languages.Lang l) {
      return Config.get().dialects.get(l.code());
   }

   private static boolean loadedFor(Languages.Lang l, String code, String region) {
      return l.code().equals(code) && Objects.equals(dialect(l), region);
   }

   public static void preload() {
      Language t = target();
      Languages.Lang l = learning();
      Speakit.LOGGER
         .info(
            "Learning {} (files {}, missing: {}): stone = '{}', item name = '{}'",
            new Object[]{l.code(), l.mcFiles(), filesMissing, t.getOrDefault("block.minecraft.stone"), inTarget(Items.STONE)}
         );
      if (filesMissing && !l.code().equals(warned)) {
         warned = l.code();
         SpeakitClient.message(
            Component.translatable("speakit.chat.lang_files_missing", new Object[]{Component.translatable("speakit.lang." + l.code())}), false
         );
      }

      if (learning().code().equals("ja")) {
         Japanese.prepare();
      }

      Config cfg = Config.get();
      if (cfg.ttsEngine.equals("piper")) {
         if (Piper.allowed()) {
            Piper.startDownload(l.code());
         } else {
            cfg.ttsEngine = "system";
            Config.save(cfg);
         }
      }
   }

   public static void forget() {
      Teacher.forget();
      DownloadAsk.reset();
      Japanese.forgetFixes();
      target = null;
      targetCode = null;
      own = null;
      ownCode = null;
      english = null;
   }

   private static Language target() {
      Languages.Lang l = learning();
      if (target == null || !loadedFor(l, targetCode, targetDialect)) {
         List<String> files = new ArrayList<>(List.of("en_us"));

         for (String f : files(l)) {
            if (!files.contains(f)) {
               files.add(f);
            }
         }

         ResourceManager resources = Minecraft.getInstance().getResourceManager();
         target = ClientLanguage.loadFrom(resources, files, false);
         targetCode = l.code();
         targetDialect = dialect(l);
         filesMissing = !l.english() && l.mcFiles().stream().noneMatch(fx -> resources.getResource(Compat.mc("lang/" + fx + ".json")).isPresent());
      }

      return target;
   }

   public static boolean untranslated(String itemId) {
      Languages.Lang l = learning();
      Item item = ChallengeManager.item(itemId);
      if (!l.english() && item != null) {
         if (english == null) {
            english = ClientLanguage.loadFrom(Minecraft.getInstance().getResourceManager(), List.of("en_us"), false);
         }

         Component name = new ItemStack(item).getHoverName();
         String en = plainKey(name) != null ? in(english, name) : english.getOrDefault(item.getDescriptionId(), null);
         return en != null && en.equals(inTarget(item)) && !itemId.startsWith("minecraft:");
      } else {
         return false;
      }
   }

   public static String inTarget(Item item) {
      Component name = new ItemStack(item).getHoverName();
      if (name.getContents() instanceof TranslatableContents) {
         return inTarget(name);
      } else {
         String v = target().getOrDefault(item.getDescriptionId(), null);
         return v != null ? clean(noPlaceholders(v)) : inTarget(name);
      }
   }

   static String noPlaceholders(String s) {
      return s.replaceAll("%(\\d+\\$)?[sd]", "").replaceAll("\\s{2,}", " ").trim();
   }

   private static String plainKey(Component c) {
      return c.getSiblings().isEmpty() && c.getContents() instanceof TranslatableContents t && t.getArgs().length == 0 ? t.getKey() : null;
   }

   public static String inTarget(Component c) {
      return in(target(), c);
   }

   private static String in(Language lang, Component c) {
      if (c.getSiblings().isEmpty() && c.getContents() instanceof TranslatableContents t && t.getArgs().length == 0) {
         return clean(noPlaceholders(lang.getOrDefault(t.getKey())));
      } else if (!Minecraft.getInstance().isSameThread()) {
         return null;
      } else {
         synchronized (SWAP) {
            Language previous = Language.getInstance();
            if (previous != target && previous != english && previous != lang) {
               real = previous;
            } else {
               previous = real != null ? real : previous;
            }

            Language.inject(lang);

            String var4;
            try {
               var4 = clean(noPlaceholders(c.getString()));
            } finally {
               Language.inject(previous);
            }

            return var4;
         }
      }
   }

   static String targetText(String key) {
      String v = target().getOrDefault(key, null);
      return v == null ? null : clean(noPlaceholders(v));
   }

   public static String local(Component c) {
      Language own = Immersion.base();
      if (own == null) {
         return noPlaceholders(c.getString());
      } else {
         String s = in(own, c);
         return s == null ? noPlaceholders(c.getString()) : s;
      }
   }

   public static boolean gameIsTarget() {
      String game = Minecraft.getInstance().getLanguageManager().getSelected();
      List<String> files = files(learning());
      return files.contains(game) || learning().english() && game.startsWith("en_");
   }

   public static Words.Prompt word(String itemId) {
      Item item = ChallengeManager.item(itemId);
      if (item == null) {
         return new Words.Prompt(itemId, itemId, ItemStack.EMPTY);
      } else {
         ItemStack stack = new ItemStack(item);
         Component name = stack.getHoverName();
         return new Words.Prompt(inTarget(item), local(name), stack);
      }
   }

   public static String voiceSample() {
      return word("minecraft:apple").target();
   }

   public static List<String> otherWords(String exceptItemId, int count) {
      List<Item> items = new ArrayList<>();

      for (Item item : BuiltInRegistries.ITEM) {
         items.add(item);
      }

      Collections.shuffle(items, RANDOM);
      List<String> out = new ArrayList<>();

      for (Item item : items) {
         if (out.size() >= count) {
            break;
         }

         String id = ChallengeManager.itemId(item);
         if (!id.equals(exceptItemId) && !id.equals("minecraft:air")) {
            out.add(inTarget(item));
         }
      }

      return out;
   }

   static List<String> similarWords(String itemId, int count) {
      int group = DictionaryScreen.groupOf(itemId);
      List<String> learned = new ArrayList<>(ChallengeSession.words);
      Collections.shuffle(learned, RANDOM);
      List<Item> others = new ArrayList<>();

      for (Item item : BuiltInRegistries.ITEM) {
         others.add(item);
      }

      Collections.shuffle(others, RANDOM);
      List<String> ids = new ArrayList<>(learned);

      for (Item item : others) {
         ids.add(ChallengeManager.itemId(item));
      }

      List<String> out = new ArrayList<>();
      Set<String> seen = new HashSet<>();

      for (String id : ids) {
         if (out.size() >= count) {
            break;
         }

         if (!id.equals(itemId) && !id.equals("minecraft:air") && seen.add(id) && !untranslated(id) && DictionaryScreen.groupOf(id) == group) {
            Item item = ChallengeManager.item(id);
            if (item != null) {
               out.add(inTarget(item));
            }
         }
      }

      return out;
   }

   public static List<String> otherSentences(String except) {
      List<String> out = new ArrayList<>();
      Language t = target();

      for (String stem : new String[]{"sleep", "fish", "breed", "trade", "enchant", "nether", "end", "overworld", "hurt", "rain", "night", "day"}) {
         for (int i = 0; t.has("speakit.s." + stem + "." + i); i++) {
            String s = t.getOrDefault("speakit.s." + stem + "." + i, "");
            if (!s.equals(except)) {
               out.add(s);
            }
         }
      }

      return out;
   }

   public static String clean(String s) {
      if (s != null && !s.isEmpty()) {
         StringBuilder b = new StringBuilder(s.length());
         int i = 0;

         while (i < s.length()) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == 167) {
               if (i < s.length()) {
                  i += Character.charCount(s.codePointAt(i));
               }
            } else {
               int type = Character.getType(cp);
               if (type != 18 && type != 15 && type != 0) {
                  b.appendCodePoint(cp);
               }
            }
         }

         String out = b.toString().replaceAll("[(\\[{]\\s*[)\\]}]", "").replaceAll("\\s{2,}", " ").trim();
         return KoreanParticles.resolve(out.isEmpty() ? s : out);
      } else {
         return s;
      }
   }

   public static String reading(String text) {
      String r = Romanizer.of(text, learning().code());
      return r == null ? "" : r;
   }

   public static boolean quizKind(String kind) {
      return kind.equals("quiz");
   }

   public static List<String> quizOptions(Packets.Challenge c, Words.Prompt p) {
      List<String> pool = new ArrayList<>();
      if (c.kind().equals("sentence")) {
         if (!p.template().isEmpty()) {
            String except = c.arg().startsWith("item:") ? c.arg().substring(5) : "";

            for (String name : otherWords(except, 12)) {
               pool.add(KoreanParticles.resolve(String.format(Locale.ROOT, p.template(), learning().english() ? withArticle(name) : name)));
            }
         } else {
            for (String s : otherSentences(p.target())) {
               if (!s.contains("%")) {
                  pool.add(s);
               }
            }
         }
      } else {
         pool.addAll(alternatives(c, p.target()));
      }

      Collections.shuffle(pool, RANDOM);
      if (itemKind(c.kind())) {
         pool.addAll(0, similarWords(c.subject(), 6));
      }

      List<String> out = new ArrayList<>();
      out.add(p.target());

      for (String sx : pool) {
         if (out.size() >= 4) {
            break;
         }

         if (sx != null && !sx.isBlank() && out.stream().noneMatch(o -> o.equalsIgnoreCase(sx))) {
            out.add(sx);
         }
      }

      if (out.size() < 4) {
         return null;
      } else {
         Collections.shuffle(out, RANDOM);
         return out;
      }
   }

   public static Words.Prompt prompt(Packets.Challenge c) {
      String var1 = c.kind();

      return switch (var1) {
         case "sentence" -> sentence(c.subject(), c.arg());
         case "number" -> number(c.subject(), c.arg());
         case "color" -> color(c.subject(), c.arg());
         case "biome" -> biome(c.subject());
         case "mob" -> mob(c.subject(), c.arg());
         default -> word(c.subject());
      };
   }

   public static boolean itemKind(String kind) {
      return switch (kind) {
         case "word", "review", "practice", "race", "quiz", "block", "trade" -> true;
         default -> false;
      };
   }

   public static List<String> alternatives(Packets.Challenge c, String target) {
      Language t = target();
      List<String> out = new ArrayList<>();
      String var4 = c.kind();
      switch (var4) {
         case "sentence":
            return otherSentences(target);
         case "mob":
            return otherCreatures(c.subject(), 40);
         case "number":
            for (int n = 1; n <= 12; n++) {
               String w = t.getOrDefault("speakit.n." + n, "");
               if (!w.isEmpty() && !w.equals(target)) {
                  out.add(w);
               }
            }
            break;
         case "color":
            for (String col : new String[]{
               "white",
               "orange",
               "magenta",
               "light_blue",
               "yellow",
               "lime",
               "pink",
               "gray",
               "light_gray",
               "cyan",
               "purple",
               "blue",
               "brown",
               "green",
               "red",
               "black"
            }) {
               String w = t.getOrDefault("color.minecraft." + col, "");
               if (!w.isEmpty() && !w.equals(target)) {
                  out.add(w);
               }
            }
            break;
         default:
            return otherWords(c.subject(), 40);
      }

      return out;
   }

   public static Words.Prompt number(String n, String arg) {
      ItemStack icon = ItemStack.EMPTY;
      String local = n;
      Item item = arg.startsWith("item:") ? ChallengeManager.item(arg.substring(5)) : null;
      if (item != null) {
         icon = new ItemStack(item, Math.max(1, Math.min(64, parse(n))));
         local = n + " × " + local(new ItemStack(item).getHoverName());
      }

      return new Words.Prompt(target().getOrDefault("speakit.n." + n, n), local, icon);
   }

   public static Words.Prompt color(String color, String arg) {
      ItemStack icon = ItemStack.EMPTY;
      Item item = arg.startsWith("item:") ? ChallengeManager.item(arg.substring(5)) : null;
      if (item != null) {
         icon = new ItemStack(item);
      }

      Component name = Component.translatable("color.minecraft." + color);
      return new Words.Prompt(inTarget(name), local(name), icon);
   }

   public static Words.Prompt mob(String key, String type) {
      Component name = Component.translatable(key);
      Item icon = null;
      ResourceLocation id = ResourceLocation.tryParse(type);
      if (id != null) {
         icon = ChallengeManager.item(id.getNamespace() + ":" + id.getPath() + "_spawn_egg");
         if (icon == null && key.contains(".species.")) {
            icon = ChallengeManager.item(id.getNamespace() + ":poke_ball");
         }
      }

      return new Words.Prompt(inTarget(name), local(name), new ItemStack(icon == null ? Items.NAME_TAG : icon));
   }

   public static boolean untranslatedKey(String key) {
      Languages.Lang l = learning();
      if (!l.english() && !key.startsWith("entity.minecraft.")) {
         String t = target().getOrDefault(key, key);
         if (t.equals(key)) {
            return true;
         } else {
            if (english == null) {
               english = ClientLanguage.loadFrom(Minecraft.getInstance().getResourceManager(), List.of("en_us"), false);
            }

            return t.equals(english.getOrDefault(key, key));
         }
      } else {
         return false;
      }
   }

   private static List<String> otherCreatures(String exceptKey, int count) {
      List<EntityType<?>> types = new ArrayList<>();

      for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
         if (type.getCategory() != MobCategory.MISC) {
            types.add(type);
         }
      }

      Collections.shuffle(types, RANDOM);
      List<String> out = new ArrayList<>();

      for (EntityType<?> typex : types) {
         if (out.size() >= count) {
            break;
         }

         if (!typex.getDescriptionId().equals(exceptKey)) {
            out.add(inTarget(typex.getDescription()));
         }
      }

      return out;
   }

   public static Words.Prompt biome(String id) {
      ResourceLocation key = ResourceLocation.tryParse(id);
      String lang = key == null ? id : "biome." + key.getNamespace() + "." + key.getPath();
      Component name = Component.translatable(lang);
      return new Words.Prompt(inTarget(name), local(name), new ItemStack(Items.FILLED_MAP));
   }

   private static int parse(String n) {
      try {
         return Integer.parseInt(n);
      } catch (NumberFormatException var2) {
         return 1;
      }
   }

   public static boolean hasSentence(String stem, String arg) {
      return !variants(own(), stem, arg).isEmpty();
   }

   public static String ownText(String key) {
      Language l = own();
      return l.has(key) ? l.getOrDefault(key, key) : null;
   }

   private static Language own() {
      Languages.Lang l = learning();
      if (own == null || !loadedFor(l, ownCode, ownDialect)) {
         own = ClientLanguage.loadFrom(Minecraft.getInstance().getResourceManager(), files(l), false);
         ownCode = l.code();
         ownDialect = dialect(l);
      }

      return own;
   }

   private static List<String> variants(Language t, String stem, String arg) {
      String base = "speakit.s." + stem + ".";
      boolean named = arg != null && !arg.isEmpty();
      List<String> keys = new ArrayList<>();

      for (int i = 0; t.has(base + i); i++) {
         if (named || !t.getOrDefault(base + i, "").contains("%")) {
            keys.add(base + i);
         }
      }

      return keys;
   }

   public static Words.Prompt sentence(String stem, String arg) {
      Language t = target();
      List<String> keys = variants(own(), stem, arg);
      if (keys.isEmpty()) {
         keys = variants(t, stem, arg);
      }

      String key = keys.isEmpty() ? "speakit.s." + stem + ".0" : keys.get(RANDOM.nextInt(keys.size()));
      Component thing = null;
      Item thingItem = null;
      ItemStack icon = ItemStack.EMPTY;
      if (arg.startsWith("item:")) {
         Item item = ChallengeManager.item(arg.substring(5));
         if (item != null) {
            icon = new ItemStack(item);
            thing = icon.getHoverName();
            thingItem = item;
         }
      } else if (arg.startsWith("entity:")) {
         ResourceLocation id = ResourceLocation.tryParse(arg.substring(7));
         if (id != null) {
            EntityType<?> type = (EntityType<?>)BuiltInRegistries.ENTITY_TYPE.get(id);
            thing = type.getDescription();
         }
      }

      String focus = "";
      String template = "";
      String said;
      String local;
      if (thing != null) {
         String name = thingItem != null ? inTarget(thingItem) : inTarget(thing);
         focus = learning().english() ? withArticle(name) : name;
         template = t.getOrDefault(key, key);
         said = String.format(Locale.ROOT, template, focus);
         local = local(Component.translatable(key, new Object[]{thing}));
      } else {
         said = t.getOrDefault(key, key);
         local = local(Component.translatable(key));
      }

      return new Words.Prompt(said, local, icon, focus, template);
   }

   static String withArticle(String name) {
      String n = name.toLowerCase(Locale.ROOT);
      return n.endsWith("s") && !n.endsWith("ss") ? n : ("aeiou".indexOf(n.isEmpty() ? 120 : n.charAt(0)) >= 0 ? "an " : "a ") + n;
   }

   public static record Prompt(String target, String nativeText, ItemStack icon, String focus, String template) {
      public Prompt(String target, String nativeText, ItemStack icon, String focus, String template) {
         target = Words.clean(target);
         nativeText = Words.clean(nativeText);
         focus = Words.clean(focus);
         this.target = target;
         this.nativeText = nativeText;
         this.icon = icon;
         this.focus = focus;
         this.template = template;
      }

      public Prompt(String target, String nativeText, ItemStack icon) {
         this(target, nativeText, icon, "", "");
      }
   }
}
