package com.speakit;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.speakit.platform.Platform;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Speakit {
   public static final String MOD_ID = "speakit";
   public static final Logger LOGGER = LoggerFactory.getLogger("speakit");
   public static final ResourceKey<Item> DICTIONARY_KEY = ResourceKey.create(Registries.ITEM, id("pocket_dictionary"));
   public static Item DICTIONARY;
   private static final ResourceKey<CreativeModeTab> TOOLS = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Compat.mc("tools_and_utilities"));
   private static final Pattern STEM = Pattern.compile("[a-z0-9_.]{1,64}");

   private Speakit() {
   }

   public static void records() {
      Platform p = Platform.I;
      p.register(Registries.ITEM, k -> DICTIONARY = k.register(DICTIONARY_KEY, new DictionaryItem(Compat.itemProperties(DICTIONARY_KEY).stacksTo(1))));
   }

   public static void init() {
      Platform p = Platform.I;
      p.addToTab(TOOLS, () -> List.of(DICTIONARY));
      p.clientboundPacket(Packets.Challenge.TYPE);
      p.clientboundPacket(Packets.Sync.TYPE);
      p.clientboundPacket(Packets.AskLanguage.TYPE);
      p.clientboundPacket(Packets.Crown.TYPE);
      p.clientboundPacket(Packets.Cancel.TYPE);
      p.clientboundPacket(Packets.ProgressReply.TYPE);
      ChallengeManager.init();
      p.commands(
         (dispatcher, buildContext, selection) -> dispatcher.register(
            ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal(
                                                "speakit"
                                             )
                                             .then(
                                                Commands.literal("on")
                                                   .requires(Speakit::gamemaster)
                                                   .executes(ctx -> {
                                                      ChallengeManager.setEnabled(((CommandSourceStack)ctx.getSource()).getServer(), true);
                                                      ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> Component.literal("Speakit activado."), true);
                                                      return 1;
                                                   })
                                             ))
                                          .then(
                                             Commands.literal("off")
                                                .requires(Speakit::gamemaster)
                                                .executes(ctx -> {
                                                   ChallengeManager.setEnabled(((CommandSourceStack)ctx.getSource()).getServer(), false);
                                                   ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> Component.literal("Speakit desactivado."), true);
                                                   return 1;
                                                })
                                          ))
                                       .then(
                                          Commands.literal("stats")
                                                   .executes(
                                                      ctx -> {
                                                         ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
                                                         Progress pr = ChallengeManager.progress(player);
                                                         ((CommandSourceStack)ctx.getSource())
                                                            .sendSuccess(
                                                               () -> Component.translatable(
                                                                     "speakit.chat.stats", new Object[]{pr.words().size(), pr.sentences, pr.lost}
                                                                  ),
                                                               false
                                                            );
                                                         return 1;
                                                      }
                                                   )
                                             ))
                                          .then(
                                             ((LiteralArgumentBuilder)Commands.literal("run")
                                                   .executes(ctx -> ChallengeManager.tally(((CommandSourceStack)ctx.getSource()).getPlayerOrException(), false)))
                                                .then(
                                                   Commands.literal("reset")
                                                      .executes(ctx -> ChallengeManager.resetRun(((CommandSourceStack)ctx.getSource()).getPlayerOrException()))
                                                )
                                          ))
                                       .then(Commands.literal("practice").executes(ctx -> {
                                          ChallengeManager.requestPractice(((CommandSourceStack)ctx.getSource()).getPlayerOrException());
                                          return 1;
                                       })))
                                    .then(
                                       Commands.literal("exam")
                                          .executes(ctx -> ChallengeManager.startExam(((CommandSourceStack)ctx.getSource()).getPlayerOrException(), ""))
                                    ))
                                 .then(
                                    Commands.literal("top")
                                       .executes(
                                          ctx -> {
                                             List<Component> lines = ChallengeManager.top(((CommandSourceStack)ctx.getSource()).getServer());
                                             ((CommandSourceStack)ctx.getSource())
                                                .sendSuccess(
                                                   () -> Component.translatable(lines.isEmpty() ? "speakit.chat.top_empty" : "speakit.chat.top_title"),
                                                   false
                                                );

                                             for (Component line : lines) {
                                                ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> line, false);
                                             }

                                             return lines.size();
                                          }
                                       )
                                 ))
                              .then(
                                 Commands.literal("race")
                                    .executes(
                                       ctx -> {
                                          ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
                                          if (!ChallengeManager.isOp(player)) {
                                             ((CommandSourceStack)ctx.getSource()).sendFailure(Component.translatable("speakit.chat.op_only"));
                                             return 0;
                                          } else {
                                             int n = ChallengeManager.startRace(((CommandSourceStack)ctx.getSource()).getServer());
                                             if (n <= 0) {
                                                ((CommandSourceStack)ctx.getSource())
                                                   .sendFailure(
                                                      Component.translatable(n < 0 ? "speakit.chat.race_running" : "speakit.chat.race_nobody")
                                                   );
                                             }

                                             return Math.max(0, n);
                                          }
                                       }
                                    )
                              ))
                           .then(Commands.literal("review").executes(ctx -> {
                              ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
                              if (!ChallengeManager.isOp(player)) {
                                 ((CommandSourceStack)ctx.getSource()).sendFailure(Component.translatable("speakit.chat.op_only"));
                                 return 0;
                              } else if (!ChallengeManager.reviewNow(player)) {
                                 ((CommandSourceStack)ctx.getSource()).sendFailure(Component.translatable("speakit.chat.review_none"));
                                 return 0;
                              } else {
                                 return 1;
                              }
                           })))
                        .then(
                           Commands.literal("devmode")
                              .executes(
                                 ctx -> {
                                    ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
                                    if (!ChallengeManager.isOp(player)) {
                                       ((CommandSourceStack)ctx.getSource()).sendFailure(Component.translatable("speakit.chat.op_only"));
                                       return 0;
                                    } else {
                                       int n = ChallengeManager.devMode(player);
                                       ((CommandSourceStack)ctx.getSource())
                                          .sendSuccess(
                                             () -> Component.literal(
                                                   n > 0
                                                      ? "[Speakit dev] " + n + " test questions, 10 s each. Nothing is kept or punished."
                                                      : "[Speakit dev] choose a language first"
                                                ),
                                             false
                                          );
                                       return n;
                                    }
                                 }
                              )
                        ))
                     .then(
                        ((LiteralArgumentBuilder)Commands.literal("ask").requires(Speakit::gamemaster))
                           .then(
                              Commands.argument("players", EntityArgument.players())
                                 .then(
                                    ((RequiredArgumentBuilder)Commands.argument("stem", StringArgumentType.word()).executes(ctx -> ask(ctx, null)))
                                       .then(
                                          Commands.argument("item", StringArgumentType.greedyString())
                                             .executes(ctx -> ask(ctx, StringArgumentType.getString(ctx, "item")))
                                       )
                                 )
                           )
                     ))
                  .then(Commands.literal("reset").executes(ctx -> {
                     ChallengeManager.reset(((CommandSourceStack)ctx.getSource()).getPlayerOrException());
                     ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> Component.translatable("speakit.chat.reset"), false);
                     return 1;
                  }))
         ))
      );
      LOGGER.info("{} loaded", "speakit");
   }

   private static boolean gamemaster(CommandSourceStack source) {
      return source.hasPermission(2);
   }

   private static int ask(CommandContext<CommandSourceStack> ctx, String item) throws CommandSyntaxException {
      String stem = StringArgumentType.getString(ctx, "stem");
      CommandSourceStack source = (CommandSourceStack)ctx.getSource();
      if (!STEM.matcher(stem).matches()) {
         source.sendFailure(Component.literal("Speakit: the sentence name may only use a-z, 0-9, _ and . (keys: speakit.s.<name>.0, .1 …)"));
         return 0;
      } else {
         int asked = 0;

         for (ServerPlayer player : EntityArgument.getPlayers(ctx, "players")) {
            int r = ChallengeManager.ask(player, stem, item);
            if (r == 1) {
               asked++;
            } else {
               if (r == -3) {
                  source.sendFailure(Component.literal("Speakit: unknown item " + item));
                  return 0;
               }

               String why = r == 0
                  ? "is answering another question, try again later"
                  : (r == -2 ? "has a Speakit older than 1.3.0" : "has no language chosen yet or paused Speakit");
               source.sendFailure(Component.literal("Speakit: " + player.getName().getString() + " " + why));
            }
         }

         int n = asked;
         if (n > 0) {
            source.sendSuccess(() -> Component.literal("Speakit: asked " + n + " player(s) the sentence " + stem), true);
         }

         return n;
      }
   }

   public static ResourceLocation id(String path) {
      return ResourceLocation.fromNamespaceAndPath("speakit", path);
   }
}
