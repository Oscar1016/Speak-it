package com.speakit.client;

import com.speakit.Packets;
import com.speakit.Speakit;
import com.speakit.platform.ClientPlatform;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.Locale;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import net.minecraft.network.chat.Component;
import org.lwjgl.PointerBuffer;

public final class ProgressFiles {
   private static final int MAX_UPLOAD = 30000;

   private ProgressFiles() {
   }

   private static Path folder() {
      return Path.of("config", "speakit", "export");
   }

   public static void save() {
      ClientPlatform.I.sendToServer(new Packets.ProgressRequest(false, new byte[0]));
   }

   public static void load() {
      String chosen = null;
      boolean picker = false;

      try {
         Files.createDirectories(folder());
         Class<?> tinyfd = Class.forName("org.lwjgl.util.tinyfd.TinyFileDialogs");
         Method open = tinyfd.getMethod("tinyfd_openFileDialog", CharSequence.class, CharSequence.class, PointerBuffer.class, CharSequence.class, boolean.class);
         picker = true;
         chosen = (String)open.invoke(
            null, Component.translatable("speakit.settings.load_progress").getString(), folder().toAbsolutePath() + File.separator, null, null, false
         );
      } catch (Throwable var11) {
         Speakit.LOGGER.info("No file picker, loading from the import folder: {}", var11.toString());
      }

      if (!picker || chosen != null) {
         if (!picker) {
            Path in = Path.of("config", "speakit", "import");

            try {
               Files.createDirectories(in);

               try (Stream<Path> files = Files.list(in)) {
                  chosen = files.filter(f -> f.toString().endsWith(".json"))
                     .max(Comparator.comparingLong(f -> f.toFile().lastModified()))
                     .map(Path::toString)
                     .orElse(null);
               }
            } catch (Exception var13) {
               Speakit.LOGGER.warn("Could not read {}: {}", in, var13.toString());
            }

            if (chosen == null) {
               openFolder(in);
               SpeakitClient.message(Component.translatable("speakit.progress.put_here", new Object[]{in.toAbsolutePath().toString()}), false);
               return;
            }
         }

         try {
            byte[] json = Files.readAllBytes(Path.of(chosen));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            GZIPOutputStream gz = new GZIPOutputStream(out);

            try {
               gz.write(json);
            } catch (Throwable var8) {
               try {
                  gz.close();
               } catch (Throwable var7) {
                  var8.addSuppressed(var7);
               }

               throw var8;
            }

            gz.close();
            byte[] packed = out.toByteArray();
            if (packed.length > 30000) {
               SpeakitClient.message(Component.translatable("speakit.progress.too_big"), false);
               return;
            }

            ClientPlatform.I.sendToServer(new Packets.ProgressRequest(true, packed));
         } catch (Exception var9) {
            Speakit.LOGGER.warn("Could not read {}: {}", chosen, var9.toString());
            SpeakitClient.message(Component.translatable("speakit.progress.bad_file"), false);
         }
      }
   }

   private static void openFolder(Path dir) {
      String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
      String abs = dir.toAbsolutePath().toString();

      try {
         new ProcessBuilder(
               os.contains("win") ? new String[]{"explorer", abs} : (os.contains("mac") ? new String[]{"open", abs} : new String[]{"xdg-open", abs})
            )
            .start();
      } catch (Exception var4) {
         Speakit.LOGGER.info("Could not open {}: {}", abs, var4.toString());
      }
   }

   public static void reply(Packets.ProgressReply r) {
      switch (r.status()) {
         case 0:
            try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(r.data()))) {
               Files.createDirectories(folder());
               Path f = folder().resolve("speakit-progress-" + LocalDate.now() + ".json");
               Files.write(f, in.readAllBytes());
               SpeakitClient.message(Component.translatable("speakit.progress.saved", new Object[]{f.toAbsolutePath().toString()}), false);
            } catch (Exception var6) {
               Speakit.LOGGER.warn("Could not save the progress file: {}", var6.toString());
               SpeakitClient.message(Component.translatable("speakit.progress.bad_file"), false);
            }
            break;
         case 1:
            SpeakitClient.message(Component.translatable("speakit.progress.loaded", new Object[]{new String(r.data(), StandardCharsets.UTF_8)}), false);
            break;
         case 2:
            SpeakitClient.message(Component.translatable("speakit.progress.op_only"), false);
            break;
         default:
            SpeakitClient.message(Component.translatable("speakit.progress.bad_file"), false);
      }
   }
}
