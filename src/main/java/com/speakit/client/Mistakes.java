package com.speakit.client;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.speakit.Speakit;
import com.speakit.platform.Platform;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class Mistakes {
   private static final List<String> ITEM_KINDS = List.of("word", "review", "practice", "quiz", "block", "trade", "race");
   private static final Gson GSON = new Gson();
   private static final Type TYPE = (new TypeToken<Map<String, LinkedHashMap<String, Integer>>>() {
   }).getType();
   private static Map<String, LinkedHashMap<String, Integer>> data;
   private static List<String> sorted;
   private static String sortedFor;

   private Mistakes() {
   }

   private static Path file() {
      return Platform.I.configDir().resolve("speakit").resolve("mistakes.json");
   }

   private static Map<String, LinkedHashMap<String, Integer>> data() {
      if (data == null) {
         data = new LinkedHashMap<>();
         Path f = file();
         if (Files.exists(f)) {
            try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
               Map<String, LinkedHashMap<String, Integer>> read = (Map<String, LinkedHashMap<String, Integer>>)GSON.fromJson(r, TYPE);
               if (read != null) {
                  data = read;
               }
            } catch (RuntimeException | IOException var6) {
               Speakit.LOGGER.warn("Could not read the mistake book: {}", var6.toString());
            }
         }
      }

      return data;
   }

   static void record(String language, String kind, String subject, boolean right) {
      if (ITEM_KINDS.contains(kind) && subject != null && !subject.isEmpty()) {
         LinkedHashMap<String, Integer> book = data().computeIfAbsent(language, k -> new LinkedHashMap<>());
         Integer n = book.get(subject);
         if (right) {
            if (n == null) {
               return;
            }

            if (n <= 1) {
               book.remove(subject);
            } else {
               book.put(subject, Integer.valueOf(n - 1));
            }
         } else {
            book.put(subject, Integer.valueOf(n == null ? 1 : n + 1));
         }

         sorted = null;
         save();
      }
   }

   static List<String> list(String language) {
      if (sorted != null && language.equals(sortedFor)) {
         return sorted;
      } else {
         LinkedHashMap<String, Integer> book = data().get(language);
         List<String> ids = new ArrayList<>((Collection<? extends String>)(book == null ? List.of() : book.keySet()));
         if (book != null) {
            ids.sort((a, b) -> Integer.compare(book.get(b), book.get(a)));
         }

         sorted = List.copyOf(ids);
         sortedFor = language;
         return sorted;
      }
   }

   static int count(String language, String id) {
      LinkedHashMap<String, Integer> book = data().get(language);
      return book == null ? 0 : book.getOrDefault(id, 0);
   }

   private static void save() {
      Path f = file();

      try {
         Files.createDirectories(f.getParent());

         try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
            GSON.toJson(data, TYPE, w);
         }
      } catch (IOException var6) {
         Speakit.LOGGER.warn("Could not write the mistake book: {}", var6.toString());
      }
   }
}
