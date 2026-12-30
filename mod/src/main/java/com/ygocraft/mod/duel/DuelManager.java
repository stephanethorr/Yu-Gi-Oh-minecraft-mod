package com.ygocraft.mod.duel;

import com.ygocraft.core.duel.DuelSession;
import com.ygocraft.core.duel.DuelSession.Outbound;
import com.ygocraft.core.duel.BotDifficulty;
import com.ygocraft.core.duel.DuelBot;
import com.ygocraft.core.duel.SimpleBot;
import com.ygocraft.core.duel.TestDecks;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.engine.DuelConfig;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardRepository;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.data.CardDataReloader;
import com.ygocraft.mod.network.YgoNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Duels actifs du serveur. Thread serveur uniquement. Coût par tick : une comparaison par duel
 * (+ un coup de bot au plus). Utilisé par les commandes de test, puis par la Table de duel et le Duel Disk.
 */
public final class DuelManager {
    private static final DuelManager INSTANCE = new DuelManager();
    private static final int BOT_DELAY_TICKS = 15;          // le bot « réfléchit » 0,75 s : lisible à l'écran
    private static final int CHALLENGE_TTL_TICKS = 30 * 20;      // 30 s pour accepter

    public static DuelManager get() { return INSTANCE; }

    /** {@code disk} = défi lancé au Duel Disk : la règle de proximité s'applique pendant tout le duel. */
    private record Challenge(UUID from, long expiresAt, boolean disk) {}

    /** Duel au Duel Disk en cours : portée, point de départ, et depuis quand ils sont hors de portée. */
    private static final class RangeWatch {
        final int range;
        final net.minecraft.world.phys.Vec3 start;
        long outSince = -1;
        RangeWatch(int range, net.minecraft.world.phys.Vec3 start) { this.range = range; this.start = start; }
    }

    private final Map<String, RangeWatch> rangeWatched = new HashMap<>();

    /** Duel au Duel Disk (2v2) : les joueurs doivent rester à portée les uns des autres (point de départ = leur centre). */
    public void watchRange(String duelId, List<ServerPlayer> players) {
        int range = com.ygocraft.mod.config.ServerConfigLoader.get().duel().duelDiskMaxRange();
        net.minecraft.world.phys.Vec3 center = net.minecraft.world.phys.Vec3.ZERO;
        for (ServerPlayer p : players) center = center.add(p.position());
        rangeWatched.put(duelId, new RangeWatch(range, center.scale(1.0 / players.size())));
    }

    private final Map<String, DuelSession> duels = new HashMap<>();
    private final Map<UUID, String> duelOf = new HashMap<>();          // duellistes ET spectateurs
    private final Map<String, UUID> botOf = new HashMap<>();           // duelId → uuid du bot
    private final Map<String, UUID[]> seatsOf = new HashMap<>();       // duelId → {joueur 0, joueur 1}
    private final Map<UUID, net.minecraft.world.phys.Vec3> spectatorAnchor = new HashMap<>();   // spectateur → Table observée
    private final java.util.Set<UUID> remoteViewers = new java.util.HashSet<>();   // spectateurs sans limite de distance (API)
    private final Map<UUID, Long> reconnectDeadline = new HashMap<>();   // duelliste déconnecté → fin du délai de grâce (tick)
    private final Map<String, Long> botNextMove = new HashMap<>();
    private final Map<String, DuelBot> botAi = new HashMap<>();
    private final Map<String, com.ygocraft.core.millennium.MillenniumTally> tallies = new HashMap<>();   // objets du Millénium         // duelId → IA du bot (niveau)
    private final java.util.Set<String> wanderingDuels = new java.util.HashSet<>();   // duels contre un duelliste errant
    private final java.util.Map<String, com.ygocraft.core.biome.BiomeRules.Pick> biomeDuels = new java.util.HashMap<>();
    private final java.util.Set<String> guardianDuels = new java.util.HashSet<>();   // contre le Gardien des ombres
    private final java.util.Set<String> noRewards = new java.util.HashSet<>();        // duels organisés sans récompenses
    private final Map<String, com.ygocraft.core.tutorial.Tutorial.Lesson> tutorials = new HashMap<>();   // duels guidés
    private final Map<UUID, Challenge> challenges = new HashMap<>();   // cible → défi reçu
    private MinecraftServer server;
    private CardRepository cards = id -> Optional.empty();

