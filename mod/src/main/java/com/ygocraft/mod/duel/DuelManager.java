package com.ygocraft.mod.duel;

import com.ygocraft.core.duel.DuelSession;
import com.ygocraft.core.duel.DuelSession.Outbound;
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
import java.util.Iterator;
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
    private static final int CHALLENGE_TTL_TICKS = 60 * 20;

    public static DuelManager get() { return INSTANCE; }

    private record Challenge(UUID from, long expiresAt) {}

    private final Map<String, DuelSession> duels = new HashMap<>();
    private final Map<UUID, String> duelOf = new HashMap<>();          // duellistes ET spectateurs
    private final Map<String, UUID> botOf = new HashMap<>();           // duelId → uuid du bot
    private final Map<String, Long> botNextMove = new HashMap<>();
    private final Map<UUID, Challenge> challenges = new HashMap<>();   // cible → défi reçu
    private MinecraftServer server;
    private CardRepository cards = id -> Optional.empty();

    private DuelManager() {}

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(INSTANCE::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> INSTANCE.onDisconnect(listener.getPlayer()));
    }

    public void setCardRepository(CardRepository repository) { this.cards = repository; }

    public boolean isBusy(UUID player) { return duelOf.containsKey(player); }

    // ------------------------------------------------------------------ démarrage

    public String challenge(ServerPlayer from, ServerPlayer to) {
        if (from == to) return "ygocraft.command.error.self";
        if (isBusy(from.getUUID()) || isBusy(to.getUUID())) return "ygocraft.command.error.busy";
        long now = from.level().getServer().getTickCount();
        challenges.put(to.getUUID(), new Challenge(from.getUUID(), now + CHALLENGE_TTL_TICKS));
        to.sendSystemMessage(Component.translatable("ygocraft.command.challenge_received", from.getName()));
        return "ygocraft.command.challenge_sent";
    }

    public String accept(ServerPlayer player) {
        MinecraftServer srv = player.level().getServer();
        Challenge c = challenges.remove(player.getUUID());
        if (c == null || srv.getTickCount() > c.expiresAt()) return "ygocraft.command.error.no_challenge";
        ServerPlayer from = srv.getPlayerList().getPlayer(c.from());
        if (from == null || isBusy(from.getUUID()) || isBusy(player.getUUID())) return "ygocraft.command.error.busy";
        if (!hasCards()) return "ygocraft.command.error.no_cards";
        SplittableRandom rng = new SplittableRandom();
        DuelDeck deckFrom = deckFor(from, rng), deckTo = deckFor(player, rng);
        if (deckFrom == null) {
            player.sendSystemMessage(Component.translatable("ygocraft.deck.error.opponent_invalid", from.getName()));
            return "ygocraft.deck.error.duel_refused";
        }
        if (deckTo == null) {
            from.sendSystemMessage(Component.translatable("ygocraft.deck.error.opponent_invalid", player.getName()));
            return "ygocraft.deck.error.duel_refused";
        }
        start(srv, from.getUUID(), from.getName().getString(), player.getUUID(), player.getName().getString(),
                deckFrom, deckTo, false);
        return null;
    }

    public String startBotDuel(ServerPlayer player) {
        if (isBusy(player.getUUID())) return "ygocraft.command.error.busy";
        if (!hasCards()) return "ygocraft.command.error.no_cards";
        SplittableRandom rng = new SplittableRandom();
        DuelDeck deck = deckFor(player, rng);
        if (deck == null) return "ygocraft.deck.error.duel_refused";
        start(player.level().getServer(), player.getUUID(), player.getName().getString(),
                UUID.randomUUID(), "Bot", deck, randomDeck(rng), true);
        return null;
    }

    public String spectatePlayer(ServerPlayer viewer, ServerPlayer duelist) {
        String id = duelOf.get(duelist.getUUID());
        DuelSession s = id == null ? null : duels.get(id);
        if (s == null || s.seatOf(duelist.getUUID()) < 0) return "ygocraft.command.error.not_in_duel";
        if (isBusy(viewer.getUUID())) return "ygocraft.command.error.busy";
        duelOf.put(viewer.getUUID(), id);
        dispatch(s.addSpectator(viewer.getUUID(), viewer.level().getServer().getTickCount()));
        return null;
    }

    /** Les decks DOIVENT avoir été validés ({@code DeckValidator}) avant l'appel (sauf decks de test). */
    private void start(MinecraftServer srv, UUID a, String nameA, UUID b, String nameB, DuelDeck deckA, DuelDeck deckB, boolean bot) {
        server = srv;
        String id = UUID.randomUUID().toString();
        long seed = ThreadLocalRandom.current().nextLong();
        var cfg = com.ygocraft.mod.config.ServerConfigLoader.get().duel();
        DuelEngine engine = new DuelEngine(cards, YgoCraftMod.SCRIPTS, new DuelConfig(cfg.startingLp(), cfg.startingHand(), false), seed);
        DuelSession session = new DuelSession(id, a, b, List.of(nameA, nameB), engine,
                new DuelSession.Timeouts(cfg.turnTimeoutSeconds() * 20, cfg.responseTimeoutSeconds() * 20, 3));
        session.setAutoPassWhenNoResponse(cfg.autoPassNoResponse());
        duels.put(id, session);
        duelOf.put(a, id);
        if (bot) botOf.put(id, b); else duelOf.put(b, id);
        int first = ThreadLocalRandom.current().nextInt(2);           // pile ou face
        dispatch(session.start(deckA, deckB, first, srv.getTickCount()));
        YgoCraftMod.LOG.info("Duel {} started: {} vs {} (seed {})", id, nameA, nameB, seed);
    }

    /**
     * Deck du joueur pour un duel : son deck actif s'il est valide ({@code DeckValidator} relancé à chaque duel :
     * la banlist ou les déblocages ont pu changer). Deck actif invalide → {@code null} et la liste détaillée des
     * problèmes lui est envoyée. Aucun deck actif → deck de prêt aléatoire.
     */
    private DuelDeck deckFor(ServerPlayer player, SplittableRandom rng) {
        var profile = com.ygocraft.mod.profile.ProfileManager.get().online(player.getUUID());
        if (profile.isPresent()) {
            var choice = com.ygocraft.core.deck.DeckEditor.activeDeckForDuel(profile.get(),
                    com.ygocraft.mod.collection.DeckService.validator());
            if (choice.valid()) {
                player.sendSystemMessage(Component.translatable("ygocraft.deck.using", choice.deck().name()));
                return new DuelDeck(choice.deck().main(), choice.deck().extra());
            }
            if (choice.hasActiveDeck()) {
                com.ygocraft.mod.collection.DeckService.describe(choice.deck(), choice.problems()).forEach(player::sendSystemMessage);
                return null;
            }
        }
        player.sendSystemMessage(Component.translatable("ygocraft.deck.loaner"));
        return randomDeck(rng);
    }

    private boolean hasCards() { return CardDataReloader.catalog().size() > 0; }

    private DuelDeck randomDeck(SplittableRandom rng) {
        return TestDecks.random(CardDataReloader.catalog(), YgoCraftMod.SCRIPTS, rng);
    }

    // ------------------------------------------------------------------ messages & ticks

    public void onDuelAction(ServerPlayer player, Message.DuelActionMsg action) {
        DuelSession s = duels.get(action.duelId());
        if (s == null || !action.duelId().equals(duelOf.get(player.getUUID()))) return;
        dispatch(s.handle(player.getUUID(), action, player.level().getServer().getTickCount()));
    }

    private void tick(MinecraftServer server) {
        this.server = server;
        long now = server.getTickCount();
        challenges.values().removeIf(c -> now > c.expiresAt());
        Iterator<DuelSession> it = duels.values().iterator();
        while (it.hasNext()) {
            DuelSession s = it.next();
            playBot(s, now);
            dispatch(s.tick(now));
            if (s.isClosed()) {
                duelOf.values().removeIf(id -> id.equals(s.id()));
                botOf.remove(s.id());
                botNextMove.remove(s.id());
                it.remove();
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
        for (Action a : List.of(SimpleBot.choose(s.engine(), seat), new Action.NextPhase(), new Action.Pass())) {
            List<Outbound> out = s.handle(bot, new Message.DuelActionMsg(s.id(), s.seq(), a), now);
            boolean rejected = out.size() == 1 && out.getFirst().message() instanceof Message.ActionRejected;
            if (!rejected) { dispatch(out); return; }
        }
    }

    private void onDisconnect(ServerPlayer player) {
        challenges.remove(player.getUUID());
        String id = duelOf.remove(player.getUUID());
        if (id == null) return;
        DuelSession s = duels.get(id);
        if (s == null) return;
        if (s.seatOf(player.getUUID()) >= 0) {
            // TODO : délai de grâce de 60 s pour se reconnecter avant l'abandon
            duelOf.put(player.getUUID(), id);
            dispatch(s.forfeit(player.getUUID(), server == null ? 0 : server.getTickCount()));
        } else {
            s.removeSpectator(player.getUUID());
        }
    }

    private void dispatch(List<Outbound> out) {
        if (server == null) return;
        for (Outbound o : out) {
            ServerPlayer p = server.getPlayerList().getPlayer(o.to());
            if (p != null) YgoNetworking.send(p, o.message());
        }
    }
}
