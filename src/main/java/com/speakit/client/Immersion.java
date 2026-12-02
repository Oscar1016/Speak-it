package com.speakit.client;

import com.speakit.ChallengeManager;
import com.speakit.Config;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class Immersion extends Language {
   private final Language base;
   private final Map<String, String> names;
   private final String signature;

   private Immersion(Language base, Map<String, String> names, String signature) {
      this.base = base;
      this.names = names;
      this.signature = signature;
   }

   public static Language base() {
      return Language.getInstance() instanceof Immersion i ? i.base : null;
   }

   public static void update() {
      Language now = Language.getInstance();
      Immersion current = now instanceof Immersion i ? i : null;
      if (!ChallengeSession.randomizing()) {
         boolean wanted = Config.get().immersion
            && ChallengeSession.synced
            && !ChallengeSession.askLanguage
            && !ChallengeSession.words.isEmpty()
            && !Words.gameIsTarget();
         if (!wanted) {
            if (current != null) {
               Language.inject(current.base);
            }
         } else {
            String signature = ChallengeSession.language
               + "/"
               + Config.get().dialects.get(ChallengeSession.language)
               + "|"
               + ChallengeSession.words.size()
               + "|"
               + ChallengeSession.words.hashCode();
            if (current == null || !current.signature.equals(signature)) {
               Language base = current != null ? current.base : now;
               Map<String, String> names = new HashMap<>();

               for (String id : List.copyOf(ChallengeSession.words)) {
                  Item item = ChallengeManager.item(id);
                  if (item != null) {
                     ComponentContents learned = new ItemStack(item).getHoverName().getContents();
                     if (learned instanceof TranslatableContents) {
                        TranslatableContents t = (TranslatableContents)learned;
                        if (t.getArgs().length == 0) {
                           String learnedx = Words.targetText(t.getKey());
                           if (learnedx != null && !learnedx.isBlank() && !learnedx.equals(base.getOrDefault(t.getKey(), t.getKey()))) {
                              names.put(t.getKey(), learnedx);
                           }
                        }
                     }
                  }
               }

               Language.inject(new Immersion(base, names, signature));
            }
         }
      }
   }

   public static void off() {
      if (Language.getInstance() instanceof Immersion i) {
         Language.inject(i.base);
      }
   }

   public String getOrDefault(String key, String fallback) {
      String learned = this.names.get(key);
      return learned != null ? learned : this.base.getOrDefault(key, fallback);
   }

   public boolean has(String key) {
      return this.names.containsKey(key) || this.base.has(key);
   }

   public boolean isDefaultRightToLeft() {
      return this.base.isDefaultRightToLeft();
   }

   public FormattedCharSequence getVisualOrder(FormattedText text) {
      return this.base.getVisualOrder(text);
   }
}