    private DuelManager() {}

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(INSTANCE::tick);
        com.ygocraft.mod.replay.ReplayService.init();
        ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> INSTANCE.onDisconnect(listener.getPlayer()));
        ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> INSTANCE.onJoin(listener.getPlayer()));
        com.ygocraft.mod.api.YgoEvents.PROFILE_READY.register(DuelManager::sendTutorialState);
    }

    public void setCardRepository(CardRepository repository) { this.cards = repository; }

    public boolean isBusy(UUID player) { return duelOf.containsKey(player); }

    /** Duels non terminés (hologrammes). */
    java.util.List<DuelSession> sessions() { return duels.values().stream().filter(s -> !s.isClosed()).toList(); }
    /** {joueur 0, joueur 1} du duel, ou null. */
    UUID[] seats(String duelId) { return seatsOf.get(duelId); }

    // ------------------------------------------------------------------ démarrage

    public String challenge(ServerPlayer from, ServerPlayer to) {
        if (from == to) return "ygocraft.command.error.self";
        if (isBusy(from.getUUID())) return "ygocraft.challenge.error.you_in_duel";
        if (isBusy(to.getUUID())) return "ygocraft.command.error.busy";
        if (!readiness(from, true).canDuel()) return "ygocraft.deck.error.duel_refused";   // on prévient avant d'envoyer le défi
        long now = from.level().getServer().getTickCount();
        challenges.put(to.getUUID(), new Challenge(from.getUUID(), now + CHALLENGE_TTL_TICKS, false));
        to.sendSystemMessage(Component.translatable("ygocraft.command.challenge_received", from.getName()));
        if (!readiness(to, false).canDuel()) to.sendSystemMessage(Component.translatable("ygocraft.deck.warn_before_accept"));
        return "ygocraft.command.challenge_sent";
    }

    /** Défi au Duel Disk : seulement à courte portée (config {@code duel.duel_disk_max_range}, 10 à 20 blocs). */
    public String challengeWithDisk(ServerPlayer from, ServerPlayer to) { return challengeWithDisk(from, to, false); }

    /** @param viaScreen true = la cible reçoit un écran de proposition (touche « Défier ») au lieu d'un message de chat */
    public String challengeWithDisk(ServerPlayer from, ServerPlayer to, boolean viaScreen) {
        int range = com.ygocraft.mod.config.ServerConfigLoader.get().duel().duelDiskMaxRange();
        if (from == to) return "ygocraft.command.error.self";
        if (from.level() != to.level() || from.distanceTo(to) > range) {
            from.sendSystemMessage(Component.translatable("ygocraft.disk.error.too_far", to.getName(), range));
            return "ygocraft.disk.error.refused";
        }
        // un duel à la fois : ni envoyer ni recevoir de défi pendant un duel (spectateurs compris)
        if (isBusy(from.getUUID())) return "ygocraft.challenge.error.you_in_duel";
        if (isBusy(to.getUUID())) return "ygocraft.challenge.error.target_in_duel";
        if (!readiness(from, true).canDuel()) return "ygocraft.deck.error.duel_refused";   // on prévient avant d'envoyer le défi
        long now = from.level().getServer().getTickCount();
        challenges.put(to.getUUID(), new Challenge(from.getUUID(), now + CHALLENGE_TTL_TICKS, true));
        if (viaScreen) {
            com.ygocraft.mod.network.YgoNetworking.send(to, new com.ygocraft.core.protocol.Message.ChallengeOffer(
                    from.getName().getString(), com.ygocraft.core.protocol.Message.ChallengeKind.DUEL, CHALLENGE_TTL_TICKS / 20));
            if (!readiness(to, false).canDuel()) to.sendSystemMessage(Component.translatable("ygocraft.deck.warn_before_accept"));
            return "ygocraft.command.challenge_sent";
        }
        // message avec un bouton cliquable [Accepter]
        Component accept = Component.translatable("ygocraft.disk.accept_button").withStyle(s -> s.withColor(0x55FF55)
                .withUnderlined(true).withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("ygo accept")));
        to.sendSystemMessage(Component.translatable("ygocraft.disk.challenge_received", from.getName()).append(" ").append(accept));
        if (!readiness(to, false).canDuel()) to.sendSystemMessage(Component.translatable("ygocraft.deck.warn_before_accept"));
        return "ygocraft.command.challenge_sent";
    }

    /** Refuse le défi reçu. @return l'UUID de celui qui défiait, ou null s'il n'y en avait pas */
    public UUID decline(ServerPlayer player) {
        Challenge c = challenges.remove(player.getUUID());
        return c == null ? null : c.from();
    }

    public String accept(ServerPlayer player) {
        MinecraftServer srv = player.level().getServer();
        Challenge c = challenges.remove(player.getUUID());
        if (c == null || srv.getTickCount() > c.expiresAt()) return "ygocraft.command.error.no_challenge";
        ServerPlayer from = srv.getPlayerList().getPlayer(c.from());
        if (from == null || isBusy(from.getUUID()) || isBusy(player.getUUID())) return "ygocraft.command.error.busy";
        int range = com.ygocraft.mod.config.ServerConfigLoader.get().duel().duelDiskMaxRange();
        if (c.disk() && (from.level() != player.level() || from.distanceTo(player) > range)) {
            player.sendSystemMessage(Component.translatable("ygocraft.disk.error.too_far", from.getName(), range));
            return "ygocraft.disk.error.refused";
        }
        String[] error = new String[1];
        String id = startBetween(from, player, error);
        if (id == null) return error[0];
        if (c.disk()) rangeWatched.put(id, new RangeWatch(range, from.position().add(player.position()).scale(0.5)));
        return null;
    }

    /**
     * Lance un duel entre deux joueurs avec leurs decks actifs (validés à nouveau).
     * @return l'identifiant du duel, ou {@code null} (la clé d'erreur est mise dans {@code error[0]})
     */
    public String startBetween(ServerPlayer from, ServerPlayer to, String[] error) {
        if (isBusy(from.getUUID()) || isBusy(to.getUUID())) { error[0] = "ygocraft.command.error.busy"; return null; }
        if (!hasCards()) { error[0] = "ygocraft.command.error.no_cards"; return null; }
        SplittableRandom rng = new SplittableRandom();
        DuelDeck deckFrom = deckFor(from, rng), deckTo = deckFor(to, rng);
        if (deckFrom == null) {
            to.sendSystemMessage(Component.translatable("ygocraft.deck.error.opponent_invalid", from.getName()));
            error[0] = "ygocraft.deck.error.duel_refused";
            return null;
        }
        if (deckTo == null) {
            from.sendSystemMessage(Component.translatable("ygocraft.deck.error.opponent_invalid", to.getName()));
            error[0] = "ygocraft.deck.error.duel_refused";
            return null;
        }
        return start(from.level().getServer(), from.getUUID(), from.getName().getString(), to.getUUID(),
                to.getName().getString(), deckFrom, deckTo, false);
    }

    // ------------------------------------------------------------------ duels organisés (API)

    /** Duel demandé par un add-on : decks fournis et revérifiés (jamais de deck de prêt), aucune distance imposée. */
    public com.ygocraft.mod.api.YgoApi.DuelStart startOrganized(com.ygocraft.mod.api.YgoApi.DuelRequest r, boolean ignoreBanlist) {
        if (r == null || r.player0() == null || r.player1() == null || r.startingLp() < 0
                || r.firstPlayer() < -1 || r.firstPlayer() > 1) return refused("ygocraft.api.error.bad_request");
        if (r.player0().equals(r.player1())) return refused("ygocraft.command.error.self");
        if (!hasCards()) return refused("ygocraft.command.error.no_cards");
        ServerPlayer p0 = server == null ? null : server.getPlayerList().getPlayer(r.player0());
        ServerPlayer p1 = server == null ? null : server.getPlayerList().getPlayer(r.player1());
        if (p0 == null || p1 == null) return refused("ygocraft.api.error.player_offline");
        var profiles = com.ygocraft.mod.profile.ProfileManager.get();
        if (profiles.online(r.player0()).isEmpty() || profiles.online(r.player1()).isEmpty())
            return refused("ygocraft.command.error.profile_loading");
        // un duel terminé mais pas encore libéré (écouteur DUEL_ENDED) ne compte pas : on peut enchaîner la manche suivante
        if (isPlayingOrWatching(r.player0()) || isPlayingOrWatching(r.player1())) return refused("ygocraft.command.error.busy");
        if (r.deck0() == null || r.deck1() == null) return refused("ygocraft.api.error.no_deck");
        var api = com.ygocraft.mod.api.YgoApi.get();
        var problems0 = api.validateDeck(r.player0(), r.deck0(), ignoreBanlist);
        var problems1 = api.validateDeck(r.player1(), r.deck1(), ignoreBanlist);
        if (!problems0.isEmpty() || !problems1.isEmpty())
            return new com.ygocraft.mod.api.YgoApi.DuelStart(null, "ygocraft.deck.error.duel_refused", problems0, problems1);
        int lp = r.startingLp() > 0 ? r.startingLp() : com.ygocraft.mod.config.ServerConfigLoader.get().duel().startingLp();
        String id = start(server, r.player0(), p0.getName().getString(), r.player1(), p1.getName().getString(),
                new DuelDeck(r.deck0().main(), r.deck0().extra()), new DuelDeck(r.deck1().main(), r.deck1().extra()),
                false, null, lp, r.firstPlayer(), r.normalRewards());
        YgoCraftMod.LOG.info("Organized duel {} (tag {})", id, r.tag());
        return new com.ygocraft.mod.api.YgoApi.DuelStart(id, null, List.of(), List.of());
    }

    /** Comme {@link #startOrganized}, en 2 contre 2. */
    public com.ygocraft.mod.api.YgoApi.TagDuelStart startOrganizedTag(com.ygocraft.mod.api.YgoApi.TagDuelRequest r, boolean ignoreBanlist) {
        if (r == null || !isPair(r.team0()) || !isPair(r.team1()) || r.startingLp() < 0
                || r.firstTeam() < -1 || r.firstTeam() > 1) return refusedTag("ygocraft.api.error.bad_request");
        List<UUID> all = new java.util.ArrayList<>(r.team0());
        all.addAll(r.team1());
        if (new java.util.HashSet<>(all).size() != 4) return refusedTag("ygocraft.command.error.self");
        if (!hasCards()) return refusedTag("ygocraft.command.error.no_cards");
        List<ServerPlayer> players = new java.util.ArrayList<>();
        for (UUID u : all) {
            ServerPlayer p = server == null ? null : server.getPlayerList().getPlayer(u);
            if (p == null) return refusedTag("ygocraft.api.error.player_offline");
            players.add(p);
        }
        var profiles = com.ygocraft.mod.profile.ProfileManager.get();
        for (UUID u : all) if (profiles.online(u).isEmpty()) return refusedTag("ygocraft.command.error.profile_loading");
        for (UUID u : all) if (isPlayingOrWatching(u)) return refusedTag("ygocraft.command.error.busy");
        if (!isPair(r.decks0()) || !isPair(r.decks1())) return refusedTag("ygocraft.api.error.no_deck");
        List<com.ygocraft.core.deck.Deck> decks = new java.util.ArrayList<>(r.decks0());
        decks.addAll(r.decks1());
        var api = com.ygocraft.mod.api.YgoApi.get();
        Map<UUID, List<com.ygocraft.core.deck.DeckProblem>> problems = new HashMap<>();
        for (int i = 0; i < 4; i++) {
            var found = api.validateDeck(all.get(i), decks.get(i), ignoreBanlist);
            if (!found.isEmpty()) problems.put(all.get(i), found);
        }
        if (!problems.isEmpty())
            return new com.ygocraft.mod.api.YgoApi.TagDuelStart(null, "ygocraft.deck.error.duel_refused", problems);
        int lp = r.startingLp() > 0 ? r.startingLp() : com.ygocraft.mod.config.ServerConfigLoader.get().duel().startingLp();
        String id = startTeams(server, players.subList(0, 2), players.subList(2, 4),
                decks.stream().map(d -> new DuelDeck(d.main(), d.extra())).toList(), lp, r.firstTeam(), r.normalRewards());
        YgoCraftMod.LOG.info("Organized tag duel {} (tag {})", id, r.tag());
        return new com.ygocraft.mod.api.YgoApi.TagDuelStart(id, null, Map.of());
    }

    /** Liste de 2 éléments non nuls ({@code contains(null)} lève sur les listes immuables). */
    private static boolean isPair(List<?> list) {
        return list != null && list.size() == 2 && list.stream().allMatch(java.util.Objects::nonNull);
    }

    private static com.ygocraft.mod.api.YgoApi.TagDuelStart refusedTag(String errorKey) {
        return new com.ygocraft.mod.api.YgoApi.TagDuelStart(null, errorKey, Map.of());
    }

    private static com.ygocraft.mod.api.YgoApi.DuelStart refused(String errorKey) {
        return new com.ygocraft.mod.api.YgoApi.DuelStart(null, errorKey, List.of(), List.of());
    }

    /** Arrête un duel sans vainqueur ni récompense ; les joueurs sont libres dès le retour de cet appel. */
    public boolean cancel(String duelId, String reason) {
        DuelSession s = duelId == null ? null : duels.get(duelId);
        if (s == null || s.isClosed()) return false;
        boolean tutorial = tutorials.containsKey(duelId);
        dispatch(s.cancel());
        seatsOf.remove(duelId);
        release(s);
        duels.remove(duelId);
        YgoCraftMod.LOG.info("Duel {} cancelled ({})", duelId, reason);
        if (!tutorial) com.ygocraft.mod.api.YgoEvents.DUEL_ENDED.invoker().onEnd(duelId, null, DuelSession.REASON_CANCELLED);
        return true;
    }

    /** Duel qui compte pour les défis. */
    public record Counted(DuelSession session, boolean vsDuelist) {}

    /** Ce duel tant qu'il n'est pas libéré (dans {@code DUEL_ENDED}) ; vide s'il est annulé, d'entraînement ou sans récompense. */
    public Optional<Counted> countedDuel(String id) {
        DuelSession s = duels.get(id);
        boolean duelist = wanderingDuels.contains(id);
        if (s == null || noRewards.contains(id) || botOf.containsKey(id) && !duelist) return Optional.empty();
        return Optional.of(new Counted(s, duelist));
    }

    /** Le duel tant qu'il n'est pas libéré. */
    public Optional<DuelSession> session(String id) { return Optional.ofNullable(duels.get(id)); }

    /** Identifiant du duel que ce joueur JOUE (ni spectateur, ni duel terminé). */
    public Optional<String> playing(UUID player) {
        String id = duelOf.get(player);
        DuelSession s = id == null ? null : duels.get(id);
        return s != null && !s.isClosed() && s.seatOf(player) >= 0 ? Optional.of(id) : Optional.empty();
    }

    /**
     * Duel en 2 contre 2 (Table de duel, Duel Disk ; docs/TAG_DUEL.md). Chaque liste = 2 joueurs dans l'ordre de jeu.
     * Les 4 decks sont validés comme en 1v1.
     * @return l'identifiant du duel, ou {@code null} (clé d'erreur dans {@code error[0]})
     */
    public String startTag(List<ServerPlayer> team0, List<ServerPlayer> team1, String[] error) {
        List<ServerPlayer> all = new java.util.ArrayList<>(team0);
        all.addAll(team1);
        for (ServerPlayer p : all) if (isBusy(p.getUUID())) { error[0] = "ygocraft.command.error.busy"; return null; }
        if (!hasCards()) { error[0] = "ygocraft.command.error.no_cards"; return null; }
        SplittableRandom rng = new SplittableRandom();
        List<DuelDeck> decks = new java.util.ArrayList<>();
        for (ServerPlayer p : all) {
            DuelDeck d = deckFor(p, rng);
            if (d == null) {
                for (ServerPlayer o : all)
                    if (o != p) o.sendSystemMessage(Component.translatable("ygocraft.deck.error.opponent_invalid", p.getName()));
                error[0] = "ygocraft.deck.error.duel_refused";
                return null;
            }
            decks.add(d);
        }
        return startTeams(team0.getFirst().level().getServer(), team0, team1, decks,
                com.ygocraft.mod.config.ServerConfigLoader.get().duel().startingLp(), -1, true);
    }

    /** {@code decks} : les 2 de l'équipe 0 puis les 2 de l'équipe 1, déjà validés. */
    private String startTeams(MinecraftServer srv, List<ServerPlayer> team0, List<ServerPlayer> team1, List<DuelDeck> decks,
                              int startingLp, int firstTeam, boolean rewards) {
        List<ServerPlayer> all = new java.util.ArrayList<>(team0);
        all.addAll(team1);
        server = srv;
        String id = UUID.randomUUID().toString();
        long seed = ThreadLocalRandom.current().nextLong();
        var cfg = com.ygocraft.mod.config.ServerConfigLoader.get().duel();
        DuelConfig engineConfig = new DuelConfig(startingLp, cfg.startingHand(), false);
        DuelEngine engine = new DuelEngine(cards, YgoCraftMod.SCRIPTS, engineConfig, seed);
        List<UUID> ids0 = team0.stream().map(ServerPlayer::getUUID).toList(), ids1 = team1.stream().map(ServerPlayer::getUUID).toList();
        String name0 = team0.get(0).getName().getString() + " & " + team0.get(1).getName().getString();
        String name1 = team1.get(0).getName().getString() + " & " + team1.get(1).getName().getString();
        List<String> memberNames = all.stream().map(p -> p.getName().getString()).toList();
        com.ygocraft.mod.replay.ReplayService.started(id, seed, engineConfig);
        DuelSession session = new DuelSession(id, ids0, ids1, memberNames, engine,
                new DuelSession.Timeouts(cfg.turnTimeoutSeconds() * 20, cfg.responseTimeoutSeconds() * 20, 3));
        session.setAutoPassWhenNoResponse(cfg.autoPassNoResponse());
        var tally = new com.ygocraft.core.millennium.MillenniumTally();
        tallies.put(id, tally);
        session.setEventListener(ev -> {
            tally.accept(session, ev);
            com.ygocraft.mod.api.YgoEvents.DUEL_ACTION.invoker().onEvents(id, ev);
        });
        duels.put(id, session);
        for (ServerPlayer p : all) { stopRemote(p.getUUID()); duelOf.put(p.getUUID(), id); }
        seatsOf.put(id, new UUID[]{ids0.getFirst(), ids1.getFirst()});
        int first = firstTeam >= 0 ? firstTeam : ThreadLocalRandom.current().nextInt(2);
        if (!rewards) noRewards.add(id);
        dispatch(session.startTag(decks.subList(0, 2), decks.subList(2, 4), first, srv.getTickCount()));
        for (ServerPlayer p : all) sendSleeves(id, p.getUUID());
        YgoCraftMod.LOG.info("Tag duel {} started: {} vs {} (seed {})", id, name0, name1, seed);
        com.ygocraft.mod.api.YgoEvents.DUEL_STARTED.invoker().onStart(id, ids0.getFirst(), ids1.getFirst());
        return id;
    }

    /** Identifiant du duel où joue (ou regarde) ce joueur, ou {@code null}. */
    public String duelIdOf(UUID player) { return duelOf.get(player); }

    public boolean isRunning(String duelId) {
        DuelSession s = duelId == null ? null : duels.get(duelId);
        return s != null && !s.isClosed();
    }

    /** Observer un duel précis (Table de duel). */
    public String spectateDuel(ServerPlayer viewer, String duelId) { return spectateDuel(viewer, duelId, null); }

    /**
     * Observer un duel précis. {@code anchor} = position de la Table de duel (le spectateur doit rester à moins de
     * {@code duel.spectator_range} blocs) ; {@code null} = rester près des duellistes.
     */
    public String spectateDuel(ServerPlayer viewer, String duelId, net.minecraft.world.phys.Vec3 anchor) {
        DuelSession s = duels.get(duelId);
        if (s == null || s.isClosed()) return "ygocraft.command.error.not_in_duel";
        if (isBusy(viewer.getUUID())) return "ygocraft.command.error.busy";
        if (!inSpectatorRange(viewer, s, anchor)) return "ygocraft.duel.spectate.too_far";
        duelOf.put(viewer.getUUID(), duelId);
        if (anchor != null) spectatorAnchor.put(viewer.getUUID(), anchor);
        dispatch(s.addSpectator(viewer.getUUID(), viewer.level().getServer().getTickCount()));
        sendSleeves(s.id(), viewer.getUUID());
        return null;
    }

    /** API : comme {@link #spectateDuel}, sur le duel que joue {@code duelist}, sans aucune limite de distance. */
    public String spectateRemote(ServerPlayer viewer, UUID duelist) {
        String id = playing(duelist).orElse(null);
        if (id == null) return "ygocraft.command.error.not_in_duel";
        if (isPlayingOrWatching(viewer.getUUID())) return "ygocraft.command.error.busy";
        stopRemote(viewer.getUUID());
        remoteViewers.add(viewer.getUUID());
        duelOf.put(viewer.getUUID(), id);
        dispatch(duels.get(id).addSpectator(viewer.getUUID(), viewer.level().getServer().getTickCount()));
        sendSleeves(id, viewer.getUUID());
        return null;
    }

    /** Occupé pour un duel organisé : une observation à distance ne compte pas (elle sera interrompue). */
    private boolean isPlayingOrWatching(UUID player) {
        return !remoteViewers.contains(player) && isRunning(duelOf.get(player));
    }

    /** Fin d'une observation à distance : l'écran (ou le mini terrain) se ferme. Sans effet sinon. */
    private void stopRemote(UUID viewer) {
        if (!remoteViewers.remove(viewer)) return;
        DuelSession s = duels.get(duelOf.remove(viewer));
        if (s == null) return;
        s.removeSpectator(viewer);
        dispatch(List.of(new Outbound(viewer,
                new Message.DuelClosed(s.id(), -1, "ygocraft.duel.end." + DuelSession.REASON_CANCELLED))));
    }

    /** Duel Disk : duels en cours (1v1 et 2v2) que {@code viewer} peut regarder d'où il est (portée des spectateurs). */
    public List<Message.DiskDuel> watchable(ServerPlayer viewer) {
        List<Message.DiskDuel> out = new java.util.ArrayList<>();
        for (DuelSession s : duels.values())
            if (!s.isClosed() && s.seatOf(viewer.getUUID()) < 0 && !s.spectators().contains(viewer.getUUID())
                    && inSpectatorRange(viewer, s, null))
                out.add(new Message.DiskDuel(s.id(), s.names(), s.isTag(), s.engine().state().turnNumber()));
        return out;
    }

    /** Duels en cours (résumés publics) pour {@code /ygo duels}. */
    public List<DuelSession.Summary> running() {
        return duels.values().stream().filter(s -> !s.isClosed()).map(DuelSession::summary).toList();
    }

    /** Le spectateur est-il assez près (de la Table, sinon d'un des duellistes humains) ? */
    private boolean inSpectatorRange(ServerPlayer viewer, DuelSession s, net.minecraft.world.phys.Vec3 anchor) {
        int range = com.ygocraft.mod.config.ServerConfigLoader.get().duel().spectatorRange();
        if (anchor != null) return viewer.position().distanceTo(anchor) <= range;
        UUID[] seats = seatsOf.get(s.id());
        if (seats == null || server == null) return true;
        for (UUID u : seats) {
            ServerPlayer d = server.getPlayerList().getPlayer(u);
            if (d != null && d.level() == viewer.level() && d.distanceTo(viewer) <= range) return true;
        }
        return false;
    }

    /** 1x/s : un spectateur qui s'éloigne au-delà de {@code spectator_range} cesse d'observer. */
    private void checkSpectators(DuelSession s) {
        for (UUID u : s.spectators()) {
            ServerPlayer v = server.getPlayerList().getPlayer(u);
            if (v == null || remoteViewers.contains(u) || inSpectatorRange(v, s, spectatorAnchor.get(u))) continue;
            s.removeSpectator(u);
            duelOf.remove(u);
            spectatorAnchor.remove(u);
            YgoNetworking.send(v, new Message.DuelClosed(s.id(), -1, "ygocraft.duel.spectate.left_range"));
            v.sendSystemMessage(Component.translatable("ygocraft.duel.spectate.left_range"));
        }
    }

    public String startBotDuel(ServerPlayer player) { return startBotDuel(player, "Bot", BotDifficulty.CONFIRMED); }

    public String startBotDuel(ServerPlayer player, String botName) { return startBotDuel(player, botName, BotDifficulty.CONFIRMED); }

    /**
     * Duel contre le bot, qui porte le nom {@code botName} (duelliste errant) et joue au niveau {@code level} (annoncé
     * au joueur au début du duel). @return null si commencé, sinon clé d'erreur
     */
    public String startBotDuel(ServerPlayer player, String botName, BotDifficulty level) {
        return startBotDuel(player, botName, level, false);
    }

    /**
     * @param wandering duel contre un duelliste errant : deck selon son niveau ({@link com.ygocraft.core.duel.BotDecks})
     *                  et récompenses à la victoire ({@link com.ygocraft.core.economy.BotRewards}) ; sinon bot
     *                  d'entraînement (deck aléatoire, aucune récompense)
     */
    public String startBotDuel(ServerPlayer player, String botName, BotDifficulty level, boolean wandering) {
        return startBotDuel(player, botName, level, wandering, null);
    }

    /** @param biome thème de la région du duelliste errant (deck et carte gagnée), ou null */
    public String startBotDuel(ServerPlayer player, String botName, BotDifficulty level, boolean wandering,
                               com.ygocraft.core.biome.BiomeRules.Pick biome) {
        if (isBusy(player.getUUID())) return "ygocraft.command.error.busy";
        if (!hasCards()) return "ygocraft.command.error.no_cards";
        SplittableRandom rng = new SplittableRandom();
        DuelDeck deck = deckFor(player, rng);
        if (deck == null) return "ygocraft.deck.error.duel_refused";
        String id = start(player.level().getServer(), player.getUUID(), player.getName().getString(),
                UUID.randomUUID(), botName, deck, wandering ? botDeck(rng, level, biome) : randomDeck(rng), true, level);
        botAi.put(id, new DuelBot(level, rng.nextLong()));
        if (wandering) wanderingDuels.add(id);
        if (biome != null) biomeDuels.put(id, biome);
        player.sendSystemMessage(Component.translatable("ygocraft.bot.level_announce", botName,
                Component.translatable(level.translationKey())));
        return null;
    }

    /**
     * Duel de carrière : bot au deck de l'époque ({@code sets}), sans les récompenses ordinaires d'un duel (la carrière
     * donne les siennes, une fois par palier).
     */
    public com.ygocraft.mod.api.YgoApi.DuelStart startCareerDuel(ServerPlayer player, String botName, BotDifficulty level,
                                                                 java.util.function.Predicate<com.ygocraft.core.catalog.CardSetInfo> sets,
                                                                 long featured) {
        String error = isBusy(player.getUUID()) ? "ygocraft.command.error.busy" : !hasCards() ? "ygocraft.command.error.no_cards" : null;
        SplittableRandom rng = new SplittableRandom();
        DuelDeck deck = error == null ? deckFor(player, rng) : null;
        if (error == null && deck == null) error = "ygocraft.deck.error.duel_refused";
        if (error != null) return new com.ygocraft.mod.api.YgoApi.DuelStart(null, error, List.of(), List.of());
        DuelDeck theirs = com.ygocraft.core.duel.BotDecks.build(CardDataReloader.catalog(), YgoCraftMod.SCRIPTS, rng,
                sets, level, banlist()).deck();
        if (!theirs.main().contains(featured) && banlist().maxCopies(featured, 3) > 0) {   // la carte vedette annoncée
            var main = new java.util.ArrayList<>(theirs.main());
            main.set(0, featured);
            theirs = new DuelDeck(main, theirs.extra());
        }
        String id = start(player.level().getServer(), player.getUUID(), player.getName().getString(), UUID.randomUUID(), botName,
                deck, theirs, true, level, com.ygocraft.mod.config.ServerConfigLoader.get().duel().startingLp(), -1, false);
        botAi.put(id, new DuelBot(level, rng.nextLong()));
        player.sendSystemMessage(Component.translatable("ygocraft.bot.level_announce", botName,
                Component.translatable(level.translationKey())));
        return new com.ygocraft.mod.api.YgoApi.DuelStart(id, null, List.of(), List.of());
    }
    /**
     * Duel guidé (/ygo tutorial), à la demande du joueur seulement : deck imposé, adversaire scripté, sans délai,
     * récompense, progression ni événement d'API. « Abandonner » le quitte à tout moment. @return null ou clé d'erreur
     */
    public String startTutorial(ServerPlayer player, com.ygocraft.core.tutorial.Tutorial.Lesson lesson) {
        if (isBusy(player.getUUID())) return "ygocraft.command.error.busy";
        if (!hasCards()) return "ygocraft.command.error.no_cards";
        server = player.level().getServer();
        String id = UUID.randomUUID().toString();
        UUID me = player.getUUID(), bot = UUID.randomUUID();
        DuelEngine engine = lesson.engine(cards, YgoCraftMod.SCRIPTS, 1);
        DuelSession session = new DuelSession(id, me, bot, List.of(player.getName().getString(), "Prof"), engine,
                new DuelSession.Timeouts(3600 * 20, 3600 * 20, 3));
        session.setAutoPassWhenNoResponse(true);
        session.setSeatTag(1, lesson.tag());
        duels.put(id, session);
        stopRemote(me);
        duelOf.put(me, id);
        botOf.put(id, bot);
        seatsOf.put(id, new UUID[]{me, bot});
        tutorials.put(id, lesson);
        noRewards.add(id);
        dispatch(session.start(lesson.playerDeck(), lesson.opponentDeck(), 0, server.getTickCount()));
        sendSleeves(id, me);
        return null;
    }
    /** Duel contre le Gardien du Royaume des ombres : sans récompense, le gagner rend la liberté. */
    public String startGuardianDuel(ServerPlayer player, String name) {
        if (isBusy(player.getUUID())) return "ygocraft.command.error.busy";
        if (!hasCards()) return "ygocraft.command.error.no_cards";
        SplittableRandom rng = new SplittableRandom();
        DuelDeck deck = deckFor(player, rng);
        if (deck == null) return "ygocraft.deck.error.duel_refused";
        BotDifficulty level = BotDifficulty.LEGEND;
        String id = start(player.level().getServer(), player.getUUID(), player.getName().getString(),
                UUID.randomUUID(), name, deck, botDeck(rng, level, null), true, level);
        botAi.put(id, new DuelBot(level, rng.nextLong()));
        guardianDuels.add(id);
        noRewards.add(id);
        return null;
    }

    /** Niveau de l'IA du bot de ce duel (null si duel entre joueurs). */
    public BotDifficulty botLevel(String duelId) {
        DuelBot ai = botAi.get(duelId);
        return ai == null ? null : ai.level();
    }

    /** Abandon du duel en cours de ce joueur (s'il en a un). */
    public void forfeit(ServerPlayer player) {
        String id = duelOf.get(player.getUUID());
        DuelSession s = id == null ? null : duels.get(id);
        if (s != null) dispatch(s.forfeit(player.getUUID(), player.level().getServer().getTickCount()));
    }

    /**
     * {@code /unduel} : sort ce joueur de son duel (forfait s'il le joue) et le libère même si le duel est cassé ou
     * introuvable. {@code false} s'il n'était dans aucun duel.
     */
    public boolean unduel(ServerPlayer player) {
        UUID u = player.getUUID();
        challenges.remove(u);
        String id = duelOf.get(u);
        if (id == null) return false;
        DuelSession s = duels.get(id);
        try {
            if (remoteViewers.contains(u)) stopRemote(u);
            else if (s != null && s.seatOf(u) >= 0) {
                forfeit(player);
                if (!s.isClosed()) cancel(id, "unduel");
                else if (duels.get(id) == s) {
                    try { finishDuel(s); } finally { release(s); duels.remove(id); }
                }
            } else if (s != null) s.removeSpectator(u);
        } catch (RuntimeException e) {                     // duel cassé : on libère quand même tout le monde
            YgoCraftMod.LOG.error("Duel {} broken during /unduel", id, e);
            if (s != null) { seatsOf.remove(id); release(s); duels.remove(id); }
        }
        duelOf.remove(u);
        spectatorAnchor.remove(u);
        reconnectDeadline.remove(u);
        YgoNetworking.send(player, new Message.DuelClosed(id, -1, "ygocraft.duel.end." + DuelSession.REASON_CANCELLED));
        return true;
    }

    public String spectatePlayer(ServerPlayer viewer, ServerPlayer duelist) {
        String id = duelOf.get(duelist.getUUID());
        DuelSession s = id == null ? null : duels.get(id);
        if (s == null || s.seatOf(duelist.getUUID()) < 0) return "ygocraft.command.error.not_in_duel";
        if (!inSpectatorRange(viewer, s, null)) return "ygocraft.duel.spectate.too_far";
        if (isBusy(viewer.getUUID())) return "ygocraft.command.error.busy";
        duelOf.put(viewer.getUUID(), id);
        dispatch(s.addSpectator(viewer.getUUID(), viewer.level().getServer().getTickCount()));
        sendSleeves(s.id(), viewer.getUUID());
        return null;
    }

    /** Les decks DOIVENT avoir été validés ({@code DeckValidator}) avant l'appel. */
    private String start(MinecraftServer srv, UUID a, String nameA, UUID b, String nameB, DuelDeck deckA, DuelDeck deckB, boolean bot) {
        return start(srv, a, nameA, b, nameB, deckA, deckB, bot, null);
    }

    private String start(MinecraftServer srv, UUID a, String nameA, UUID b, String nameB, DuelDeck deckA, DuelDeck deckB, boolean bot,
                         BotDifficulty botLevel) {
        return start(srv, a, nameA, b, nameB, deckA, deckB, bot, botLevel,
                com.ygocraft.mod.config.ServerConfigLoader.get().duel().startingLp(), -1, true);
    }

    /** @param botLevel niveau du bot (place 1), affiché à côté de son nom sur l'écran de duel ; null entre joueurs */
    private String start(MinecraftServer srv, UUID a, String nameA, UUID b, String nameB, DuelDeck deckA, DuelDeck deckB, boolean bot,
                         BotDifficulty botLevel, int startingLp, int firstPlayer, boolean rewards) {
        server = srv;
        String id = UUID.randomUUID().toString();
        long seed = ThreadLocalRandom.current().nextLong();
        var cfg = com.ygocraft.mod.config.ServerConfigLoader.get().duel();
        DuelConfig engineConfig = new DuelConfig(startingLp, cfg.startingHand(), false);
        DuelEngine engine = new DuelEngine(cards, YgoCraftMod.SCRIPTS, engineConfig, seed);
        com.ygocraft.mod.replay.ReplayService.started(id, seed, engineConfig);
        DuelSession session = new DuelSession(id, a, b, List.of(nameA, nameB), engine,
                new DuelSession.Timeouts(cfg.turnTimeoutSeconds() * 20, cfg.responseTimeoutSeconds() * 20, 3));
        session.setAutoPassWhenNoResponse(cfg.autoPassNoResponse());
        var tally = new com.ygocraft.core.millennium.MillenniumTally();
        tallies.put(id, tally);
        session.setEventListener(ev -> {
            tally.accept(session, ev);
            com.ygocraft.mod.api.YgoEvents.DUEL_ACTION.invoker().onEvents(id, ev);
        });
        duels.put(id, session);
        stopRemote(a);
        stopRemote(b);
        duelOf.put(a, id);
        if (bot) botOf.put(id, b); else duelOf.put(b, id);
        seatsOf.put(id, new UUID[]{a, b});
        int first = firstPlayer >= 0 ? firstPlayer : ThreadLocalRandom.current().nextInt(2);   // pile ou face
        if (!rewards) noRewards.add(id);
        if (botLevel != null) session.setSeatTag(1, botLevel.translationKey());
        dispatch(session.start(deckA, deckB, first, srv.getTickCount()));
        sendSleeves(id, a);
        if (!bot) sendSleeves(id, b);
        YgoCraftMod.LOG.info("Duel {} started: {} vs {} (seed {})", id, nameA, nameB, seed);
        com.ygocraft.mod.api.YgoEvents.DUEL_STARTED.invoker().onStart(id, a, b);
        return id;
    }

    /**
     * Deck du joueur pour un duel : son deck actif s'il est valide ({@code DeckValidator} relancé à chaque duel :
     * la banlist ou les déblocages ont pu changer). Deck actif invalide → {@code null} et la liste détaillée des
     * problèmes lui est envoyée. Aucun deck actif → deck de prêt aléatoire (si {@code duel.allow_loaner_decks}).
     */
    private DuelDeck deckFor(ServerPlayer player, SplittableRandom rng) {
        var r = readiness(player, true);
        if (!r.canDuel()) return null;
        if (r.status() == com.ygocraft.core.duel.DuelReadiness.Status.LOANER) {
            player.sendSystemMessage(Component.translatable("ygocraft.deck.loaner"));
            return randomDeck(rng);
        }
        player.sendSystemMessage(Component.translatable("ygocraft.deck.using", r.deck().name()));
        return new DuelDeck(r.deck().main(), r.deck().extra());
    }

    /**
     * Vérification unique avant tout duel (commande, Duel Disk, Table, bot) : deck actif valide, ou deck de prêt si le
     * serveur l'autorise. En cas de refus, le joueur reçoit la liste détaillée des problèmes et où les corriger.
     * @param tellPlayer envoyer les messages d'explication au joueur
     */
    public com.ygocraft.core.duel.DuelReadiness.Result readiness(ServerPlayer player, boolean tellPlayer) {
        var profile = com.ygocraft.mod.profile.ProfileManager.get().online(player.getUUID()).orElse(null);
        boolean loaner = com.ygocraft.mod.config.ServerConfigLoader.get().duel().allowLoanerDecks();
        var r = com.ygocraft.core.duel.DuelReadiness.check(profile,
                com.ygocraft.mod.collection.DeckService.validator(player.getUUID()), loaner);
        if (tellPlayer) {
            switch (r.status()) {
                case INVALID -> {
                    com.ygocraft.mod.collection.DeckService.describe(r.deck(), r.problems()).forEach(player::sendSystemMessage);
                }
                case NO_ACTIVE_DECK -> player.sendSystemMessage(Component.translatable("ygocraft.deck.error.no_active_deck"));
                default -> { }
            }
        }
        return r;
    }

    private boolean hasCards() { return CardDataReloader.catalog().size() > 0; }

    /** Deck d'un duelliste errant : qualité selon son niveau, cartes des extensions débloquées seulement. */
    private DuelDeck botDeck(SplittableRandom rng, BotDifficulty level, com.ygocraft.core.biome.BiomeRules.Pick biome) {
        var unlock = com.ygocraft.mod.config.ServerConfigLoader.unlockPolicy();
        if (biome != null) return com.ygocraft.core.duel.BotDecks.build(CardDataReloader.catalog(), YgoCraftMod.SCRIPTS, rng,
                unlock::isSetUnlocked, level, banlist(), biome.theme()).deck();
        return com.ygocraft.core.duel.BotDecks.build(CardDataReloader.catalog(), YgoCraftMod.SCRIPTS, rng,
                unlock::isSetUnlocked, level, banlist()).deck();
    }

    private DuelDeck randomDeck(SplittableRandom rng) {
        // deck de prêt / du bot : seulement des cartes des extensions débloquées sur ce serveur
        var unlock = com.ygocraft.mod.config.ServerConfigLoader.unlockPolicy();
        return TestDecks.random(CardDataReloader.catalog(), YgoCraftMod.SCRIPTS, rng, unlock::isSetUnlocked, banlist());
    }

    private static com.ygocraft.core.rules.Banlist banlist() {
        return com.ygocraft.mod.config.ServerConfigLoader.get().effectiveBanlist(CardDataReloader.catalog());
    }

    // ------------------------------------------------------------------ messages & ticks

    public void onDuelAction(ServerPlayer player, Message.DuelActionMsg action) {
        DuelSession s = duels.get(action.duelId());
        if (s == null || !action.duelId().equals(duelOf.get(player.getUUID()))) return;
        // écran fermé par un spectateur à distance (il n'a aucune autre action possible)
        if (action.action() instanceof Action.Surrender && remoteViewers.contains(player.getUUID())) {
            stopRemote(player.getUUID());
            return;
        }
        dispatch(s.handle(player.getUUID(), action, player.level().getServer().getTickCount()));
    }

    private void tick(MinecraftServer server) {
        this.server = server;
        long now = server.getTickCount();
        challenges.values().removeIf(c -> now > c.expiresAt());
        if (now % 20 == 0) checkReconnects(now);
        TableManager.setServer(server);
        if (now % 20 == 0) TableManager.tick(server);         // salons des Tables : joueurs partis ou trop loin
        if (now % 20 == 0) DiskLobbyManager.tick(server);     // salons 2v2 du Duel Disk
        for (DuelSession s : List.copyOf(duels.values())) {      // copie : un écouteur peut annuler ou lancer un duel
            if (duels.get(s.id()) != s) continue;
            playBot(s, now);
            if (now % 20 == 0) checkRange(s, now);            // Duel Disk : proximité vérifiée 1x/s
            if (now % 20 == 0) checkSpectators(s);             // spectateurs : rayon spectator_range
            dispatch(s.tick(now));
            if (s.isClosed()) {
                try { finishDuel(s); }           // une récompense qui échoue ne doit pas laisser les joueurs « en duel »
                catch (RuntimeException e) { YgoCraftMod.LOG.error("Could not finish duel {}", s.id(), e); }
                release(s);
                duels.remove(s.id());
            }
        }
    }

    /** Libère les joueurs et les données d'un duel terminé ou annulé. */
    private void release(DuelSession s) {
        s.spectators().forEach(spectatorAnchor::remove);
        s.spectators().forEach(remoteViewers::remove);
        duelOf.values().removeIf(id -> id.equals(s.id()));
        botOf.remove(s.id());
        botNextMove.remove(s.id());
        botAi.remove(s.id());
        tallies.remove(s.id());
        wanderingDuels.remove(s.id());
        guardianDuels.remove(s.id());
        biomeDuels.remove(s.id());
        rangeWatched.remove(s.id());
        noRewards.remove(s.id());
        tutorials.remove(s.id());
        com.ygocraft.mod.replay.ReplayService.forget(s.id());
    }


    /** Fin d'un duel : récompenses (EconomyRules, anti-farm) et événement DUEL_ENDED. Appelé une seule fois. */
    private void finishDuel(DuelSession s) {
        UUID[] seats = seatsOf.remove(s.id());
        if (seats == null) return;
        var lesson = tutorials.get(s.id());
        if (lesson != null) {                                        // duel guidé : seule récompense, une fois par leçon
            if (s.engine().state().winner() == 0 && !"deck_out".equals(s.engine().state().endReason())) rewardTutorial(seats[0], lesson);
            return;
        }
        var st = s.engine().state();
        int winner = st.winner();
        com.ygocraft.mod.replay.ReplayService.finished(server, s, botOf.get(s.id()));
        boolean vsBot = botOf.containsKey(s.id()), draw = winner == 2;
        boolean surrendered = "surrender".equals(st.endReason());
        var eco = com.ygocraft.mod.config.ServerConfigLoader.get().economy();
        if (wanderingDuels.contains(s.id())) {                       // victoire contre un duelliste errant
            int human = seats[0].equals(botOf.get(s.id())) ? 1 : 0;
            rewardWanderingWin(seats[human], botLevel(s.id()), winner == human, st.turnNumber(), surrendered, biomeDuels.get(s.id()));
            if (server != null && !draw && winner != human           // perdu (abandon compris) : 1 chance sur 4 d'aller au Royaume
                    && java.util.concurrent.ThreadLocalRandom.current().nextInt(com.ygocraft.mod.shadow.ShadowRealm.duelLossOdds) == 0)
                com.ygocraft.mod.shadow.ShadowRealm.sendToShadowRealm(server, seats[human], "duel_lost");
        }
        if (server != null && winner == 0 && guardianDuels.contains(s.id()))
            com.ygocraft.mod.shadow.ShadowRealm.guardianBeaten(server, seats[0]);
        boolean rewards = !noRewards.contains(s.id());
        for (UUID member : s.duelists()) {                           // 2v2 : chacun des 4 joueurs
            if (!rewards) break;
            int seat = s.seatOf(member);
            if (vsBot && member.equals(botOf.get(s.id()))) continue;
            long reward = com.ygocraft.core.economy.EconomyRules.duelReward(eco, winner == seat, draw, vsBot, st.turnNumber(), surrendered);
            if (reward > 0) com.ygocraft.mod.profile.EconomyService.reward(member, reward,
                    winner == seat ? "ygocraft.economy.reward.win" : "ygocraft.economy.reward.loss");
        }
        // objets du Millénium : duel d'au moins 3 tours, contre un joueur ou un duelliste errant (pas le bot d'entraînement)
        var tally = tallies.remove(s.id());
        boolean trainingBot = vsBot && !wanderingDuels.contains(s.id());
        if (rewards && tally != null && server != null && com.ygocraft.core.millennium.Millennium.countsForProgress(st.turnNumber(), trainingBot)) {
            for (UUID member : s.duelists()) {
                if (vsBot && member.equals(botOf.get(s.id()))) continue;
                com.ygocraft.mod.millennium.MillenniumService.recordDuel(server, member, tally.totalsFor(member, winner == s.seatOf(member)));
            }
        }
        UUID winnerId = winner == 0 || winner == 1 ? seats[winner] : null;
        com.ygocraft.mod.api.YgoEvents.DUEL_ENDED.invoker().onEnd(s.id(), winnerId, st.endReason());
    }
    /** Montre ou cache le bouton des duels guidés dans l'inventaire du joueur. */
    private static void sendTutorialState(ServerPlayer player) {
        com.ygocraft.mod.profile.ProfileManager.get().online(player.getUUID()).ifPresent(profile ->
                YgoNetworking.send(player, new Message.TutorialState(com.ygocraft.core.tutorial.Tutorial.next(profile) != null)));
    }

    private void rewardTutorial(UUID player, com.ygocraft.core.tutorial.Tutorial.Lesson lesson) {
        var profile = com.ygocraft.mod.profile.ProfileManager.get().online(player).orElse(null);
        ServerPlayer p = server == null ? null : server.getPlayerList().getPlayer(player);
        if (profile == null || p == null) return;
        long added = com.ygocraft.core.tutorial.Tutorial.reward(profile, lesson,
                com.ygocraft.mod.config.ServerConfigLoader.get().economy().maxBalance());
        sendTutorialState(p);
        com.ygocraft.mod.api.YgoEvents.TUTORIAL_COMPLETED.invoker().onComplete(player, lesson.id());
        if (added > 0) p.sendSystemMessage(Component.translatable("ygocraft.economy.reward", added,
                com.ygocraft.mod.profile.EconomyService.currencyName(p), Component.translatable("ygocraft.tutorial.reward"),
                profile.wallet()).withStyle(st -> st.withColor(0xFFD54F)));
    }

    /** Points (et parfois un booster scellé) selon le niveau du duelliste battu, dans la limite quotidienne. */
    private void rewardWanderingWin(UUID player, BotDifficulty level, boolean won, int turns, boolean surrendered,
                                    com.ygocraft.core.biome.BiomeRules.Pick biome) {
        if (level == null) return;
        var cfg = com.ygocraft.mod.config.ServerConfigLoader.get();
        var r = com.ygocraft.core.economy.BotRewards.forDuel(cfg.economy(), level, won, turns, surrendered,
                ThreadLocalRandom.current().nextDouble());
        ServerPlayer p = server == null ? null : server.getPlayerList().getPlayer(player);
        var profile = com.ygocraft.mod.profile.ProfileManager.get().online(player).orElse(null);
        if (r.isNone() || profile == null) return;
        if (!com.ygocraft.core.economy.BotRewards.claim(profile, java.time.LocalDate.now(), cfg.duelists().rewardDailyCap())) {
            if (p != null) p.sendSystemMessage(Component.translatable("ygocraft.duelist.reward.daily_cap", cfg.duelists().rewardDailyCap()));
            return;
        }
        if (biome != null && p != null) com.ygocraft.mod.biome.BiomeDuels.reward(p, biome, ThreadLocalRandom.current());
        if (r.points() > 0) com.ygocraft.mod.profile.EconomyService.reward(player, r.points(), "ygocraft.economy.reward.duelist");
        if (r.booster() && p != null) {
            var stack = com.ygocraft.mod.item.SealedBoosterItem.create(com.ygocraft.core.booster.SealedBoosters.RANDOM_ID,
                    Component.translatable("item.ygocraft.sealed_booster.random"));
            if (!p.getInventory().add(stack))                        // inventaire plein : au sol, à ses pieds
                p.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(p.level(), p.getX(), p.getY(), p.getZ(), stack));
            p.sendSystemMessage(Component.translatable("ygocraft.duelist.reward.booster").withStyle(st -> st.withColor(0xFFD54F)));
        }
    }

    /** Duel Disk : les deux duellistes doivent rester proches ; sinon avertissement puis abandon du plus éloigné. */
    private void checkRange(DuelSession s, long now) {
        RangeWatch w = rangeWatched.get(s.id());
        if (w == null || s.isClosed()) return;
        // tous les Duellistes (2 en 1v1, 4 en 2v2) ; distance retenue = la plus grande entre deux d'entre eux
        List<ServerPlayer> players = new java.util.ArrayList<>();
        for (UUID u : s.duelists()) players.add(server.getPlayerList().getPlayer(u));
        if (players.contains(null)) return;                              // déconnexion : gérée ailleurs
        ServerPlayer[] seat = players.toArray(ServerPlayer[]::new);
        double distance = 0;
        for (ServerPlayer x : seat)
            for (ServerPlayer y : seat) distance = Math.max(distance, x.level() == y.level() ? x.distanceTo(y) : Double.POSITIVE_INFINITY);
        int grace = com.ygocraft.mod.config.ServerConfigLoader.get().duel().leaveGraceSeconds() * 20;
        var verdict = com.ygocraft.core.duel.RangeRule.evaluate(distance, w.range, w.outSince, now, grace);
        switch (verdict) {
            case OK -> w.outSince = -1;
            case WARN -> {
                if (w.outSince < 0) w.outSince = now;
                Component msg = Component.translatable("ygocraft.disk.warn_range", w.range,
                        com.ygocraft.core.duel.RangeRule.secondsLeft(w.outSince, now, grace)).withStyle(st -> st.withColor(0xFF5555));
                for (ServerPlayer p : seat) p.sendSystemMessage(msg, true);   // barre d'action
            }
            case FORFEIT -> {
                int leaver = 0;                                           // le plus éloigné du point de départ
                for (int i = 1; i < seat.length; i++)
                    if (com.ygocraft.core.duel.RangeRule.whoLeaves(seat[leaver].position().distanceTo(w.start),
                            seat[i].position().distanceTo(w.start)) == 1) leaver = i;
                Component msg = Component.translatable("ygocraft.disk.forfeit", seat[leaver].getName());
                for (ServerPlayer p : seat) p.sendSystemMessage(msg);
                dispatch(s.forfeit(seat[leaver].getUUID(), now));
            }
        }
    }

    private void playBot(DuelSession s, long now) {
        UUID bot = botOf.get(s.id());
        if (bot == null || s.isClosed()) return;
        int seat = s.seatOf(bot);
        if (s.engine().pendingDecision().player() != seat) { botNextMove.remove(s.id()); return; }
        long at = botNextMove.computeIfAbsent(s.id(), k -> now + BOT_DELAY_TICKS);
        if (now < at) return;
        botNextMove.remove(s.id());
        DuelBot ai = botAi.get(s.id());
        var lesson = tutorials.get(s.id());
        Action choice = lesson != null ? com.ygocraft.core.tutorial.Tutorial.opponent(lesson, s.engine(), seat)
                : ai != null ? ai.choose(s.engine(), seat) : SimpleBot.choose(s.engine(), seat);
        for (Action a : List.of(choice, new Action.NextPhase(), new Action.Pass())) {
            List<Outbound> out = s.handle(bot, new Message.DuelActionMsg(s.id(), s.seq(), a), now);
            boolean rejected = out.size() == 1 && out.getFirst().message() instanceof Message.ActionRejected;
            if (!rejected) { dispatch(out); return; }
        }
    }

    private void onDisconnect(ServerPlayer player) {
        spectatorAnchor.remove(player.getUUID());
        remoteViewers.remove(player.getUUID());
        challenges.remove(player.getUUID());
        String id = duelOf.remove(player.getUUID());
        if (id == null) return;
        DuelSession s = duels.get(id);
        if (s == null) return;
        if (s.seatOf(player.getUUID()) >= 0) {
            // délai de grâce : le duel l'attend (personne ne joue à sa place) ; abandon s'il ne revient pas à temps
            duelOf.put(player.getUUID(), id);
            s.markAbsent(player.getUUID());
            int grace = com.ygocraft.mod.config.ServerConfigLoader.get().duel().reconnectGraceSeconds();
            long now = server == null ? 0 : server.getTickCount();
            reconnectDeadline.put(player.getUUID(), now + grace * 20L);
            tellOpponent(s, player.getUUID(), Component.translatable("ygocraft.duel.opponent_disconnected", player.getName(), grace));
        } else {
            s.removeSpectator(player.getUUID());
        }
    }

    /** Un duelliste revient pendant son délai de grâce : il retrouve son duel tel quel. */
    private void onJoin(ServerPlayer player) {
        if (reconnectDeadline.remove(player.getUUID()) == null) return;
        String id = duelOf.get(player.getUUID());
        DuelSession s = id == null ? null : duels.get(id);
        if (s == null || s.isClosed()) { duelOf.remove(player.getUUID()); return; }
        dispatch(s.resync(player.getUUID(), player.level().getServer().getTickCount()));
        sendSleeves(s.id(), player.getUUID());
        player.sendSystemMessage(Component.translatable("ygocraft.duel.rejoined"));
        tellOpponent(s, player.getUUID(), Component.translatable("ygocraft.duel.opponent_reconnected", player.getName()));
    }

    /** Délais de grâce expirés : abandon du joueur absent. */
    private void checkReconnects(long now) {
        for (var e : List.copyOf(reconnectDeadline.entrySet())) {
            if (now < e.getValue()) continue;
            reconnectDeadline.remove(e.getKey());
            String id = duelOf.get(e.getKey());
            DuelSession s = id == null ? null : duels.get(id);
            if (s != null && !s.isClosed()) dispatch(s.forfeit(e.getKey(), now));
            duelOf.remove(e.getKey());
        }
    }

    private void tellOpponent(DuelSession s, UUID player, Component msg) {
        if (server == null) return;
        for (UUID u : s.duelists()) {
            if (u.equals(player)) continue;
            ServerPlayer o = server.getPlayerList().getPlayer(u);
            if (o != null) o.sendSystemMessage(msg);
        }
    }


    /** Pochettes des deux places du duel, envoyées à {@code to} (joueur, spectateur ou reconnexion). */
    private void sendSleeves(String duelId, UUID to) {
        UUID[] seats = seatsOf.get(duelId);
        ServerPlayer p = server == null ? null : server.getPlayerList().getPlayer(to);
        if (seats == null || p == null) return;
        UUID bot = botOf.get(duelId);
        String s0 = SleeveService.of(seats[0]);
        String s1 = seats[1].equals(bot) ? SleeveService.BOT_SLEEVE : SleeveService.of(seats[1]);
        YgoNetworking.send(p, new com.ygocraft.core.protocol.Message.DuelSleeves(duelId, s0, s1));
    }
    private void dispatch(List<Outbound> out) {
        if (server == null) return;
        for (Outbound o : out) {
            ServerPlayer p = server.getPlayerList().getPlayer(o.to());
            if (p != null) YgoNetworking.send(p, o.message());
        }
    }
}
