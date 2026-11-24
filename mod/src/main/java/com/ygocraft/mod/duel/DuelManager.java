package com.ygocraft.mod.duel;

import com.ygocraft.core.duel.DuelSession;
import com.ygocraft.core.duel.DuelSession.Outbound;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.engine.DuelConfig;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.CardRepository;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.network.YgoNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Duels actifs du serveur. Thread serveur uniquement. Coût par tick : une comparaison par duel.
 * Les règles de portée (Duel Disk) et l'ouverture via la Table de duel viendront s'appuyer
 * sur {@link #startDuel}.
 */
public final class DuelManager {
    private static final DuelManager INSTANCE = new DuelManager();

    public static DuelManager get() { return INSTANCE; }

    private final Map<String, DuelSession> duels = new HashMap<>();
    private final Map<UUID, String> duelOf = new HashMap<>();     // duellistes ET spectateurs
    private MinecraftServer server;
    private CardRepository cards = id -> java.util.Optional.empty();   // remplacé par le catalogue au chargement des datapacks

    private DuelManager() {}

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(INSTANCE::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> INSTANCE.onDisconnect(listener.getPlayer()));
    }

    public void setCardRepository(CardRepository repository) { this.cards = repository; }

    public boolean isBusy(UUID player) { return duelOf.containsKey(player); }

    /** Les decks DOIVENT avoir été validés ({@code DeckValidator}) avant l'appel. */
    public String startDuel(ServerPlayer a, ServerPlayer b, DuelDeck deckA, DuelDeck deckB) {
        if (isBusy(a.getUUID()) || isBusy(b.getUUID())) throw new IllegalStateException("player already in a duel");
        server = a.level().getServer();
        String id = UUID.randomUUID().toString();
        long seed = ThreadLocalRandom.current().nextLong();
        DuelEngine engine = new DuelEngine(cards, YgoCraftMod.SCRIPTS, DuelConfig.STANDARD, seed);
        DuelSession session = new DuelSession(id, a.getUUID(), b.getUUID(),
                List.of(a.getName().getString(), b.getName().getString()), engine, DuelSession.Timeouts.STANDARD);
        duels.put(id, session);
        duelOf.put(a.getUUID(), id);
        duelOf.put(b.getUUID(), id);
        int first = ThreadLocalRandom.current().nextInt(2);           // pile ou face
        dispatch(session.start(deckA, deckB, first, server.getTickCount()));
        YgoCraftMod.LOG.info("Duel {} started: {} vs {} (seed {})", id, a.getName().getString(), b.getName().getString(), seed);
        return id;
    }

    public void spectate(ServerPlayer player, String duelId) {
        DuelSession s = duels.get(duelId);
        if (s == null || isBusy(player.getUUID())) return;
        duelOf.put(player.getUUID(), duelId);
        dispatch(s.addSpectator(player.getUUID(), player.level().getServer().getTickCount()));
    }

    public void onClientMessage(ServerPlayer player, Message.C2S msg) {
        switch (msg) {
            case Message.DuelActionMsg action -> {
                DuelSession s = duels.get(action.duelId());
                if (s == null || !action.duelId().equals(duelOf.get(player.getUUID()))) return;
                dispatch(s.handle(player.getUUID(), action, player.level().getServer().getTickCount()));
            }
        }
    }

    private void tick(MinecraftServer server) {
        this.server = server;
        long now = server.getTickCount();
        Iterator<DuelSession> it = duels.values().iterator();
        while (it.hasNext()) {
            DuelSession s = it.next();
            dispatch(s.tick(now));
            if (s.isClosed()) {
                duelOf.values().removeIf(id -> id.equals(s.id()));
                it.remove();
            }
        }
    }

    private void onDisconnect(ServerPlayer player) {
        String id = duelOf.remove(player.getUUID());
        if (id == null) return;
        DuelSession s = duels.get(id);
        if (s == null) return;
        if (s.seatOf(player.getUUID()) >= 0) {
            // TODO(étape suivante) : délai de grâce de 60 s pour se reconnecter avant l'abandon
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
