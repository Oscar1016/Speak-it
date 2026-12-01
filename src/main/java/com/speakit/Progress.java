package com.speakit;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

public final class Progress {
   public String language;
   public Map<String, Map<String, Integer>> byLanguage = new LinkedHashMap<>();
   public Map<String, Map<String, Progress.Review>> reviews = new LinkedHashMap<>();
   public Map<String, Integer> words;
   public String name;
   public boolean hideCrown;
   public int level = 2;
   public int streak;
   public long goalDay;
   public int goalWords;
   public int goalExtras;
   public int goalReviews;
   public boolean goalDone;
   public long lastDay;
   public Map<String, Set<String>> biomes = new LinkedHashMap<>();
   public Map<String, Set<String>> mobs = new LinkedHashMap<>();
   public Map<String, Set<String>> banned = new LinkedHashMap<>();
   public int sentences;
   public Progress.Run run = new Progress.Run();
   public int lost;
   public boolean gotDictionary;
   public boolean starterDictionary;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

   public Progress.Run run() {
      if (this.run == null) {
         this.run = new Progress.Run();
      }

      if (this.run.misses == null) {
         this.run.misses = new LinkedHashMap<>();
      }

      return this.run;
   }

   public Map<String, Integer> words() {
      return this.byLanguage.computeIfAbsent(this.language == null ? "en" : this.language, k -> new LinkedHashMap<>());
   }

   public Set<String> biomes() {
      return this.biomes.computeIfAbsent(this.language == null ? "en" : this.language, k -> new LinkedHashSet<>());
   }

   public Set<String> banned() {
      if (this.banned == null) {
         this.banned = new LinkedHashMap<>();
      }

      return this.banned.computeIfAbsent(this.language == null ? "en" : this.language, k -> new LinkedHashSet<>());
   }

   public Set<String> mobs() {
      return this.mobs.computeIfAbsent(this.language == null ? "en" : this.language, k -> new LinkedHashSet<>());
   }

   public int mastered() {
      int n = 0;

      for (Progress.Review r : this.reviews().values()) {
         if (Reviews.mastered(r)) {
            n++;
         }
      }

      return n;
   }

   public Map<String, Progress.Review> reviews() {
      return this.reviews.computeIfAbsent(this.language == null ? "en" : this.language, k -> new LinkedHashMap<>());
   }

   private static Path file(MinecraftServer server, UUID player) {
      return server.getWorldPath(LevelResource.ROOT).resolve("speakit").resolve(player + ".json");
   }

   public static Map<UUID, Progress> all(MinecraftServer server) {
      Map<UUID, Progress> out = new LinkedHashMap<>();
      Path dir = server.getWorldPath(LevelResource.ROOT).resolve("speakit");
      if (!Files.isDirectory(dir)) {
         return out;
      } else {
         try (Stream<Path> files = Files.list(dir)) {
            for (Path f : files.toList()) {
               String n = f.getFileName().toString();
               if (n.endsWith(".json")) {
                  try {
                     UUID id = UUID.fromString(n.substring(0, n.length() - 5));
                     out.put(id, load(server, id));
                  } catch (IllegalArgumentException var9) {
                  }
               }
            }
         } catch (IOException var11) {
            Speakit.LOGGER.warn("Could not list {}: {}", dir, var11.getMessage());
         }

         return out;
      }
   }

   public static Progress load(MinecraftServer server, UUID player) {
      Path f = file(server, player);
      Progress p = null;
      if (Files.exists(f)) {
         try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
            p = (Progress)GSON.fromJson(r, Progress.class);
         } catch (RuntimeException | IOException var9) {
            Speakit.LOGGER.warn("Could not read progress {}: {}", f, var9.getMessage());
         }
      }

      if (p == null) {
         p = new Progress();
         p.level = 1;
      }

      p.level = Math.max(0, Math.min(2, p.level));
      if (p.byLanguage == null) {
         p.byLanguage = new LinkedHashMap<>();
      }

      if (p.biomes == null) {
         p.biomes = new LinkedHashMap<>();
      }

      if (p.mobs == null) {
         p.mobs = new LinkedHashMap<>();
      }

      if (p.reviews == null) {
         p.reviews = new LinkedHashMap<>();
      }

      if (p.words != null) {
         if (!p.words.isEmpty()) {
            p.byLanguage.computeIfAbsent("en", k -> new LinkedHashMap<>()).putAll(p.words);
            if (p.language == null) {
               p.language = "en";
            }
         }

         p.words = null;
      }

      if (p.language != null && !Languages.known(p.language)) {
         p.language = null;
      }

      return p;
   }

   public byte[] packed() {
      try {
         ByteArrayOutputStream out = new ByteArrayOutputStream();

         try (Writer w = new OutputStreamWriter(new GZIPOutputStream(out), StandardCharsets.UTF_8)) {
            GSON.toJson(this, w);
         }

         return out.toByteArray();
      } catch (IOException var7) {
         return new byte[0];
      }
   }

   public static Progress unpack(byte[] data) {
      try {
         Progress var3;
         try (Reader r = new InputStreamReader(new GZIPInputStream(new ByteArrayInputStream(data)), StandardCharsets.UTF_8)) {
            Progress p = (Progress)GSON.fromJson(r, Progress.class);
            var3 = p != null && p.byLanguage != null ? p : null;
         }

         return var3;
      } catch (RuntimeException | IOException var6) {
         return null;
      }
   }

   public int merge(Progress o) {
      int added = 0;

      for (Entry<String, Map<String, Integer>> lang : o.byLanguage.entrySet()) {
         if (lang.getValue() != null && Languages.known(lang.getKey())) {
            Map<String, Integer> mine = this.byLanguage.computeIfAbsent(lang.getKey(), k -> new LinkedHashMap<>());

            for (Entry<String, Integer> w : lang.getValue().entrySet()) {
               if (w.getValue() != null) {
                  if (!mine.containsKey(w.getKey())) {
                     added++;
                  }

                  mine.merge(w.getKey(), Math.max(0, Math.min(100, w.getValue())), Math::max);
               }
            }
         }
      }

      if (o.mobs != null) {
         o.mobs.forEach((k, v) -> {
            if (v != null) {
               this.mobs.computeIfAbsent(k, x -> new LinkedHashSet<>()).addAll(v);
            }
         });
      }

      if (o.biomes != null) {
         o.biomes.forEach((k, v) -> {
            if (v != null) {
               this.biomes.computeIfAbsent(k, x -> new LinkedHashSet<>()).addAll(v);
            }
         });
      }

      if (o.reviews != null) {
         o.reviews.forEach((k, v) -> {
            if (v != null) {
               Map<String, Progress.Review> minex = this.reviews.computeIfAbsent(k, x -> new LinkedHashMap<>());
               v.forEach(minex::putIfAbsent);
            }
         });
      }

      this.sentences = Math.max(this.sentences, o.sentences);
      if (this.language == null && o.language != null && Languages.known(o.language)) {
         this.language = o.language;
      }

      return added;
   }

   public void save(MinecraftServer server, UUID player) {
      Path f = file(server, player);

      try {
         Files.createDirectories(f.getParent());

         try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
            GSON.toJson(this, w);
         }
      } catch (IOException var9) {
         Speakit.LOGGER.warn("Could not save progress {}: {}", f, var9.getMessage());
      }
   }

   public static final class Review {
      public int step;
      public long due;
   }

   public static final class Run {
      public long started;
      public int playTicks;
      public int deaths;
      public int lost;
      public int dragonKills;
      public int asked;
      public int right;
      public int missed;
      public Map<String, Integer> misses = new LinkedHashMap<>();
   }
}
