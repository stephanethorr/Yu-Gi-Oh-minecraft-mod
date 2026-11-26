package com.ygocraft.mod.command;

import com.mojang.brigadier.CommandDispatcher;
import com.ygocraft.mod.duel.DuelManager;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Commandes de test (en attendant la Table de duel et le Duel Disk) :
 * <ul>
 *   <li>{@code /ygo duel bot [beginner|confirmed|expert|master]} : duel contre le bot, au niveau choisi ;</li>
 *   <li>{@code /ygo duel <joueur>} : défie un joueur, qui accepte avec {@code /ygo accept} ;</li>
 *   <li>{@code /ygo spectate <joueur>} : observe le duel d'un joueur (à moins de {@code duel.spectator_range} blocs) ;</li>
 *   <li>{@code /ygo duels} : liste des duels en cours, avec un bouton [Regarder] ;</li>
 *   <li>{@code /ygo duelist} (opérateurs) : fait venir un duelliste errant.</li>
 * </ul>
 * Chaque joueur utilise son deck actif (choisi dans le Classeur, onglet Decks), revalidé avant le duel ;
 * sans deck actif, un deck de prêt aléatoire (40 cartes jouables du catalogue). Le bot joue un deck aléatoire.
 */
public final class YgoCommands {
    private YgoCommands() {}

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("ygo")
                .then(Commands.literal("duel")
                        .then(botCommand())
                        .then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                            return reply(ctx.getSource(), DuelManager.get().challenge(p, target));
                        })))
                .then(Commands.literal("reloadconfig")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(ctx -> {
                            CommandSourceStack src = ctx.getSource();
                            com.ygocraft.mod.config.ServerConfigLoader.reloadAsync(src.getServer(), key -> reply(src, key));
                            return 1;
                        }))
                .then(Commands.literal("merchant")                         // Marchand de boosters (opérateurs)
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            var m = com.ygocraft.mod.entity.YgoEntities.spawnMerchant(p.level(), p.blockPosition(),
                                    p.getYRot() + 180f, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                            return reply(ctx.getSource(), m == null ? "ygocraft.merchant.failed" : "ygocraft.merchant.spawned");
                        }))
                .then(Commands.literal("duelist")                          // duelliste errant (opérateurs)
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            var duelist = com.ygocraft.mod.entity.YgoEntities.spawnDuelist(p.level(), p.blockPosition(),
                                    p.getYRot() + 180f, net.minecraft.world.entity.EntitySpawnReason.COMMAND, null, null);
                            return reply(ctx.getSource(), duelist == null ? "ygocraft.duelist.failed" : "ygocraft.duelist.spawned");
                        }))
                .then(Commands.literal("binder").executes(ctx -> {        // obtenir un (nouveau) Classeur
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    var binder = new net.minecraft.world.item.ItemStack(com.ygocraft.mod.item.YgoItems.BINDER);
                    com.ygocraft.mod.item.BinderItem.bind(binder, p);
                    p.getInventory().add(binder);
                    return 1;
                }))
                .then(Commands.literal("trade")                            // échange de cartes / monnaie
                        .then(Commands.literal("accept").executes(ctx -> reply(ctx.getSource(),
                                com.ygocraft.mod.trade.TradeManager.get().accept(ctx.getSource().getPlayerOrException()))))
                        .then(Commands.argument("player", EntityArgument.player()).executes(ctx -> reply(ctx.getSource(),
                                com.ygocraft.mod.trade.TradeManager.get().invite(ctx.getSource().getPlayerOrException(),
                                        EntityArgument.getPlayer(ctx, "player"))))))
                .then(Commands.literal("shop").executes(ctx -> {          // boutique de boosters classiques
                    com.ygocraft.mod.collection.ShopService.openFor(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("me").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    var profile = com.ygocraft.mod.profile.ProfileManager.get().online(p.getUUID());
                    if (profile.isEmpty()) return reply(ctx.getSource(), "ygocraft.command.error.profile_loading");
                    var pr = profile.get();
                    ctx.getSource().sendSuccess(() -> Component.translatable("ygocraft.profile.summary",
                            pr.wallet(), pr.totalCards(), pr.collectionView().size(), pr.decks().size()), false);
                    return 1;
                }))
                .then(Commands.literal("accept").executes(ctx ->
                        reply(ctx.getSource(), DuelManager.get().accept(ctx.getSource().getPlayerOrException()))))
                .then(Commands.literal("duels").executes(ctx -> {        // duels en cours, avec un bouton [Regarder]
                    var list = DuelManager.get().running();
                    CommandSourceStack src = ctx.getSource();
                    if (list.isEmpty()) return reply(src, "ygocraft.duel.list.empty");
                    src.sendSuccess(() -> Component.translatable("ygocraft.duel.list.title", list.size()), false);
                    for (var duel : list) {
                        String target = duel.names().getFirst();
                        Component watch = Component.translatable("ygocraft.duel.list.watch").withStyle(st -> st.withColor(0x55FF55)
                                .withUnderlined(true).withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("ygo spectate " + target)));
                        src.sendSuccess(() -> Component.translatable("ygocraft.duel.list.entry", duel.names().get(0), duel.names().get(1),
                                duel.turn(), duel.lifePoints0(), duel.lifePoints1(), duel.spectators()).append(" ").append(watch), false);
                    }
                    return list.size();
                }))
                .then(Commands.literal("spectate")
                        .then(Commands.argument("player", EntityArgument.player()).executes(ctx -> reply(ctx.getSource(),
                                DuelManager.get().spectatePlayer(ctx.getSource().getPlayerOrException(),
                                        EntityArgument.getPlayer(ctx, "player")))))));
    }

    /** {@code /ygo duel bot [beginner|confirmed|expert|master]} : duel d'entraînement contre le bot (Confirmé par défaut). */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> botCommand() {
        var bot = Commands.literal("bot").executes(ctx -> reply(ctx.getSource(),
                DuelManager.get().startBotDuel(ctx.getSource().getPlayerOrException())));
        for (var level : com.ygocraft.core.duel.BotDifficulty.values())
            bot.then(Commands.literal(level.name().toLowerCase(java.util.Locale.ROOT)).executes(ctx -> reply(ctx.getSource(),
                    DuelManager.get().startBotDuel(ctx.getSource().getPlayerOrException(), "Bot", level))));
        return bot;
    }

    /** {@code key == null} = succès silencieux ; sinon message traduisible (succès ou erreur selon le préfixe). */
    private static int reply(CommandSourceStack src, String key) {
        if (key == null) return 1;
        if (key.contains(".error.")) {
            src.sendFailure(Component.translatable(key));
            return 0;
        }
        src.sendSuccess(() -> Component.translatable(key), false);
        return 1;
    }
}
