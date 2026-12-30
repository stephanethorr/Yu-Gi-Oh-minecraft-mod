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
 *   <li>{@code /ygo duel bot [beginner|confirmed|expert|master|legend]} : duel contre le bot, au niveau choisi ;</li>
 *   <li>{@code /ygo duel <joueur>} : défie un joueur, qui accepte avec {@code /ygo accept} ;</li>
 *   <li>{@code /ygo spectate <joueur>} : observe le duel d'un joueur (à moins de {@code duel.spectator_range} blocs) ;</li>
 *   <li>{@code /ygo duels} : liste des duels en cours, avec un bouton [Regarder] ;</li>
 *   <li>{@code /ygo binder [joueurs]} (opérateurs) : donne un Classeur, à soi ou aux joueurs visés ;</li>
 *   <li>{@code /ygo config} (opérateurs) : réglages de server.json, modifiables en direct ;</li>
 *   <li>{@code /ygo duelist} (opérateurs) : fait venir un duelliste errant ;</li>
 *   <li>{@code /ygo admin cards|points …} (opérateurs) : voir {@link #adminCommand()}.</li>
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
        d.register(Commands.literal("unduel")                              // débloquer un joueur resté « en duel » (= forfait)
                .executes(ctx -> unduel(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player())
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(ctx -> unduel(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))));
        d.register(Commands.literal("ygo")
                .then(tutorialCommand())                                   // duels guidés, jamais obligatoires
                .then(com.ygocraft.mod.replay.ReplayService.command())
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
                .then(Commands.literal("config")                           // écran des réglages du serveur (opérateurs)
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(ctx -> {
                            com.ygocraft.mod.config.ConfigService.open(ctx.getSource().getPlayerOrException());
                            return 1;
                        })
                        .then(banTypeCommand("ban", true))
                        .then(banTypeCommand("unban", false)))
                .then(Commands.literal("deck")                             // partage de decks
                        .then(Commands.literal("share").then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> reply(ctx.getSource(), com.ygocraft.mod.collection.DeckShareService.share(
                                        ctx.getSource().getPlayerOrException(), EntityArgument.getPlayer(ctx, "player"))))))
                        .then(Commands.literal("accept").then(Commands.argument("token", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .executes(ctx -> reply(ctx.getSource(), com.ygocraft.mod.collection.DeckShareService.accept(
                                        ctx.getSource().getPlayerOrException(),
                                        com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "token"))))))
                        .then(Commands.literal("import").then(Commands.argument("code", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                                .executes(ctx -> reply(ctx.getSource(), com.ygocraft.mod.collection.DeckShareService.importCode(
                                        ctx.getSource().getPlayerOrException(),
                                        com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "code")))))))
                .then(adminCommand())                                       // dons (opérateurs)
                .then(Commands.literal("merchant")                         // Marchand de boosters (opérateurs)
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            var m = com.ygocraft.mod.entity.YgoEntities.spawnMerchant(p.level(), p.blockPosition(),
                                    p.getYRot() + 180f, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                            return reply(ctx.getSource(), m == null ? "ygocraft.merchant.failed" : "ygocraft.merchant.spawned");
                        }))
                .then(Commands.literal("career").executes(ctx -> {          // carrière solo (facultative)
                    com.ygocraft.mod.career.CareerService.open(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("duelist")                          // duelliste errant (opérateurs)
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            var duelist = com.ygocraft.mod.entity.YgoEntities.spawnDuelist(p.level(), p.blockPosition(),
                                    p.getYRot() + 180f, net.minecraft.world.entity.EntitySpawnReason.COMMAND, null, null);
                            return reply(ctx.getSource(), duelist == null ? "ygocraft.duelist.failed" : "ygocraft.duelist.spawned");
                        }))
                .then(Commands.literal("shadow")                           // Royaume des ombres : comment sortir / sortir
                        .executes(ctx -> reply(ctx.getSource(),
                                com.ygocraft.mod.shadow.ShadowRealm.explain(ctx.getSource().getPlayerOrException())))
                        .then(Commands.literal("leave").executes(ctx -> reply(ctx.getSource(),
                                com.ygocraft.mod.shadow.ShadowRealm.leave(ctx.getSource().getPlayerOrException())))))
                .then(Commands.literal("binder")                           // donner un Classeur : soi ou des joueurs (opérateurs)
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(ctx -> giveBinders(ctx.getSource(), java.util.List.of(ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> giveBinders(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets")))))
                .then(Commands.literal("trade")                            // échange de cartes / monnaie
                        .then(Commands.literal("accept").executes(ctx -> reply(ctx.getSource(),
                                com.ygocraft.mod.trade.TradeManager.get().accept(ctx.getSource().getPlayerOrException()))))
                        .then(Commands.argument("player", EntityArgument.player()).executes(ctx -> reply(ctx.getSource(),
                                com.ygocraft.mod.trade.TradeManager.get().invite(ctx.getSource().getPlayerOrException(),
                                        EntityArgument.getPlayer(ctx, "player"))))))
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

    /** {@code /ygo tutorial} : la liste cliquable des leçons ; {@code /ygo tutorial <leçon>} : en lance une. */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> tutorialCommand() {
        var root = Commands.literal("tutorial").executes(ctx -> {
            ctx.getSource().sendSuccess(() -> Component.translatable("ygocraft.tutorial.list",
                    com.ygocraft.core.tutorial.Tutorial.REWARD), false);
            for (var lesson : com.ygocraft.core.tutorial.Tutorial.Lesson.values()) {
                Component start = Component.translatable("ygocraft.tutorial.start").withStyle(st -> st.withColor(0x55FF55)
                        .withUnderlined(true).withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("ygo tutorial " + lesson.id())));
                ctx.getSource().sendSuccess(() -> Component.translatable(lesson.nameKey()).append(" ").append(start), false);
            }
            return 1;
        });
        root.then(Commands.literal("next").executes(ctx -> {              // bouton de l'inventaire
            ServerPlayer p = ctx.getSource().getPlayerOrException();
            var profile = com.ygocraft.mod.profile.ProfileManager.get().online(p.getUUID()).orElse(null);
            if (profile == null) return reply(ctx.getSource(), "ygocraft.command.error.profile_loading");
            var lesson = com.ygocraft.core.tutorial.Tutorial.next(profile);
            String error = lesson == null ? null : DuelManager.get().startTutorial(p, lesson);
            return error == null ? 1 : reply(ctx.getSource(), error);
        }));
        for (var lesson : com.ygocraft.core.tutorial.Tutorial.Lesson.values())
            root.then(Commands.literal(lesson.id()).executes(ctx -> {
                String error = DuelManager.get().startTutorial(ctx.getSource().getPlayerOrException(), lesson);
                return error == null ? 1 : reply(ctx.getSource(), error);
            }));
        return root;
    }

    /**
     * Commandes d'administration, réservées aux opérateurs (niveau « maître du jeu »), avec auto-complétion :
     * <ul>
     *   <li>{@code /ygo admin cards <joueurs> [extension]} : chaque carte (de tout le catalogue, ou d'une extension)
     *       débloquée sur le serveur, complétée à 3 exemplaires ;</li>
     *   <li>{@code /ygo admin card <joueurs> <id>} : un exemplaire d'une carte précise ;</li>
     *   <li>{@code /ygo admin points <joueurs> <montant>} : crédite la monnaie des boosters (solde plafonné par la config) ;</li>
     *   <li>{@code /ygo admin booster <joueurs> <nombre> <booster>} et {@code /ygo admin duel …} : voir docs/ADDONS.md ;</li>
 *   <li>{@code /ygo admin images download} : copie de secours de toutes les images sur le serveur.</li>
     * </ul>
     */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> adminCommand() {
        com.mojang.brigadier.suggestion.SuggestionProvider<CommandSourceStack> sets = (ctx, builder) ->
                net.minecraft.commands.SharedSuggestionProvider.suggest(com.ygocraft.core.profile.AdminGrants.setCodes(
                        com.ygocraft.mod.data.CardDataReloader.catalog()), builder);
        return Commands.literal("admin")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("shadow")
                        .then(Commands.literal("return")                 // sans joueur : soi-même
                                .executes(ctx -> reply(ctx.getSource(), com.ygocraft.mod.shadow.ShadowRealm
                                        .adminReturn(ctx.getSource().getPlayerOrException())))
                                .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> reply(ctx.getSource(), com.ygocraft.mod.shadow.ShadowRealm
                                        .adminReturn(EntityArgument.getPlayer(ctx, "player"))))))
                        .then(Commands.literal("send")
                                .executes(ctx -> reply(ctx.getSource(), com.ygocraft.mod.shadow.ShadowRealm
                                        .send(ctx.getSource().getPlayerOrException()) ? null : "ygocraft.shadow.error.cannot_send"))
                                .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> reply(ctx.getSource(), com.ygocraft.mod.shadow.ShadowRealm
                                        .send(EntityArgument.getPlayer(ctx, "player")) ? null : "ygocraft.shadow.error.cannot_send")))))
                .then(Commands.literal("cards")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> giveCards(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"), null))
                                .then(Commands.argument("set", com.mojang.brigadier.arguments.StringArgumentType.word()).suggests(sets)
                                        .executes(ctx -> giveCards(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"),
                                                com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "set"))))))
                .then(Commands.literal("card")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("id", com.mojang.brigadier.arguments.LongArgumentType.longArg(1))
                                        .executes(ctx -> giveCard(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"),
                                                com.mojang.brigadier.arguments.LongArgumentType.getLong(ctx, "id"))))))
                .then(Commands.literal("points")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("amount", com.mojang.brigadier.arguments.LongArgumentType.longArg(1,
                                                com.ygocraft.core.profile.AdminGrants.MAX_POINTS))
                                        .executes(ctx -> givePoints(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"),
                                                com.mojang.brigadier.arguments.LongArgumentType.getLong(ctx, "amount"))))))
                .then(Commands.literal("booster")                          // booster scellé dans l'inventaire
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("count", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,
                                                com.ygocraft.core.profile.ProfileGrants.MAX_BOOSTERS_PER_GRANT))
                                        .then(Commands.argument("booster", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                                                .suggests((ctx, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                        com.ygocraft.mod.api.YgoApi.get().giveableBoosters().stream()
                                                                .map(com.ygocraft.core.booster.BoosterDefinition::id), b))
                                                .executes(ctx -> giveBoosters(ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"),
                                                        com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "booster"),
                                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "count")))))))
                .then(adminDuelCommand())
                .then(Commands.literal("images").then(Commands.literal("download")
                        .executes(ctx -> reply(ctx.getSource(), com.ygocraft.mod.images.ServerImages.startPrefetch(ctx.getSource())))));
    }

    private static int giveCards(CommandSourceStack src, java.util.Collection<ServerPlayer> targets, String set) {
        var incomplete = com.ygocraft.mod.data.CardDataReloader.incompleteSets();
        if (set != null && incomplete.stream().anyMatch(s -> s.equalsIgnoreCase(set.trim())))
            return reply(src, "ygocraft.admin.error.set_incomplete");          // pas encore entièrement scriptée
        var ids = com.ygocraft.core.profile.AdminGrants.cards(com.ygocraft.mod.data.CardDataReloader.catalog(), set, incomplete,
                com.ygocraft.mod.config.ServerConfigLoader.unlockPolicy());
        if (ids.isEmpty()) return reply(src, set != null && com.ygocraft.core.profile.AdminGrants.cards(
                com.ygocraft.mod.data.CardDataReloader.catalog(), set).isEmpty()
                ? "ygocraft.admin.error.unknown_set" : "ygocraft.admin.error.set_locked");
        int done = 0;
        for (ServerPlayer target : targets) {
            var profile = com.ygocraft.mod.profile.ProfileManager.get().online(target.getUUID()).orElse(null);
            if (profile == null) {
                src.sendFailure(Component.translatable("ygocraft.admin.error.profile_loading", target.getDisplayName()));
                continue;
            }
            int added = com.ygocraft.core.profile.AdminGrants.topUp(profile, ids, com.ygocraft.core.profile.AdminGrants.COPIES);
            com.ygocraft.mod.YgoCraftMod.LOG.info("Admin {}: cards x{} ({}) to {}: +{} copies", src.getTextName(),
                    com.ygocraft.core.profile.AdminGrants.COPIES, set == null ? "all" : set, target.getName().getString(), added);
            src.sendSuccess(() -> Component.translatable("ygocraft.admin.cards.done", target.getDisplayName(), ids.size(), added), true);
            if (target != src.getPlayer())
                target.sendSystemMessage(Component.translatable("ygocraft.admin.cards.received", ids.size(), added));
            done++;
        }
        return done;
    }

    private static int giveCard(CommandSourceStack src, java.util.Collection<ServerPlayer> targets, long id) {
        var card = com.ygocraft.mod.data.CardDataReloader.catalog().find(id).orElse(null);
        if (card == null) return reply(src, "ygocraft.admin.error.unknown_card");
        int done = 0;
        for (ServerPlayer target : targets) {
            var profile = com.ygocraft.mod.profile.ProfileManager.get().online(target.getUUID()).orElse(null);
            if (profile == null) {
                src.sendFailure(Component.translatable("ygocraft.admin.error.profile_loading", target.getDisplayName()));
                continue;
            }
            profile.lock().lock();
            try { profile.addCards(id, 1); } finally { profile.lock().unlock(); }
            com.ygocraft.mod.YgoCraftMod.LOG.info("Admin {}: card {} to {}", src.getTextName(), id, target.getName().getString());
            src.sendSuccess(() -> Component.translatable("ygocraft.admin.card.done", target.getDisplayName(), card.name()), true);
            if (target != src.getPlayer())
                target.sendSystemMessage(Component.translatable("ygocraft.admin.card.received", card.name()));
            done++;
        }
        return done;
    }

    /**
     * {@code /ygo admin duel <joueur> bot [niveau]} et {@code /ygo admin duel <joueur> <adversaire>} : lance le duel sans
     * invitation (fonctions de datapack, blocs de commande). Entre joueurs : decks actifs, sans récompense ordinaire.
     */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> adminDuelCommand() {
        var bot = Commands.literal("bot").executes(ctx -> reply(ctx.getSource(),
                DuelManager.get().startBotDuel(EntityArgument.getPlayer(ctx, "player"))));
        for (var level : com.ygocraft.core.duel.BotDifficulty.values())
            bot.then(Commands.literal(level.name().toLowerCase(java.util.Locale.ROOT)).executes(ctx -> reply(ctx.getSource(),
                    DuelManager.get().startBotDuel(EntityArgument.getPlayer(ctx, "player"), "Bot", level))));
        return Commands.literal("duel").then(Commands.argument("player", EntityArgument.player())
                .then(bot)
                .then(Commands.argument("opponent", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer a = EntityArgument.getPlayer(ctx, "player"), b = EntityArgument.getPlayer(ctx, "opponent");
                    var api = com.ygocraft.mod.api.YgoApi.get();
                    var deckA = api.activeDeck(a.getUUID()).orElse(null);
                    var deckB = api.activeDeck(b.getUUID()).orElse(null);
                    if (deckA == null || deckB == null) {
                        ctx.getSource().sendFailure(Component.translatable("ygocraft.admin.error.no_active_deck",
                                (deckA == null ? a : b).getDisplayName()));
                        return 0;
                    }
                    return reply(ctx.getSource(), api.startDuel(new com.ygocraft.mod.api.YgoApi.DuelRequest(
                            a.getUUID(), b.getUUID(), deckA, deckB, 0, -1, false, "command")).errorKey());
                })));
    }

    private static int giveBoosters(CommandSourceStack src, java.util.Collection<ServerPlayer> targets, String id, int count) {
        int done = 0;
        for (ServerPlayer target : targets) {
            if (!com.ygocraft.mod.api.YgoApi.get().giveSealedBooster(target, id, count))
                return reply(src, "ygocraft.admin.error.booster_unavailable");
            src.sendSuccess(() -> Component.translatable("ygocraft.admin.booster.done", target.getDisplayName(), count, id), true);
            done++;
        }
        return done;
    }

    private static int giveBinders(CommandSourceStack src, java.util.Collection<ServerPlayer> targets) {
        for (ServerPlayer target : targets) {
            var binder = new net.minecraft.world.item.ItemStack(com.ygocraft.mod.item.YgoItems.BINDER);
            Component name = binder.getDisplayName();
            if (!target.getInventory().add(binder))                                  // inventaire plein : à ses pieds
                target.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(target.level(), target.getX(), target.getY(), target.getZ(), binder));
            src.sendSuccess(() -> Component.translatable("commands.give.success.single", 1, name, target.getDisplayName()), true);
        }
        return targets.size();
    }

    private static int givePoints(CommandSourceStack src, java.util.Collection<ServerPlayer> targets, long amount) {
        int done = 0;
        for (ServerPlayer target : targets) {
            if (com.ygocraft.mod.profile.ProfileManager.get().online(target.getUUID()).isEmpty()) {
                src.sendFailure(Component.translatable("ygocraft.admin.error.profile_loading", target.getDisplayName()));
                continue;
            }
            long added = com.ygocraft.mod.profile.EconomyService.reward(target.getUUID(), amount, "ygocraft.economy.reward.admin");
            String currency = com.ygocraft.mod.profile.EconomyService.currencyName(src.getPlayer());
            src.sendSuccess(() -> Component.translatable("ygocraft.admin.points.done", target.getDisplayName(), added, currency), true);
            done++;
        }
        return done;
    }

    /** {@code /ygo config ban|unban <type>} : interdit ou réautorise un type de monstres dans les decks. */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> banTypeCommand(String name, boolean ban) {
        var node = Commands.literal(name);
        for (var type : com.ygocraft.core.config.ServerConfig.BANNABLE_TYPES)
            node.then(Commands.literal(type.name().toLowerCase(java.util.Locale.ROOT))
                    .executes(ctx -> com.ygocraft.mod.config.ConfigService.banType(ctx.getSource(), type, ban)));
        return node;
    }

    /** {@code /ygo duel bot [beginner|confirmed|expert|master|legend]} : duel d'entraînement contre le bot (Confirmé par défaut). */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> botCommand() {
        var bot = Commands.literal("bot").executes(ctx -> reply(ctx.getSource(),
                DuelManager.get().startBotDuel(ctx.getSource().getPlayerOrException())));
        for (var level : com.ygocraft.core.duel.BotDifficulty.values())
            bot.then(Commands.literal(level.name().toLowerCase(java.util.Locale.ROOT)).executes(ctx -> reply(ctx.getSource(),
                    DuelManager.get().startBotDuel(ctx.getSource().getPlayerOrException(), "Bot", level))));
        return bot;
    }

    /** {@code key == null} = succès silencieux ; sinon message traduisible (succès ou erreur selon le préfixe). */
    private static int unduel(CommandSourceStack src, ServerPlayer target) {
        return reply(src, DuelManager.get().unduel(target) ? "ygocraft.command.unduel.done" : "ygocraft.command.error.not_in_duel");
    }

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
