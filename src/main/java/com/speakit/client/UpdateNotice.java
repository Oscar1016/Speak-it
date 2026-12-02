package com.speakit.client;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

final class UpdateNotice {
   private UpdateNotice() {
   }

   static String version() {
      try (InputStream in = UpdateNotice.class.getResourceAsStream("/assets/speakit/version.txt")) {
         return in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
      } catch (Exception var5) {
         return "";
      }
   }

   static void check() {
      // Update check disabled in custom build
   }
}
