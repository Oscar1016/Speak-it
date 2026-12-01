package com.speakit;

import com.speakit.platform.Platform;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class ChallengeManager {
   private static final Random RANDOM = new Random();
   private static final Map<UUID, ChallengeManager.State> STATES = new HashMap<>();
   private static final ResourceLocation[] CUSTOM_STATS = new ResourceLocation[]{
      Stats.SLEEP_IN_BED, Stats.FISH_CAUGHT, Stats.ANIMALS_BRED, Stats.TRADED_WITH_VILLAGER, Stats.ENCHANT_ITEM
   };
   private static final String[] CUSTOM_STEMS = new String[]{"sleep", "fish", "breed", "trade", "enchant"};
   private static final String[] COLORS = new String[]{
      "light_blue", "light_gray", "white", "orange", "magenta", "yellow", "lime", "pink", "gray", "cyan", "purple", "blue", "brown", "green", "red", "black"
   };
   private static ChallengeManager.Race race;
   private static UUID crownOwner;
   private static UUID crown;
   private static final List<String> PLACES = List.of("nether", "end", "overworld");
   private static final int DRILL_TRIES = 6;
   private static final String[] MOBS = new String[]{"zombie", "skeleton", "spider", "creeper", "husk", "stray"};
   public static final int GOAL_WORDS = 5;
   public static final int GOAL_EXTRAS = 2;
   public static final int GOAL_REVIEWS = 3;
   private static EntityType<?> dragon;
   private static final int EXAM_SIZE = 10;
   private static final long ITEM_COOLDOWN_TICKS = 6000L;
   private static volatile boolean enabled = false;

   private ChallengeManager() {
   }

   public static boolean isEnabled() {
      return enabled;
   }

   public static void setEnabled(MinecraftServer server, boolean on) {
      enabled = on;
      if (server != null) {
         Component notice = Component.literal(on ? "§a[Speakit] Activado" : "§7[Speakit] Desactivado");
         for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ChallengeManager.State s = state(player);
            s.queue.clear();
            s.counts = snapshotCounts(player);
            s.snapshotInit = true;
            if (!on && s.active != null && !s.devActive) {
               Platform.I.sendToPlayer(player, new Packets.Cancel(s.active.id()));
               s.active = null;
            }
            player.sendSystemMessage(notice);
         }
      }
   }

   private static void freshStart(ChallengeManager.State s) {
      s.cleared.clear();
      s.clearedInit = false;
      s.snapshotInit = false;
      s.counts = new HashMap<>();
      s.exam.clear();
      s.examOn = false;
      s.drill = null;
   }

   private static boolean known(ChallengeManager.State s, String id) {
      return Config.get().unlock.equals("permanent") ? s.progress.words().containsKey(id) : s.cleared.contains(id);
   }

   public static void init() {
      Platform p = Platform.I;
      p.onServerTickEnd(ChallengeManager::tick);
      p.onJoin(ChallengeManager::join);
      p.onLeave(player -> {
         leaveRace(player);
         ChallengeManager.State s = STATES.remove(player.getUUID());
         if (s != null) {
            s.progress.save(server(player), player.getUUID());
         }
      });
      p.onServerStopped(server -> {
         enabled = false;
         STATES.clear();
         race = null;
         crown = null;
         crownOwner = null;
      });
      p.onBlockBroken((level, player, pos, state, be) -> {
         if (player instanceof ServerPlayer sp) {
            ChallengeManager.State s = STATES.get(sp.getUUID());
            Item item = state.getBlock().asItem();
            if (s != null && item != Items.AIR && RANDOM.nextInt(4) == 0) {
               boolean broke = Actions.on(s.actions, s.progress.language) && RANDOM.nextBoolean();
               s.pending = new ChallengeManager.Event(broke ? "break" : "mine", "item:" + itemId(item));
            }
         }
      });
      p.onEntityAction(ChallengeManager::creatureLocked);
      p.serverboundPacket(Packets.Result.TYPE, ChallengeManager::result);
      p.serverboundPacket(Packets.Practice.TYPE, (pkt, player) -> practice(player, pkt.unused(), pkt.word()));
      p.serverboundPacket(Packets.ChooseLanguage.TYPE, (pkt, player) -> chooseLanguage(player, pkt.code()));
      p.serverboundPacket(Packets.SetPenalty.TYPE, (pkt, player) -> setRules(player, pkt));
      p.serverboundPacket(Packets.SetRules.TYPE, (pkt, player) -> setMoreRules(player, pkt));
      p.serverboundPacket(Packets.ProgressRequest.TYPE, ChallengeManager::progressFile);
      p.serverboundPacket(Packets.SetPause.TYPE, (pkt, player) -> {
         ChallengeManager.State s = state(player);
         s.paused = pkt.paused();
         if (s.paused && s.active != null && !s.devActive) {
            Platform.I.sendToPlayer(player, new Packets.Cancel(s.active.id()));
            if (s.active.kind().equals("practice")) {
               if (s.examOn) {
                  s.exam.addFirst(s.active.subject());
               }

               if (s.active.subject().equals(s.drill)) {
                  s.drillAt = (long)server(player).getTickCount();
               }
            }

            s.active = null;
            s.queue.clear();
         }
      });
      p.serverboundPacket(Packets.SetCrown.TYPE, (pkt, player) -> {
         ChallengeManager.State s = state(player);
         boolean changed = false;
         if (s.progress.hideCrown == pkt.wear()) {
            s.progress.hideCrown = !pkt.wear();
            changed = true;
         }

         if (pkt.level() >= 0 && pkt.level() <= 2 && pkt.level() != s.progress.level) {
            s.progress.level = pkt.level();
            changed = true;
            sync(player);
         }

         if (changed) {
            s.progress.save(server(player), player.getUUID());
         }

         updateCrown(server(player));
      });
   }

   private static void setRules(ServerPlayer player, Packets.SetPenalty rules) {
      if (List.of(Config.PENALTIES).contains(rules.penalty())) {
         Config c = Config.get();
         int strikes = Math.max(0, Math.min(10, rules.strikes()));
         if (!c.penalty.equals(rules.penalty()) || c.rewards != rules.rewards() || c.strikes != strikes) {
            if (!isOp(player)) {
               player.sendSystemMessage(Component.translatable("speakit.chat.penalty_denied"));
            } else {
               c.penalty = rules.penalty();
               c.rewards = rules.rewards();
               c.strikes = strikes;
               Config.save(c);
            }
         }
      }
   }

   private static void setMoreRules(ServerPlayer player, Packets.SetRules rules) {
      if (List.of(Config.EXTRA_PENALTIES).contains(rules.extraPenalty()) && List.of(Config.REPEATS).contains(rules.repeat())) {
         Config c = Config.get();
         int seconds = rules.wordSeconds() == 0 ? 0 : Math.max(4, Math.min(60, rules.wordSeconds()));
         int look = Math.max(0, Math.min(100, rules.lookChance()));
         if (c.wordSeconds != seconds
            || !c.extraPenalty.equals(rules.extraPenalty())
            || !c.repeat.equals(rules.repeat())
            || c.lookChance != look
            || c.reviews != rules.reviews()
            || c.trades != rules.trades()
            || c.creatureLock != rules.creatureLock()) {
            if (!isOp(player)) {
               player.sendSystemMessage(Component.translatable("speakit.chat.penalty_denied"));
            } else {
               if (c.wordSeconds != seconds) {
                  c.wordSeconds = seconds;
                  c.sentenceSeconds = seconds == 0 ? 0 : Math.max(5, Math.min(90, Math.round((float)(seconds * 4) / 3.0F)));
               }

               c.extraPenalty = rules.extraPenalty();
               c.repeat = rules.repeat();
               c.lookChance = look;
               c.reviews = rules.reviews();
               c.trades = rules.trades();
               c.creatureLock = rules.creatureLock();
               Config.save(c);
            }
         }
      }
   }

   public static int devMode(ServerPlayer player) {
      ChallengeManager.State s = state(player);
      if (s.progress.language == null) {
         return 0;
      } else {
         s.dev.clear();
         s.dev.add(new ChallengeManager.Event("word", "minecraft:stick", ""));
         s.dev.add(new ChallengeManager.Event("word", "minecraft:light_blue_glazed_terracotta", ""));
         s.dev.add(new ChallengeManager.Event("review", "minecraft:diamond_pickaxe", ""));
         s.dev.add(new ChallengeManager.Event("practice", "minecraft:oak_log", ""));
         s.dev.add(new ChallengeManager.Event("quiz", "minecraft:wheat_seeds", ""));
         s.dev.add(new ChallengeManager.Event("quiz", "minecraft:polished_blackstone_brick_stairs", ""));
         s.dev.add(new ChallengeManager.Event("block", "minecraft:chiseled_polished_blackstone", ""));
         s.dev.add(new ChallengeManager.Event("sentence", "craft", "item:minecraft:crafting_table"));
         s.dev.add(new ChallengeManager.Event("sentence", "kill", "entity:minecraft:zombie_villager"));
         s.dev.add(new ChallengeManager.Event("sentence", "nether", ""));
         s.dev.add(new ChallengeManager.Event("number", "7", "item:minecraft:arrow"));
         s.dev.add(new ChallengeManager.Event("color", "light_blue", "item:minecraft:light_blue_wool"));
         s.dev.add(new ChallengeManager.Event("biome", "minecraft:old_growth_spruce_taiga", ""));
         s.dev.add(new ChallengeManager.Event("mob", "entity.minecraft.zombie_villager", "minecraft:zombie_villager"));
         s.dev.add(new ChallengeManager.Event("race", "minecraft:enchanted_golden_apple", ""));
         s.devTotal = s.dev.size();
         if (s.active != null) {
            Platform.I.sendToPlayer(player, new Packets.Cancel(s.active.id()));
            s.active = null;
         }

         return s.devTotal;
      }
   }

   public static int ask(ServerPlayer player, String stem, String itemId) {
      ChallengeManager.State s = state(player);
      if (s.progress.language == null || s.paused || player.isSpectator() || !Platform.I.canSendTo(player, Packets.Challenge.TYPE)) {
         return -1;
      } else if ((s.actions.features & 1) == 0) {
         return -2;
      } else {
         String arg = "";
         if (itemId != null && !itemId.isBlank()) {
            Item item = item(itemId.trim());
            if (item == null) {
               return -3;
            }

            arg = "item:" + itemId(item);
         }

         if (s.active == null && !s.devActive && s.dev.isEmpty()) {
            long now = (long)server(player).getTickCount();
            s.lastSentence = now;
            start(player, s, now, "sentence", stem, arg, Config.get().sentenceSeconds);
            return 1;
         } else {
            return 0;
         }
      }
   }

   public static boolean isOp(ServerPlayer player) {
      MinecraftServer server = server(player);
      return !server.isDedicatedServer() && server.getPlayerList().getPlayerCount() == 1 ? true : player.hasPermissions(2);
   }

   private static void chooseLanguage(ServerPlayer player, String code) {
      if (Languages.known(code)) {
         ChallengeManager.State s = state(player);
         s.progress.language = code;
         freshStart(s);
         s.queue.clear();
         s.cooldown.clear();
         s.active = null;
         s.grace.clear();
         Inventory inv = player.getInventory();

         for (int i = 0; i < inv.getContainerSize(); i++) {
            if (!inv.getItem(i).isEmpty()) {
               s.grace.add(itemId(inv.getItem(i).getItem()));
            }
         }

         s.progress.save(server(player), player.getUUID());
         sync(player);
      }
   }

   private static MinecraftServer server(ServerPlayer player) {
      return player.server;
   }

   private static ChallengeManager.State state(ServerPlayer player) {
      return STATES.computeIfAbsent(player.getUUID(), u -> {
         ChallengeManager.State s = new ChallengeManager.State();
         s.progress = Progress.load(server(player), u);
         return s;
      });
   }

   private static void respawnDictionary(ServerPlayer player, ChallengeManager.State s) {
      int deaths = player.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS));
      if (s.deaths < 0) {
         s.deaths = deaths;
      } else if (deaths > s.deaths && player.isAlive()) {
         s.deaths = deaths;
         if (Config.get().dictionaryOnRespawn && Speakit.DICTIONARY != null && count(player, Speakit.DICTIONARY) == 0) {
            s.progress.starterDictionary = true;
            ItemStack book = new ItemStack(Speakit.DICTIONARY);
            if (!player.getInventory().add(book)) {
               drop(player, book);
            }
         }
      }
   }

   private static void join(ServerPlayer player) {
      ChallengeManager.State s = state(player);
      Platform.I.sendToPlayer(player, new Packets.Cancel(-2030));
      s.progress.name = player.getName().getString();
      s.lastReview = (long)server(player).getTickCount() - (long)Config.get().reviewCooldown * 20L + 1200L;
      s.counts = snapshotCounts(player);
      s.snapshotInit = true;
      s.queue.clear();

      if (s.progress.language == null) {
         List<Languages.Lang> all = Languages.ALL;
         s.progress.language = all.get(RANDOM.nextInt(all.size())).code();
         s.progress.save(server(player), player.getUUID());
      }

      sync(player);
      checkAdvancements(player, s.progress);
      if (Platform.I.canSendTo(player, Packets.Crown.TYPE)) {
         Platform.I.sendToPlayer(player, new Packets.Crown(crown == null ? "" : crown.toString()));
      }
   }

   public static void sync(ServerPlayer player) {
      if (Platform.I.canSendTo(player, Packets.Sync.TYPE)) {
         Progress pr = state(player).progress;
         List<String> w = new ArrayList<>(pr.words().keySet());
         List<Integer> sc = new ArrayList<>(pr.words().values());
         List<Long> due = new ArrayList<>(w.size());
         List<Integer> steps = new ArrayList<>(w.size());

         for (String id : w) {
            Progress.Review r = pr.reviews().get(id);
            due.add(r == null ? 0L : (Reviews.mastered(r) ? -1L : r.due));
            steps.add(r == null ? 0 : r.step);
         }

         Platform.I
            .sendToPlayer(
               player,
               new Packets.Sync(
                  pr.language == null ? "" : pr.language, w, sc, due, steps, pr.sentences, pr.lost, streak(pr), pr.level, new ArrayList<>(pr.mobs()), goals(pr)
               )
            );
      }
   }

   private static void tick(MinecraftServer server) {
      long now = (long)server.getTickCount();
      if (now % 5L == 0L) {
         if (now % 100L == 0L) {
            updateCrown(server);
         }

         for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (Platform.I.canSendTo(player, Packets.Challenge.TYPE) && !player.isSpectator()) {
               ChallengeManager.State s = state(player);
               if (s.progress.language != null) {
                  if (!enabled && !s.devActive && s.dev.isEmpty()) {
                     s.counts = snapshotCounts(player);
                     s.snapshotInit = true;
                     s.queue.clear();
                     continue;
                  }

                  if (!s.paused || s.devActive || !s.dev.isEmpty()) {
                     if (!s.devActive && s.dev.isEmpty()) {
                        if (s.drill != null && s.active == null && now >= s.drillAt) {
                           start(player, s, now, "practice", s.drill, "", Config.get().wordSeconds);
                        }

                        scanInventory(player, s, now);
                        if (s.active != null) {
                           if (now > s.deadline) {
                              finish(player, s, 0, "");
                           }
                        } else if (!s.queue.isEmpty()) {
                           String id = s.queue.poll();
                           Item item = item(id);
                           Long until = s.cooldown.get(id);
                           if (item != null && id.startsWith("minecraft:") && count(player, item) > 0 && (until == null || until <= now)) {
                              s.cooldown.put(id, now + ITEM_COOLDOWN_TICKS);
                              start(player, s, now, "word", id, "", Config.get().wordSeconds);
                           }
                        }
                     } else if (s.active != null) {
                        if (now > s.deadline) {
                           finish(player, s, 0, "");
                        }
                     } else if (!s.dev.isEmpty()) {
                        ChallengeManager.Event e = s.dev.poll();
                        s.devActive = true;
                        player.sendSystemMessage(
                           Component.literal(
                                 "[Speakit dev] "
                                    + (s.devTotal - s.dev.size())
                                    + "/"
                                    + s.devTotal
                                    + "  "
                                    + e.kind()
                                    + "  "
                                    + e.subject()
                                    + (e.arg().isEmpty() ? "" : "  " + e.arg())
                              )
                              .withStyle(ChatFormatting.AQUA)
                        );
                        start(player, s, now, e.kind(), e.subject(), e.arg(), 10);
                     } else {
                        s.devActive = false;
                        player.sendSystemMessage(Component.literal("[Speakit dev] done").withStyle(ChatFormatting.AQUA));
                     }
                  }
               }
            }
         }
      }
   }

   private static void trade(ServerPlayer player, ChallengeManager.State s, long now) {
      if (!(player.containerMenu instanceof MerchantMenu)) {
         s.tradeWith = null;
      } else if (s.active == null && s.tradeWith == null && Config.get().trades) {
         AbstractVillager trader = Compat.tradingWith(player);
         if (trader != null) {
            s.tradeWith = trader.getUUID();
            long[] deal = s.tradeDeals.get(trader.getUUID());
            if (deal != null) {
               if (deal[2] <= now) {
                  s.tradeDeals.remove(trader.getUUID());
               } else if (player.containerMenu instanceof MerchantMenu menu && deal[0] < (long)trader.getOffers().size()) {
                  ((MerchantOffer)trader.getOffers().get((int)deal[0])).addToSpecialPriceDiff((int)(-deal[1]));
                  player.sendMerchantOffers(
                     menu.containerId, trader.getOffers(), Compat.traderLevel(trader), trader.getVillagerXp(), trader.showProgressBar(), trader.canRestock()
                  );
               }
            }

            Long until = s.tradeCooldown.get(trader.getUUID());
            if (until == null || until <= now) {
               MerchantOffers offers = trader.getOffers();
               List<Integer> choices = new ArrayList<>();

               for (int i = 0; i < offers.size(); i++) {
                  MerchantOffer offer = (MerchantOffer)offers.get(i);
                  if (!offer.isOutOfStock() && !offer.getResult().isEmpty() && offer.getBaseCostA().getCount() > 1) {
                     choices.add(i);
                  }
               }

               if (!choices.isEmpty()) {
                  int pick = choices.get(RANDOM.nextInt(choices.size()));
                  s.tradeOffer = pick;
                  s.tradeCooldown.put(trader.getUUID(), now + 6000L);
                  start(
                     player,
                     s,
                     now,
                     "trade",
                     itemId(((MerchantOffer)offers.get(pick)).getResult().getItem()),
                     String.valueOf(pick),
                     Config.get().wordSeconds == 0 ? 20 : Config.get().wordSeconds + 4
                  );
               }
            }
         }
      }
   }

   private static void tradeDiscount(ServerPlayer player, ChallengeManager.State s, Packets.Challenge c) {
      AbstractVillager trader = Compat.tradingWith(player);
      if (trader != null && trader.getUUID().equals(s.tradeWith) && player.containerMenu instanceof MerchantMenu menu) {
         int index;
         try {
            index = Integer.parseInt(c.arg());
         } catch (NumberFormatException var10) {
            return;
         }

         MerchantOffers offers = trader.getOffers();
         if (index >= 0 && index < offers.size()) {
            MerchantOffer offer = (MerchantOffer)offers.get(index);
            int cost = offer.getBaseCostA().getCount();
            int off = Math.min(cost - 1, Math.max(1, Math.round((float)cost * 0.3F)));
            offer.addToSpecialPriceDiff(-off);
            s.tradeDeals.put(trader.getUUID(), new long[]{(long)index, (long)off, (long)((ServerLevel)player.level()).getServer().getTickCount() + 24000L});
            player.sendMerchantOffers(
               menu.containerId, offers, Compat.traderLevel(trader), trader.getVillagerXp(), trader.showProgressBar(), trader.canRestock()
            );
            player.sendSystemMessage(
               Component.translatable(
                     "speakit.chat.trade_discount", new Object[]{offer.getResult().getHoverName(), off, offer.getBaseCostA().getHoverName()}
                  )
                  .withStyle(ChatFormatting.GREEN)
            );
         }
      }
   }

   private static List<String> learnedCarried(ServerPlayer player, ChallengeManager.State s) {
      Inventory inv = player.getInventory();
      LinkedHashSet<String> out = new LinkedHashSet<>();

      for (int i = 0; i < inv.getContainerSize(); i++) {
         ItemStack st = inv.getItem(i);
         if (!st.isEmpty()) {
            String id = itemId(st.getItem());
            if (s.progress.words().containsKey(id)) {
               out.add(id);
            }
         }
      }

      return new ArrayList<>(out);
   }

   private static ChallengeManager.Event lookedAtBlock(ServerPlayer player, ChallengeManager.State s, long now) {
      Vec3 eye = player.getEyePosition();
      Vec3 end = eye.add(player.getLookAngle().scale(5.0));
      BlockHitResult hit = player.level().clip(new ClipContext(eye, end, Block.OUTLINE, Fluid.NONE, player));
      if (hit.getType() != Type.BLOCK) {
         return null;
      } else {
         Item item = player.level().getBlockState(hit.getBlockPos()).getBlock().asItem();
         if (item == Items.AIR) {
            return null;
         } else {
            String id = itemId(item);
            Long until = s.cooldown.get(id);
            return !s.progress.words().containsKey(id) && !s.queue.contains(id) && !Config.get().exempt.contains(id) && (until == null || until <= now)
               ? new ChallengeManager.Event("block", id, "")
               : null;
         }
      }
   }

   private static Map<String, Integer> snapshotCounts(ServerPlayer player) {
      Map<String, Integer> now = new HashMap<>();
      Inventory inv = player.getInventory();

      for (int i = 0; i < inv.getContainerSize(); i++) {
         ItemStack st = inv.getItem(i);
         if (!st.isEmpty()) {
            now.merge(itemId(st.getItem()), st.getCount(), Integer::sum);
         }
      }

      ItemStack carried = player.containerMenu.getCarried();
      if (!carried.isEmpty()) {
         now.merge(itemId(carried.getItem()), carried.getCount(), Integer::sum);
      }

      return now;
   }

   private static void scanInventory(ServerPlayer player, ChallengeManager.State s, long now) {
      Map<String, Integer> nowCounts = snapshotCounts(player);
      if (!s.snapshotInit) {
         s.counts = nowCounts;
         s.snapshotInit = true;
      } else {
         List<String> exempt = Config.get().exempt;

         for (Entry<String, Integer> e : nowCounts.entrySet()) {
            String id = e.getKey();
            int cur = e.getValue();
            int prev = s.counts.getOrDefault(id, 0);
            if (cur > prev && id.startsWith("minecraft:") && !exempt.contains(id) && !s.queue.contains(id) && (s.active == null || !s.active.subject().equals(id))) {
               Long until = s.cooldown.get(id);
               if (until == null || until <= now) {
                  s.queue.add(id);
               }
            }
         }

         s.counts = nowCounts;
      }
   }

   private static void unlockRule(ServerPlayer player, ChallengeManager.State s) {
      String rule = Config.get().unlock;
      if (rule.equals("permanent")) {
         s.clearedInit = false;
      } else {
         Map<String, Integer> now = new HashMap<>();
         Inventory inv = player.getInventory();

         for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty()) {
               now.merge(itemId(st.getItem()), st.getCount(), Integer::sum);
            }
         }

         ItemStack carried = player.containerMenu.getCarried();
         if (!carried.isEmpty()) {
            now.merge(itemId(carried.getItem()), carried.getCount(), Integer::sum);
         }

         if (!s.clearedInit) {
            s.cleared.clear();

            for (String id : now.keySet()) {
               if (s.progress.words().containsKey(id)) {
                  s.cleared.add(id);
               }
            }

            s.clearedInit = true;
         } else if (rule.equals("held")) {
            s.cleared.retainAll(now.keySet());
         } else {
            for (Entry<String, Integer> e : now.entrySet()) {
               if (e.getValue() > s.counts.getOrDefault(e.getKey(), 0) && (s.active == null || !s.active.subject().equals(e.getKey()))) {
                  s.cleared.remove(e.getKey());
               }
            }
         }

         s.counts = now;
      }
   }

   private static ChallengeManager.Event watch(ServerPlayer player, ChallengeManager.State s, long now) {
      List<ChallengeManager.Event> events = new ArrayList<>();
      boolean actions = Actions.on(s.actions, s.progress.language);
      Map<Item, Integer> crafted = new HashMap<>();
      Map<Item, Integer> used = actions ? new HashMap<>() : null;
      Map<Item, Integer> dropped = actions ? new HashMap<>() : null;

      for (Item item : BuiltInRegistries.ITEM) {
         int v = player.getStats().getValue(Stats.ITEM_CRAFTED.get(item));
         if (v > 0) {
            crafted.put(item, v);
         }

         if (actions) {
            int u = player.getStats().getValue(Stats.ITEM_USED.get(item));
            if (u > 0) {
               used.put(item, u);
            }

            int d = player.getStats().getValue(Stats.ITEM_DROPPED.get(item));
            if (d > 0) {
               dropped.put(item, d);
            }
         }
      }

      boolean furnace = player.containerMenu instanceof AbstractFurnaceMenu;
      if (s.crafted != null) {
         for (Entry<Item, Integer> e : crafted.entrySet()) {
            if (e.getValue() > s.crafted.getOrDefault(e.getKey(), 0)) {
               boolean cook = actions && furnace && Actions.cooked(e.getKey());
               events.add(new ChallengeManager.Event(cook ? "cook" : "craft", "item:" + itemId(e.getKey())));
            }
         }
      }

      s.crafted = crafted;
      Map<EntityType<?>, Integer> killed = new HashMap<>();

      for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
         int vx = player.getStats().getValue(Stats.ENTITY_KILLED.get(type));
         if (vx > 0) {
            killed.put(type, vx);
         }
      }

      if (s.killed != null) {
         for (Entry<EntityType<?>, Integer> ex : killed.entrySet()) {
            if (ex.getValue() > s.killed.getOrDefault(ex.getKey(), 0)) {
               events.add(new ChallengeManager.Event("kill", "entity:" + BuiltInRegistries.ENTITY_TYPE.getKey(ex.getKey())));
            }
         }
      }

      s.killed = killed;
      int[] custom = new int[CUSTOM_STATS.length];

      for (int i = 0; i < CUSTOM_STATS.length; i++) {
         custom[i] = player.getStats().getValue(Stats.CUSTOM.get(CUSTOM_STATS[i]));
         if (s.custom != null && custom[i] > s.custom[i]) {
            events.add(new ChallengeManager.Event(CUSTOM_STEMS[i], ""));
         }
      }

      s.custom = custom;
      ResourceKey<Level> dim = player.level().dimension();
      if (s.dimension != null && !dim.equals(s.dimension)) {
         events.add(new ChallengeManager.Event(dim.equals(Level.NETHER) ? "nether" : (dim.equals(Level.END) ? "end" : "overworld"), ""));
      }

      s.dimension = dim;
      boolean hurt = player.getHealth() <= 6.0F;
      if (hurt && !s.hurt) {
         events.add(new ChallengeManager.Event("hurt", ""));
      }

      s.hurt = hurt;
      if (s.pending != null) {
         events.add(s.pending);
         s.pending = null;
      }

      for (String[] a : Actions.look(player, s.actions, actions, used, dropped)) {
         events.add(new ChallengeManager.Event(a[0], a[1]));
      }

      events.removeIf(exx -> exx.kind().equals("sentence") && Actions.isAction(exx.subject()) && (!actions || !Actions.ready(s.actions, exx.subject(), now)));
      if (Config.get().biomes) {
         Optional<ResourceKey<Biome>> key = player.level().getBiome(player.blockPosition()).unwrapKey();
         if (key.isPresent()) {
            String biome = key.get().location().toString();
            if (biome.startsWith("minecraft:") && !s.progress.biomes().contains(biome)) {
               events.add(new ChallengeManager.Event("biome", biome, ""));
            }
         }
      }

      int look = Config.get().lookChance;
      if (look > 0 && RANDOM.nextInt(100) < look) {
         ChallengeManager.Event exx = lookedAtBlock(player, s, now);
         if (exx != null) {
            events.add(exx);
         }
      }

      if (Config.get().creatures) {
         ChallengeManager.Event exx = newCreature(player, s, now);
         if (exx != null) {
            events.add(exx);
         }
      }

      events.removeIf(exx -> !allowed(s.progress.level, exx));
      if (!events.isEmpty()) {
         s.quietSince = now;
         return events.get(RANDOM.nextInt(events.size()));
      } else if (now - s.quietSince > (long)Config.get().sentenceCooldown * 40L) {
         s.quietSince = now;
         Level level = player.level();
         List<ChallengeManager.Event> quiet = new ArrayList<>();
         if (level.isRaining()) {
            quiet.add(new ChallengeManager.Event("rain", ""));
         } else {
            boolean night = level.isNight();
            quiet.add(new ChallengeManager.Event(night ? "night" : "day", ""));
         }

         Inventory inv = player.getInventory();
         List<ChallengeManager.Event> numbers = new ArrayList<>();
         List<ChallengeManager.Event> colors = new ArrayList<>();

         for (int ix = 0; ix < inv.getContainerSize(); ix++) {
            ItemStack st = inv.getItem(ix);
            if (!st.isEmpty()) {
               String id = itemId(st.getItem());
               if (st.getCount() >= 2 && st.getCount() <= 10) {
                  numbers.add(new ChallengeManager.Event("number", String.valueOf(st.getCount()), "item:" + id));
               }

               String color = colorOf(id);
               if (color != null) {
                  colors.add(new ChallengeManager.Event("color", color, "item:" + id));
               }
            }
         }

         Config cfg = Config.get();
         if (cfg.numbers && !numbers.isEmpty()) {
            quiet.add(numbers.get(RANDOM.nextInt(numbers.size())));
         }

         if (cfg.colors && !colors.isEmpty()) {
            quiet.add(colors.get(RANDOM.nextInt(colors.size())));
         }

         quiet.removeIf(exx -> !allowed(s.progress.level, exx));
         return quiet.isEmpty() ? null : quiet.get(RANDOM.nextInt(quiet.size()));
      } else {
         return null;
      }
   }

   private static ChallengeManager.Event newCreature(ServerPlayer player, ChallengeManager.State s, long now) {
      LivingEntity best = null;
      String bestKey = null;
      double bestDist = Double.MAX_VALUE;

      for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(8.0))) {
         if (e != player && !(e instanceof Player) && !(e instanceof ArmorStand) && e.isAlive() && !e.isInvisible()) {
            String key = nameKey(e.getName());
            if (key != null && (key.startsWith("entity.") || key.contains(".species.")) && !s.progress.mobs().contains(key)) {
               Long until = s.cooldown.get("mob:" + key);
               if (until == null || until <= now) {
                  double d = e.distanceToSqr(player);
                  if (d < bestDist && player.hasLineOfSight(e)) {
                     best = e;
                     bestKey = key;
                     bestDist = d;
                  }
               }
            }
         }
      }

      if (best == null) {
         return null;
      } else {
         s.mob = best.getUUID();
         return new ChallengeManager.Event("mob", bestKey, BuiltInRegistries.ENTITY_TYPE.getKey(best.getType()).toString());
      }
   }

   private static boolean creatureLocked(Player p, Entity target, boolean attack) {
      if (!(p instanceof ServerPlayer player)
         || !Config.get().creatureLock
         || !(target instanceof LivingEntity living)
         || target instanceof Player
         || target instanceof ArmorStand) {
         return false;
      }

      if (target instanceof TamableAnimal pet && pet.isTame()) {
         return false;
      }

      ChallengeManager.State s = STATES.get(player.getUUID());
      if (s != null && s.progress.language != null && !s.paused && !s.devActive && Platform.I.canSendTo(player, Packets.Challenge.TYPE)) {
         String key = nameKey(living.getName());
         if (key != null && (key.startsWith("entity.") || key.contains(".species.")) && !s.progress.mobs().contains(key)) {
            long now = (long)server(player).getTickCount();
            boolean hostile = target instanceof Enemy;
            if (s.active == null) {
               s.mob = living.getUUID();
               start(
                  player,
                  s,
                  now,
                  "mob",
                  key,
                  BuiltInRegistries.ENTITY_TYPE.getKey(living.getType()).toString(),
                  Config.get().wordSeconds == 0 ? 20 : Config.get().wordSeconds
               );
            }

            if (hostile) {
               return false;
            } else {
               Long told = s.cooldown.get("lock-told");
               if (told == null || told < now) {
                  s.cooldown.put("lock-told", now + 60L);
                  player.sendSystemMessage(
                     Component.translatable("speakit.chat.say_creature_first", new Object[]{living.getName()}).withStyle(ChatFormatting.GOLD)
                  );
               }

               return true;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private static String nameKey(Component name) {
      if (name.getContents() instanceof TranslatableContents t) {
         return t.getKey();
      } else {
         for (Component sibling : name.getSiblings()) {
            String key = nameKey(sibling);
            if (key != null) {
               return key;
            }
         }

         return null;
      }
   }

   private static void flee(ServerPlayer player, UUID id) {
      if (id != null && player.level() instanceof ServerLevel level && level.getEntity(id) instanceof Mob mob) {
         if (mob.isAlive()
            && !mob.hasCustomName()
            && !mob.isLeashed()
            && !mob.isPassenger()
            && !mob.isVehicle()
            && !mob.isPersistenceRequired()
            && !(mob.distanceToSqr(player) > 2304.0)
            && (!(mob instanceof TamableAnimal t) || !t.isTame())
            && !(mob instanceof WitherBoss)
            && !(mob instanceof EnderDragon)
            && !(mob instanceof Warden)
            && !(mob instanceof ElderGuardian)) {
            level.sendParticles(
               ParticleTypes.POOF,
               mob.getX(),
               mob.getY() + (double)(mob.getBbHeight() / 2.0F),
               mob.getZ(),
               20,
               (double)(mob.getBbWidth() / 2.0F),
               (double)(mob.getBbHeight() / 3.0F),
               (double)(mob.getBbWidth() / 2.0F),
               0.02
            );
            player.sendSystemMessage(Component.translatable("speakit.chat.fled", new Object[]{mob.getName()}));
            mob.discard();
         }
      }
   }

   private static boolean allowed(int level, ChallengeManager.Event e) {
      if (e.kind().equals("block")) {
         return true;
      } else if (level >= 2) {
         return true;
      } else if (level <= 0) {
         return false;
      } else {
         return e.kind().equals("sentence") && Actions.isAction(e.subject()) ? true : !e.kind().equals("sentence") || PLACES.contains(e.subject());
      }
   }

   private static void start(ServerPlayer player, ChallengeManager.State s, long now, String kind, String subject, String arg, int seconds) {
      int pass = s.passScore > 0 ? s.passScore : Config.get().passScore;
      Packets.Challenge c = new Packets.Challenge(s.nextId++, kind, subject, arg, seconds, pass);
      s.active = c;
      s.actions.used = null;
      s.actions.dropped = null;
      s.actions.food = -1;
      s.deadline = now + ((seconds == 0 ? 120L : (long)seconds * 2L) + 180L) * 20L;
      Platform.I.sendToPlayer(player, c);
   }

   private static void practice(ServerPlayer player, int what, String picked) {
      if (what != 1 && what != 2) {
         ChallengeManager.State s = state(player);
         if (s.active == null && !s.paused && !s.progress.words().isEmpty()) {
            List<String> words = new ArrayList<>(s.progress.words().keySet());
            String id = words.get(RANDOM.nextInt(words.size()));
            if (picked != null && s.progress.words().containsKey(picked)) {
               id = picked;
               s.drill = picked;
               s.drillTries = 1;
               s.drillAt = Long.MAX_VALUE;
            } else {
               s.drill = null;
            }

            start(player, s, (long)server(player).getTickCount(), "practice", id, "", Config.get().wordSeconds);
         }
      }
   }

   private static void result(Packets.Result r, ServerPlayer player) {
      ChallengeManager.State s = state(player);
      if (r.id() == -2026) {
         s.actions.features = r.score();
      } else if (r.id() == -2027) {
         int pass = Math.max(30, Math.min(100, r.score()));
         s.passScore = pass;
         if (isOp(player)) {
            Config c = Config.get();
            if (pass != c.passScore) {
               c.passScore = pass;
               Config.save(c);
            }
         }
      } else if (r.id() == -2029) {
         // Exam mode disabled
      } else if (r.id() == -2028) {
         Config c = Config.get();
         String rule = Config.UNLOCKS[Math.max(0, Math.min(Config.UNLOCKS.length - 1, r.score()))];
         if (!rule.equals(c.unlock)) {
            if (!isOp(player)) {
               player.sendSystemMessage(Component.translatable("speakit.chat.penalty_denied"));
               return;
            }

            c.unlock = rule;
            Config.save(c);
         }
      } else if (s.active != null && s.active.id() == r.id()) {
         if (r.score() < 0) {
            if (s.active.kind().equals("sentence") && Actions.isAction(s.active.subject())) {
               s.actions.missingIn = s.progress.language;
            }

            s.active = null;
         } else {
            finish(player, s, Math.max(0, Math.min(100, r.score())), r.heard());
         }
      }
   }

   private static void finish(ServerPlayer player, ChallengeManager.State s, int score, String heard) {
      Packets.Challenge c = s.active;
      s.active = null;
      if (!s.devActive) {
         Config cfg = Config.get();
         boolean passed = score >= c.passScore();
         Progress pr = s.progress;
         countRun(player, pr, c, passed);
         boolean relearn = c.kind().equals("word") && pr.words().containsKey(c.subject());
         if (passed) {
            passedToday(player, pr);
            if (!relearn) {
               dailyGoal(player, pr, c.kind());
            }
         }

         boolean graceKept = !passed && c.kind().equals("word") && s.grace.contains(c.subject());
         String var10 = c.kind();
         switch (var10) {
            case "word":
               Item itemx = item(c.subject());
               if (passed || cfg.penalty.equals("none") || s.grace.remove(c.subject())) {
                  s.cleared.add(c.subject());
                  if (relearn) {
                     if (passed) {
                        pr.words().merge(c.subject(), score, Math::max);
                     }
                  } else {
                     pr.words().put(c.subject(), score);
                     pr.reviews().put(c.subject(), Reviews.learned(System.currentTimeMillis()));
                  }
               } else if (cfg.penalty.equals("effects") || cfg.penalty.equals("hearts") || cfg.penalty.equals("explosion") || cfg.penalty.equals("mobs")) {
                  long minCd = (long)server(player).getTickCount() + 1200L;
                  s.cooldown.merge(c.subject(), minCd, Math::max);
               } else if (itemx != null && cfg.penalty.equals("wipe") && !relearn) {
                  int n = deleteAll(player, itemx) + wipeNearby(player, itemx);
                  pr.lost += n;
                  pr.banned().add(c.subject());
                  player.sendSystemMessage(
                     Component.translatableWithFallback(
                        "speakit.chat.wiped",
                        "%1$s was wiped from the world around you and is now banned (best try: %2$s%%).",
                        new Object[]{new ItemStack(itemx).getHoverName(), score, Languages.of(pr.language == null ? "en" : pr.language).selfName()}
                     )
                  );
               } else if (itemx != null) {
                  int n = cfg.penalty.equals("drop") ? dropAll(player, itemx) : deleteAll(player, itemx);
                  if (n == 0) {
                     s.owed.add(c.subject());
                  }

                  pr.lost += n;
                  player.sendSystemMessage(
                     Component.translatable(
                        cfg.penalty.equals("drop") ? "speakit.chat.dropped" : "speakit.chat.deleted",
                        new Object[]{new ItemStack(itemx).getHoverName(), score, Languages.of(pr.language == null ? "en" : pr.language).selfName()}
                     )
                  );
               }
               break;
            case "sentence":
               if (passed) {
                  pr.sentences++;
                  player.giveExperiencePoints(cfg.sentenceXp);
               }
               break;
            case "review":
               Progress.Review r = pr.reviews().computeIfAbsent(c.subject(), k -> Reviews.learned(System.currentTimeMillis()));
               Item item = item(c.subject());
               Component name = (Component)(item == null ? Component.literal(c.subject()) : new ItemStack(item).getHoverName());
               if (passed) {
                  pr.words().merge(c.subject(), score, Math::max);
                  player.giveExperiencePoints(Math.max(1, cfg.sentenceXp / 3));
                  int days = Reviews.passed(r, System.currentTimeMillis());
                  player.sendSystemMessage(
                     days < 0
                        ? Component.translatable("speakit.chat.review_mastered", new Object[]{name})
                        : Component.translatable("speakit.chat.review_next", new Object[]{name, days})
                  );
               } else {
                  int days = Reviews.missed(r, System.currentTimeMillis());
                  player.sendSystemMessage(Component.translatable("speakit.chat.review_again", new Object[]{name, days}));
               }
               break;
            case "race":
               if (passed && !pr.words().containsKey(c.subject())) {
                  pr.words().put(c.subject(), score);
                  pr.reviews().put(c.subject(), Reviews.learned(System.currentTimeMillis()));
               }

               if (passed) {
                  s.cleared.add(c.subject());
               }

               raceResult(player, c, passed, score);
               break;
            case "number":
            case "color":
               if (passed) {
                  player.giveExperiencePoints(Math.max(1, cfg.sentenceXp / 2));
               }
               break;
            case "biome":
               if (passed) {
                  pr.biomes().add(c.subject());
                  player.giveExperiencePoints(cfg.sentenceXp);
               }
               break;
            case "trade":
               if (passed) {
                  if (!pr.words().containsKey(c.subject())) {
                     pr.words().put(c.subject(), score);
                     pr.reviews().put(c.subject(), Reviews.learned(System.currentTimeMillis()));
                  }

                  s.cleared.add(c.subject());
                  player.giveExperiencePoints(Math.max(1, cfg.sentenceXp / 2));
                  tradeDiscount(player, s, c);
               }
               break;
            case "block":
               if (passed) {
                  s.cleared.add(c.subject());
                  pr.words().put(c.subject(), score);
                  pr.reviews().put(c.subject(), Reviews.learned(System.currentTimeMillis()));
               } else {
                  s.cooldown.put(c.subject(), (long)server(player).getTickCount() + 1200L);
               }
               break;
            case "mob":
               if (passed) {
                  pr.mobs().add(c.subject());
                  player.giveExperiencePoints(cfg.sentenceXp);
               } else {
                  s.cooldown.put("mob:" + c.subject(), (long)server(player).getTickCount() + 1200L);
                  if (cfg.penalty.equals("delete") || cfg.penalty.equals("drop") || cfg.penalty.equals("wipe")) {
                     flee(player, s.mob);
                  }
               }

               s.mob = null;
               break;
            case "practice":
            case "quiz":
               if (passed) {
                  s.cleared.add(c.subject());
                  pr.words().merge(c.subject(), score, Math::max);
                  player.giveExperiencePoints(Math.max(1, cfg.sentenceXp / 3));
               }

               if (s.examOn && c.kind().equals("practice")) {
                  s.examTotal++;
                  if (passed) {
                     s.examRight++;
                  } else {
                     s.examMissed.add(c.subject());
                  }

                  s.examAt = (long)(server(player).getTickCount() + 60);
               }

               if (c.kind().equals("practice") && c.subject().equals(s.drill)) {
                  if (!passed && s.drillTries < 6) {
                     s.drillTries++;
                     s.drillAt = (long)(server(player).getTickCount() + 60);
                  } else {
                     if (passed && s.drillTries > 1) {
                        player.sendSystemMessage(
                           Component.translatable("speakit.chat.drill_done", new Object[]{s.drillTries}).withStyle(ChatFormatting.GREEN)
                        );
                     }

                     s.drill = null;
                  }
               }
         }

         if (List.of("word", "sentence", "number", "color", "biome", "mob", "quiz", "block").contains(c.kind()) && !graceKept) {
            reward(player, s, cfg, passed);
         }

         pr.save(server(player), player.getUUID());
         sync(player);
         checkAdvancements(player, pr);
      }
   }

   private static void reward(ServerPlayer player, ChallengeManager.State s, Config cfg, boolean passed) {
      if (passed) {
         s.misses = 0;
         if (cfg.rewards) {
            Compat.randomEffect(player, true, RANDOM);
         }
      } else {
         hit(player, cfg.penalty);
         if (!cfg.extraPenalty.equals(cfg.penalty)) {
            hit(player, cfg.extraPenalty);
         }

         if (cfg.strikes > 0) {
            s.misses++;
            if (s.misses >= cfg.strikes) {
               s.misses = 0;
               player.sendSystemMessage(Component.translatable("speakit.chat.strike_out", new Object[]{cfg.strikes}).withStyle(ChatFormatting.RED));
               Compat.damage(player, Float.MAX_VALUE);
            } else {
               player.sendSystemMessage(Component.translatable("speakit.chat.strike", new Object[]{cfg.strikes - s.misses}).withStyle(ChatFormatting.GOLD));
            }
         }
      }
   }

   private static void hit(ServerPlayer player, String penalty) {
      if (penalty.equals("effects")) {
         Compat.randomEffect(player, false, RANDOM);
      } else if (penalty.equals("hearts") && player.getHealth() > 1.0F) {
         Compat.damage(player, Math.min(4.0F, player.getHealth() - 1.0F));
      } else if (penalty.equals("explosion")) {
         Compat.explode(player);
      } else if (penalty.equals("mobs")) {
         spawnMobs(player);
      }
   }

   private static void spawnMobs(ServerPlayer player) {
      if (player.level().getDifficulty() == Difficulty.PEACEFUL) {
         Compat.randomEffect(player, false, RANDOM);
      } else {
         int made = 0;

         for (int tries = 0; tries < 24 && made < 3; tries++) {
            double a = RANDOM.nextDouble() * Math.PI * 2.0;
            double r = 4.0 + RANDOM.nextDouble() * 3.0;
            BlockPos pos = BlockPos.containing(player.getX() + Math.cos(a) * r, player.getY(), player.getZ() + Math.sin(a) * r);
            if (player.level().isEmptyBlock(pos)
               && player.level().isEmptyBlock(pos.above())
               && !player.level().isEmptyBlock(pos.below())
               && Compat.spawn(player, MOBS[RANDOM.nextInt(MOBS.length)], (double)pos.getX() + 0.5, (double)pos.getY(), (double)pos.getZ() + 0.5)) {
               made++;
            }
         }
      }
   }

   private static int streak(Progress pr) {
      long today = LocalDate.now().toEpochDay();
      return pr.lastDay >= today - 1L ? pr.streak : 0;
   }

   private static List<Integer> goals(Progress pr) {
      if (!Config.get().dailyGoals) {
         return List.of(-1, -1, -1);
      } else {
         boolean today = pr.goalDay == LocalDate.now().toEpochDay();
         return today ? List.of(pr.goalWords, pr.goalExtras, pr.goalReviews) : List.of(0, 0, 0);
      }
   }

   private static void dailyGoal(ServerPlayer player, Progress pr, String kind) {
      if (Config.get().dailyGoals) {
         long today = LocalDate.now().toEpochDay();
         if (pr.goalDay != today) {
            pr.goalDay = today;
            pr.goalWords = pr.goalExtras = pr.goalReviews = 0;
            pr.goalDone = false;
         }

         String which;
         int now;
         int need;
         switch (kind) {
            case "word":
            case "block":
            case "trade":
            case "mob":
               which = "words";
               now = ++pr.goalWords;
               need = 5;
               break;
            case "sentence":
            case "number":
            case "color":
            case "biome":
               which = "extras";
               now = ++pr.goalExtras;
               need = 2;
               break;
            case "review":
            case "practice":
            case "quiz":
               which = "reviews";
               now = ++pr.goalReviews;
               need = 3;
               break;
            default:
               return;
         }

         if (now == need) {
            player.sendSystemMessage(Component.translatable("speakit.chat.goal_" + which, new Object[]{need}).withStyle(ChatFormatting.AQUA));
         }

         if (!pr.goalDone && pr.goalWords >= 5 && pr.goalExtras >= 2 && pr.goalReviews >= 3) {
            pr.goalDone = true;
            player.giveExperienceLevels(2);
            ItemStack emeralds = new ItemStack(Items.EMERALD, 3);
            if (!player.getInventory().add(emeralds)) {
               drop(player, emeralds);
            }

            player.sendSystemMessage(Component.translatable("speakit.chat.goals_done").withStyle(ChatFormatting.GREEN));
         }
      }
   }

   private static void passedToday(ServerPlayer player, Progress pr) {
      long today = LocalDate.now().toEpochDay();
      if (pr.lastDay != today) {
         pr.streak = pr.lastDay == today - 1L ? pr.streak + 1 : 1;
         pr.lastDay = today;
         if (pr.streak > 1) {
            player.sendSystemMessage(Component.translatable("speakit.chat.streak", new Object[]{pr.streak}));
            if (Config.get().streakRewards) {
               int xp = Math.min(pr.streak, 10) * 3;
               player.giveExperiencePoints(xp);
               boolean diamond = pr.streak % 7 == 0;
               if (diamond) {
                  ItemStack gem = new ItemStack(Items.DIAMOND);
                  if (!player.getInventory().add(gem)) {
                     drop(player, gem);
                  }
               }

               player.sendSystemMessage(
                  Component.translatable(diamond ? "speakit.chat.streak_diamond" : "speakit.chat.streak_reward", new Object[]{xp})
               );
            }
         }
      }
   }

   private static void collectOwed(ServerPlayer player, String id) {
      Config cfg = Config.get();
      Item item = item(id);
      if (item != null && (cfg.penalty.equals("delete") || cfg.penalty.equals("drop") || cfg.penalty.equals("wipe"))) {
         int n = cfg.penalty.equals("drop") ? dropAll(player, item) : deleteAll(player, item);
         if (n > 0) {
            player.sendSystemMessage(Component.translatable("speakit.chat.owed", new Object[]{new ItemStack(item).getHoverName()}));
         }
      }
   }

   private static void checkAdvancements(ServerPlayer player, Progress pr) {
      int words = pr.words().size();
      if (words >= 1) {
         award(player, "root");
      }

      if (words >= 10) {
         award(player, "words_10");
      }

      if (words >= 50) {
         award(player, "words_50");
      }

      if (words >= 100) {
         award(player, "words_100");
      }

      if (pr.mastered() >= 1) {
         award(player, "mastered");
      }

      if (pr.sentences >= 10) {
         award(player, "sentences_10");
      }

      if (streak(pr) >= 7) {
         award(player, "streak_7");
      }

      if (pr.biomes().size() >= 10) {
         award(player, "biomes_10");
      }
   }

   static void award(ServerPlayer player, String name) {
      AdvancementHolder advancement = server(player).getAdvancements().get(Speakit.id(name));
      if (advancement != null) {
         player.getAdvancements().award(advancement, "done");
      }
   }

   private static void updateCrown(MinecraftServer server) {
      UUID best = null;
      int bestWords = 0;
      int players = 0;
      if (Config.get().crown) {
         for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (Platform.I.canSendTo(p, Packets.Crown.TYPE)) {
               players++;
               int n = state(p).progress.words().size();
               if (n > bestWords || n == bestWords && n > 0 && p.getUUID().equals(crownOwner)) {
                  best = p.getUUID();
                  bestWords = n;
               }
            }
         }
      }

      crownOwner = best;
      ChallengeManager.State holder = best == null ? null : STATES.get(best);
      UUID shown = players >= 2 && holder != null && !holder.progress.hideCrown ? best : null;
      if (!Objects.equals(shown, crown)) {
         crown = shown;
         ServerPlayer king = shown == null ? null : server.getPlayerList().getPlayer(shown);

         for (ServerPlayer px : server.getPlayerList().getPlayers()) {
            if (Platform.I.canSendTo(px, Packets.Crown.TYPE)) {
               Platform.I.sendToPlayer(px, new Packets.Crown(shown == null ? "" : shown.toString()));
               if (king != null) {
                  px.sendSystemMessage(Component.translatable("speakit.chat.crown", new Object[]{king.getDisplayName(), bestWords}));
               }
            }
         }

         if (king != null) {
            award(king, "crown");
         }
      }
   }

   public static int startRace(MinecraftServer server) {
      if (race != null) {
         return -1;
      } else {
         List<ServerPlayer> players = new ArrayList<>();
         List<String> items = new ArrayList<>();

         for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ChallengeManager.State s = state(p);
            if (Platform.I.canSendTo(p, Packets.Challenge.TYPE) && !p.isSpectator() && s.progress.language != null && s.active == null) {
               players.add(p);
               Inventory inv = p.getInventory();

               for (int i = 0; i < inv.getContainerSize(); i++) {
                  ItemStack st = inv.getItem(i);
                  if (!st.isEmpty() && (Speakit.DICTIONARY == null || !st.is(Speakit.DICTIONARY))) {
                     String id = itemId(st.getItem());
                     if (id.startsWith("minecraft:") && !Config.get().exempt.contains(id)) {
                        items.add(id);
                     }
                  }
               }
            }
         }

         if (players.isEmpty()) {
            return 0;
         } else {
            String[] common = new String[]{
               "minecraft:apple",
               "minecraft:bread",
               "minecraft:torch",
               "minecraft:stick",
               "minecraft:egg",
               "minecraft:bone",
               "minecraft:feather",
               "minecraft:carrot",
               "minecraft:book",
               "minecraft:bucket"
            };
            String item = items.isEmpty() ? common[RANDOM.nextInt(common.length)] : items.get(RANDOM.nextInt(items.size()));
            race = new ChallengeManager.Race(item);
            long now = (long)server.getTickCount();

            for (ServerPlayer px : players) {
               race.players.add(px.getUUID());
               start(px, state(px), now, "race", item, "", (Config.get().wordSeconds == 0 ? 12 : Config.get().wordSeconds) + 4);
            }

            for (ServerPlayer px : server.getPlayerList().getPlayers()) {
               px.sendSystemMessage(Component.translatable("speakit.chat.race_start", new Object[]{players.size()}));
            }

            return players.size();
         }
      }
   }

   private static void raceResult(ServerPlayer player, Packets.Challenge c, boolean passed, int score) {
      if (race != null && race.players.remove(player.getUUID())) {
         MinecraftServer server = server(player);
         Item item = item(race.item);
         Component name = (Component)(item == null ? Component.literal(race.item) : new ItemStack(item).getHoverName());
         if (passed && !race.won) {
            race.won = true;
            player.giveExperiencePoints(Config.get().sentenceXp * 2);
            award(player, "race_win");

            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
               p.sendSystemMessage(Component.translatable("speakit.chat.race_won", new Object[]{player.getDisplayName(), name, score}));
            }

            for (UUID other : race.players) {
               ChallengeManager.State os = STATES.get(other);
               ServerPlayer op = server.getPlayerList().getPlayer(other);
               if (os != null && os.active != null && os.active.kind().equals("race")) {
                  int id = os.active.id();
                  os.active = null;
                  if (op != null) {
                     Platform.I.sendToPlayer(op, new Packets.Cancel(id));
                  }
               }
            }

            race.players.clear();
         }

         if (race.players.isEmpty()) {
            if (!race.won) {
               for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                  p.sendSystemMessage(Component.translatable("speakit.chat.race_none", new Object[]{name}));
               }
            }

            race = null;
         }
      }
   }

   private static void leaveRace(ServerPlayer player) {
      if (race != null && race.players.remove(player.getUUID()) && race.players.isEmpty()) {
         race = null;
      }
   }

   public static boolean reviewNow(ServerPlayer player) {
      ChallengeManager.State s = state(player);
      if (s.active == null && !s.progress.words().isEmpty()) {
         String pick = null;
         Inventory inv = player.getInventory();

         for (int i = 0; i < inv.getContainerSize() && pick == null; i++) {
            String id = itemId(inv.getItem(i).getItem());
            if (!inv.getItem(i).isEmpty() && s.progress.words().containsKey(id)) {
               pick = id;
            }
         }

         if (pick == null) {
            List<String> words = new ArrayList<>(s.progress.words().keySet());
            pick = words.get(RANDOM.nextInt(words.size()));
         }

         s.progress.reviews().computeIfAbsent(pick, k -> Reviews.learned(System.currentTimeMillis()));
         start(player, s, (long)server(player).getTickCount(), "review", pick, "", Config.get().wordSeconds);
         return true;
      } else {
         return false;
      }
   }

   public static List<Component> top(MinecraftServer server) {
      Map<UUID, Progress> all = Progress.all(server);

      for (ServerPlayer p : server.getPlayerList().getPlayers()) {
         ChallengeManager.State s = STATES.get(p.getUUID());
         if (s != null) {
            all.put(p.getUUID(), s.progress);
         }
      }

      List<Entry<UUID, Progress>> list = new ArrayList<>(all.entrySet());
      list.removeIf(e -> e.getValue().language == null || e.getValue().words().isEmpty());
      list.sort((a, b) -> Integer.compare(b.getValue().words().size(), a.getValue().words().size()));
      List<Component> out = new ArrayList<>();

      for (int i = 0; i < Math.min(10, list.size()); i++) {
         Progress pr = list.get(i).getValue();
         ServerPlayer online = server.getPlayerList().getPlayer(list.get(i).getKey());
         String name = online != null ? online.getName().getString() : (pr.name != null ? pr.name : list.get(i).getKey().toString().substring(0, 8));
         out.add(
            Component.translatable(
               "speakit.chat.top_line", new Object[]{i + 1, name, pr.words().size(), Languages.of(pr.language).selfName(), pr.mastered()}
            )
         );
      }

      return out;
   }

   static String colorOf(String id) {
      if (!id.startsWith("minecraft:")) {
         return null;
      } else {
         String path = id.substring(10);

         for (String c : COLORS) {
            if (path.startsWith(c + "_")) {
               return c;
            }
         }

         return null;
      }
   }

   private static int count(ServerPlayer player, Item item) {
      Inventory inv = player.getInventory();
      int n = 0;

      for (int i = 0; i < inv.getContainerSize(); i++) {
         if (inv.getItem(i).is(item)) {
            n += inv.getItem(i).getCount();
         }
      }

      return n;
   }

   private static int deleteAll(ServerPlayer player, Item item) {
      int n = 0;

      for (ItemStack st : takeAll(player, item)) {
         n += st.getCount();
      }

      return n;
   }

   private static int wipeNearby(ServerPlayer player, Item item) {
      for (ServerPlayer other : player.level().getEntitiesOfClass(ServerPlayer.class, player.getBoundingBox().inflate(32.0))) {
         if (other != player && !other.isSpectator()) {
            return 0;
         }
      }

      int n = 0;

      for (ItemEntity e : player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(32.0), ex -> ex.getItem().is(item))) {
         n += e.getItem().getCount();
         e.discard();
      }

      return n;
   }

   private static int dropAll(ServerPlayer player, Item item) {
      int n = 0;

      for (ItemStack st : takeAll(player, item)) {
         n += st.getCount();
         drop(player, st);
      }

      return n;
   }

   private static List<ItemStack> takeAll(ServerPlayer player, Item item) {
      List<ItemStack> taken = new ArrayList<>();
      Inventory inv = player.getInventory();

      for (int i = 0; i < inv.getContainerSize(); i++) {
         if (inv.getItem(i).is(item)) {
            taken.add(inv.getItem(i));
            inv.setItem(i, ItemStack.EMPTY);
         }
      }

      ItemStack carried = player.containerMenu.getCarried();
      if (carried.is(item)) {
         taken.add(carried);
         player.containerMenu.setCarried(ItemStack.EMPTY);
      }

      player.containerMenu.broadcastChanges();
      return taken;
   }

   private static void drop(ServerPlayer player, ItemStack stack) {
      ItemEntity e = new ItemEntity(player.level(), player.getX(), player.getEyeY() - 0.3, player.getZ(), stack);
      e.setPickUpDelay(40);
      player.level().addFreshEntity(e);
   }

   public static String itemId(Item item) {
      return BuiltInRegistries.ITEM.getKey(item).toString();
   }

   public static Item item(String id) {
      ResourceLocation key = ResourceLocation.tryParse(id);
      if (key == null) {
         return null;
      } else {
         Item item = (Item)BuiltInRegistries.ITEM.get(key);
         return item == Items.AIR ? null : item;
      }
   }

   public static void reset(ServerPlayer player) {
      ChallengeManager.State s = state(player);
      s.progress.words().clear();
      s.progress.reviews().clear();
      s.progress.biomes().clear();
      s.progress.mobs().clear();
      s.progress.banned().clear();
      freshStart(s);
      s.progress.sentences = 0;
      s.progress.lost = 0;
      s.progress.run = new Progress.Run();
      s.queue.clear();
      s.progress.save(server(player), player.getUUID());
      sync(player);
   }

   private static EntityType<?> dragon() {
      if (dragon == null) {
         for (EntityType<?> t : BuiltInRegistries.ENTITY_TYPE) {
            if (t.getDescriptionId().equals("entity.minecraft.ender_dragon")) {
               dragon = t;
            }
         }
      }

      return dragon;
   }

   private static int dragonKills(ServerPlayer player) {
      EntityType<?> d = dragon();
      return d == null ? 0 : player.getStats().getValue(Stats.ENTITY_KILLED.get(d));
   }

   private static void startRun(ServerPlayer player, Progress pr) {
      Progress.Run r = new Progress.Run();
      r.started = System.currentTimeMillis();
      r.playTicks = player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME));
      r.deaths = player.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS));
      r.lost = pr.lost;
      r.dragonKills = dragonKills(player);
      pr.run = r;
   }

   private static void countRun(ServerPlayer player, Progress pr, Packets.Challenge c, boolean passed) {
      if (pr.run().started == 0L) {
         startRun(player, pr);
      }

      Progress.Run r = pr.run();
      r.asked++;
      if (passed) {
         r.right++;
      } else {
         r.missed++;
         if (c.kind().equals("word")) {
            r.misses.merge(c.subject(), 1, Integer::sum);
         }
      }
   }

   private static void checkDragon(ServerPlayer player, ChallengeManager.State s) {
      Progress.Run r = s.progress.run();
      if (r.started != 0L) {
         int k = dragonKills(player);
         if (k > r.dragonKills) {
            r.dragonKills = k;
            tally(player, true);
            s.progress.save(server(player), player.getUUID());
         }
      }
   }

   public static int tally(ServerPlayer player, boolean dragonDead) {
      Progress pr = state(player).progress;
      Progress.Run r = pr.run();
      if (r.started == 0L) {
         player.sendSystemMessage(
            Component.translatableWithFallback(
               "speakit.run.none", "No run yet: it starts with your next question. Tip: U › Questions › Difficulty › Challenge."
            )
         );
         return 1;
      } else {
         int ticks = Math.max(0, player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) - r.playTicks);
         int minutes = ticks / 20 / 60;
         String time = minutes / 60 + " h " + (minutes % 60 < 10 ? "0" : "") + minutes % 60 + " min";
         int deaths = Math.max(0, player.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS)) - r.deaths);
         int lost = Math.max(0, pr.lost - r.lost);
         ChatFormatting gold = ChatFormatting.GOLD;
         ChatFormatting gray = ChatFormatting.GRAY;
         Component lang = Component.literal(Languages.of(pr.language == null ? "en" : pr.language).selfName());
         player.sendSystemMessage(Component.literal(""));
         player.sendSystemMessage(
            Component.translatableWithFallback(
                  dragonDead ? "speakit.run.dragon" : "speakit.run.title",
                  dragonDead ? "The Ender Dragon is dead! Your Speakit run in %s:" : "Your Speakit run in %s so far:",
                  new Object[]{lang}
               )
               .withStyle(new ChatFormatting[]{gold, ChatFormatting.BOLD})
         );
         player.sendSystemMessage(Component.translatableWithFallback("speakit.run.time", "Time: %s", new Object[]{time}));
         player.sendSystemMessage(
            Component.translatableWithFallback("speakit.run.asked", "Asked: %1$s · Right: %2$s · Missed: %3$s", new Object[]{r.asked, r.right, r.missed})
         );
         player.sendSystemMessage(Component.translatableWithFallback("speakit.run.lost", "Items lost: %1$s · Deaths: %2$s", new Object[]{lost, deaths}));
         String worst = null;
         boolean never = false;
         int most = 0;

         for (Entry<String, Integer> e : r.misses.entrySet()) {
            boolean n = !pr.words().containsKey(e.getKey());
            if (e.getValue() > most || e.getValue() == most && n && !never) {
               worst = e.getKey();
               most = e.getValue();
               never = n;
            }
         }

         Item item = worst == null ? null : item(worst);
         if (item != null) {
            Component name = new ItemStack(item).getHoverName();
            player.sendSystemMessage(
               never
                  ? Component.translatableWithFallback("speakit.run.never", "Never learned: %1$s (0 for %2$s)", new Object[]{name, most})
                  : Component.translatableWithFallback("speakit.run.hardest", "Hardest: %1$s (%2$s misses)", new Object[]{name, most})
            );
         }

         player.sendSystemMessage(Component.translatableWithFallback("speakit.run.reset", "A new run: /sayit run reset").withStyle(gray));
         return 1;
      }
   }

   public static int resetRun(ServerPlayer player) {
      ChallengeManager.State s = state(player);
      s.progress.run = new Progress.Run();
      s.progress.save(server(player), player.getUUID());
      player.sendSystemMessage(Component.translatableWithFallback("speakit.run.started", "A new run starts with your next question."));
      return 1;
   }

   public static Progress progress(ServerPlayer player) {
      return state(player).progress;
   }

   private static void progressFile(Packets.ProgressRequest req, ServerPlayer player) {
      ChallengeManager.State s = state(player);
      if (!req.load()) {
         Platform.I.sendToPlayer(player, new Packets.ProgressReply(0, s.progress.packed()));
      } else if (!isOp(player)) {
         Platform.I.sendToPlayer(player, new Packets.ProgressReply(2, new byte[0]));
      } else {
         Progress loaded = Progress.unpack(req.data());
         if (loaded == null) {
            Platform.I.sendToPlayer(player, new Packets.ProgressReply(3, new byte[0]));
         } else {
            int added = s.progress.merge(loaded);
            s.progress.save(server(player), player.getUUID());
            sync(player);
            Platform.I.sendToPlayer(player, new Packets.ProgressReply(1, String.valueOf(added).getBytes(StandardCharsets.UTF_8)));
         }
      }
   }

   public static void requestPractice(ServerPlayer player) {
      practice(player, 0, "");
   }

   public static int startExam(ServerPlayer player, String missed) {
      ChallengeManager.State s = state(player);
      Map<String, Integer> words = s.progress.words();
      if (!s.examOn && s.active == null && !s.paused && s.progress.language != null && words.size() >= 3) {
         LinkedHashSet<String> pick = new LinkedHashSet<>();
         if (missed != null) {
            for (String id : missed.split(",")) {
               if (words.containsKey(id.trim()) && pick.size() < 5) {
                  pick.add(id.trim());
               }
            }
         }

         List<String> all = new ArrayList<>(words.keySet());

         for (int i = all.size() - 1; i >= 0 && pick.size() < 8; i--) {
            pick.add(all.get(i));
         }

         Collections.shuffle(all, RANDOM);

         for (String idx : all) {
            if (pick.size() >= 10) {
               break;
            }

            pick.add(idx);
         }

         List<String> order = new ArrayList<>(pick);
         Collections.shuffle(order, RANDOM);
         s.exam.clear();
         s.exam.addAll(order);
         s.examOn = true;
         s.examTotal = s.examRight = 0;
         s.examMissed.clear();
         s.drill = null;
         s.examAt = (long)(server(player).getTickCount() + 40);
         player.sendSystemMessage(
            Component.translatableWithFallback(
                  "speakit.chat.exam_start", "Exam time! %s questions about your words. Nothing is taken away.", new Object[]{order.size()}
               )
               .withStyle(ChatFormatting.AQUA)
         );
         return order.size();
      } else {
         if (words.size() < 3 && s.progress.language != null) {
            player.sendSystemMessage(
               Component.translatableWithFallback("speakit.chat.exam_few", "Learn a few more words first: an exam needs at least 3.")
            );
         }

         return 0;
      }
   }

   private static void endExam(ServerPlayer player, ChallengeManager.State s) {
      s.examOn = false;
      if (s.examTotal != 0) {
         int pct = Math.round((float)s.examRight * 100.0F / (float)s.examTotal);
         player.sendSystemMessage(
            Component.translatableWithFallback(
                  "speakit.chat.exam_done", "Exam done: %1$s of %2$s right (%3$s%%).", new Object[]{s.examRight, s.examTotal, pct}
               )
               .withStyle(pct >= 80 ? ChatFormatting.GREEN : ChatFormatting.GOLD)
         );
         if (!s.examMissed.isEmpty()) {
            MutableComponent list = Component.empty();

            for (int i = 0; i < s.examMissed.size(); i++) {
               Item item = item(s.examMissed.get(i));
               if (i > 0) {
                  list.append(", ");
               }

               list.append((Component)(item == null ? Component.literal(s.examMissed.get(i)) : new ItemStack(item).getHoverName()));
            }

            player.sendSystemMessage(
               Component.translatableWithFallback("speakit.chat.exam_missed", "To practise: %s", new Object[]{list}).withStyle(ChatFormatting.GRAY)
            );
         }

         player.giveExperiencePoints(s.examRight * Math.max(1, Config.get().sentenceXp / 2));
      }
   }

   private static record Event(String kind, String subject, String arg) {
      Event(String stem, String arg) {
         this("sentence", stem, arg);
      }
   }

   private static final class Race {
      final String item;
      final Set<UUID> players = new HashSet<>();
      boolean won;

      Race(String item) {
         this.item = item;
      }
   }

   private static final class State {
      Progress progress;
      final Deque<String> queue = new ArrayDeque<>();
      Packets.Challenge active;
      long deadline;
      int nextId = 1;
      long lastSentence;
      final Map<String, Long> cooldown = new HashMap<>();
      Map<Item, Integer> crafted;
      Map<EntityType<?>, Integer> killed;
      int[] custom;
      ResourceKey<Level> dimension;
      boolean hurt;
      ChallengeManager.Event pending;
      long quietSince;
      final Set<String> grace = new HashSet<>();
      String review;
      long lastReview;
      int misses;
      int deaths = -1;
      final Set<String> owed = new HashSet<>();
      UUID mob;
      final Deque<ChallengeManager.Event> dev = new ArrayDeque<>();
      boolean devActive;
      boolean paused;
      String drill;
      int drillTries;
      long drillAt;
      UUID tradeWith;
      int tradeOffer = -1;
      final Map<UUID, Long> tradeCooldown = new HashMap<>();
      final Map<UUID, long[]> tradeDeals = new HashMap<>();
      int devTotal;
      final Actions.Watch actions = new Actions.Watch();
      final Set<String> cleared = new HashSet<>();
      boolean clearedInit;
      boolean snapshotInit;
      Map<String, Integer> counts = new HashMap<>();
      final Deque<String> exam = new ArrayDeque<>();
      boolean examOn;
      long examAt;
      int examTotal;
      int examRight;
      final List<String> examMissed = new ArrayList<>();
      int passScore = -1;
   }
}
