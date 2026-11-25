package com.ygocraft.mod.trade;

import com.ygocraft.core.deck.DeckReconciler;
import com.ygocraft.core.profile.PlayerProfile;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.trade.TradeService;
import com.ygocraft.core.trade.TradeSession;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.data.CardDataReloader;
import com.ygocraft.mod.network.YgoNetworking;
import com.ygocraft.mod.profile.ProfileManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Échanges entre joueurs (thread serveur uniquement).
 * Invitation ({@code /ygo trade <joueur>} → bouton [Accepter]) → écran d'échange des deux côtés →
 * offres, « Prêt », verrou de 3 s, « Confirmer » → {@link TradeService#execute} (atomique, revérifie tout).
 */
public final class TradeManager {
    private static final TradeManager INSTANCE = new TradeManager();
    public static TradeManager get() { return INSTANCE; }

    private static final int INVITE_TTL_TICKS = 20 * 30;          // 30 s pour accepter

    public static final String E_BUSY = "ygocraft.trade.error.busy";
    public static final String E_NO_INVITE = "ygocraft.trade.error.no_invite";

    private record Invite(UUID from, long expiresAt) {}

    private final Map<UUID, Invite> invites = new HashMap<>();          // cible → invitation reçue
    private final Map<UUID, TradeSession> sessions = new HashMap<>();   // chaque joueur → son échange
    private final TradeService service = new TradeService();

    public static void init() {
        ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> INSTANCE.cancel(listener.getPlayer(), "ygocraft.trade.cancelled_left"));
    }

    public boolean isTrading(UUID p) { return sessions.containsKey(p); }

    /** @return clé de message pour celui qui invite. */
    public String invite(ServerPlayer from, ServerPlayer to) { return invite(from, to, false); }

    /** @param viaScreen true = la cible reçoit un écran de proposition au lieu d'un message de chat */
    public String invite(ServerPlayer from, ServerPlayer to, boolean viaScreen) {
        if (from.getUUID().equals(to.getUUID())) return TradeService.E_SAME_PLAYER;
        if (isTrading(from.getUUID()) || isTrading(to.getUUID())) return E_BUSY;
        // invitation croisée : l'autre m'avait déjà invité → on ouvre directement
        Invite mine = invites.get(from.getUUID());
        if (mine != null && mine.from().equals(to.getUUID())) return accept(from);
        invites.put(to.getUUID(), new Invite(from.getUUID(), from.level().getServer().getTickCount() + INVITE_TTL_TICKS));
        if (viaScreen) {
            com.ygocraft.mod.network.YgoNetworking.send(to, new Message.ChallengeOffer(from.getName().getString(),
                    Message.ChallengeKind.TRADE, INVITE_TTL_TICKS / 20));
            return "ygocraft.trade.invite_sent";
        }
        Component accept = Component.translatable("ygocraft.trade.accept_button").withStyle(s -> s.withColor(0x55FF55)
                .withUnderlined(true).withClickEvent(new ClickEvent.RunCommand("ygo trade accept")));
        to.sendSystemMessage(Component.translatable("ygocraft.trade.invite_received", from.getName()).append(" ").append(accept));
        return "ygocraft.trade.invite_sent";
    }

    /** Ouvre directement un échange entre deux joueurs (Table d'échange). @return null si ouvert, sinon une clé d'erreur */
    public String startBetween(ServerPlayer a, ServerPlayer b) {
        if (a.getUUID().equals(b.getUUID())) return TradeService.E_SAME_PLAYER;
        if (isTrading(a.getUUID()) || isTrading(b.getUUID())) return E_BUSY;
        if (ProfileManager.get().online(a.getUUID()).isEmpty() || ProfileManager.get().online(b.getUUID()).isEmpty())
            return "ygocraft.command.error.profile_loading";
        invites.remove(a.getUUID());
        invites.remove(b.getUUID());
        TradeSession s = new TradeSession(a.getUUID(), b.getUUID(), System.currentTimeMillis());
        sessions.put(a.getUUID(), s);
        sessions.put(b.getUUID(), s);
        sendBoth(a.level().getServer(), s, null, null);
        return null;
    }

    /** Refuse l'invitation reçue. @return l'UUID de celui qui invitait, ou null */
    public UUID decline(ServerPlayer player) {
        Invite inv = invites.remove(player.getUUID());
        return inv == null ? null : inv.from();
    }

    /** @return {@code null} si l'échange s'ouvre, sinon une clé d'erreur. */
    public String accept(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        Invite inv = invites.remove(player.getUUID());
        if (inv == null || server.getTickCount() > inv.expiresAt()) return E_NO_INVITE;
        ServerPlayer from = server.getPlayerList().getPlayer(inv.from());
        if (from == null) return E_NO_INVITE;
        if (isTrading(from.getUUID()) || isTrading(player.getUUID())) return E_BUSY;
        if (ProfileManager.get().online(from.getUUID()).isEmpty() || ProfileManager.get().online(player.getUUID()).isEmpty())
            return "ygocraft.command.error.profile_loading";
        TradeSession s = new TradeSession(from.getUUID(), player.getUUID(), System.currentTimeMillis());
        sessions.put(from.getUUID(), s);
        sessions.put(player.getUUID(), s);
        sendBoth(server, s, null, null);
        return null;
    }

    public void onAction(ServerPlayer player, Message.TradeAction a) {
        TradeSession s = sessions.get(player.getUUID());
        if (s == null) { sendClosed(player, "ygocraft.trade.error.not_in_trade"); return; }
        MinecraftServer server = player.level().getServer();
        PlayerProfile profile = ProfileManager.get().online(player.getUUID()).orElse(null);
        if (profile == null) return;
        long now = System.currentTimeMillis();
        String error = switch (a.op()) {
            case SET_CARD -> {
                int count = (int) Math.max(0, Math.min(a.amount(), 999));
                if (count > 0 && CardDataReloader.data().catalog().find(a.cardId()).isEmpty()) yield TradeService.E_NOT_OWNED;
                yield s.setCard(player.getUUID(), a.cardId(), count, owned(profile, a.cardId()), now);
            }
            case SET_CURRENCY -> s.setCurrency(player.getUUID(), a.amount(), wallet(profile), now);
            case READY -> s.setReady(player.getUUID(), true, now);
            case UNREADY -> s.setReady(player.getUUID(), false, now);
            case CONFIRM -> s.confirm(player.getUUID(), now);
            case CANCEL -> { close(server, s, "ygocraft.trade.cancelled"); yield null; }
        };
        if (a.op() == Message.TradeOp.CANCEL) return;
        if (error == null && s.bothConfirmed()) { execute(server, s); return; }
        sendBoth(server, s, player.getUUID(), error);
    }

    private void execute(MinecraftServer server, TradeSession s) {
        PlayerProfile pa = ProfileManager.get().online(s.player(0)).orElse(null);
        PlayerProfile pb = ProfileManager.get().online(s.player(1)).orElse(null);
        if (pa == null || pb == null) { close(server, s, "ygocraft.trade.cancelled_left"); return; }
        String veto = com.ygocraft.mod.api.YgoEvents.TRADE_PRE.invoker().check(s.player(0), s.offer(0), s.player(1), s.offer(1));
        if (veto != null) { s.resetStages(System.currentTimeMillis()); sendBoth(server, s, null, veto); return; }
        TradeService.Result r = service.execute(pa, s.offer(0), pb, s.offer(1));
        if (!r.success()) {
            s.resetStages(System.currentTimeMillis());
            sendBoth(server, s, null, r.errorKey());
            return;
        }
        YgoCraftMod.LOG.info("Trade done between {} and {}: {} / {}", s.player(0), s.player(1), s.offer(0), s.offer(1));
        close(server, s, "ygocraft.trade.done");
        com.ygocraft.mod.api.YgoEvents.TRADE_POST.invoker().onTrade(s.player(0), s.offer(0), s.player(1), s.offer(1));
        report(server.getPlayerList().getPlayer(s.player(0)), r.adjustmentsA());
        report(server.getPlayerList().getPlayer(s.player(1)), r.adjustmentsB());
    }

    /** Informe le joueur des exemplaires retirés de ses decks (il n'en possède plus assez). */
    private static void report(ServerPlayer p, List<DeckReconciler.Adjustment> adjustments) {
        if (p == null) return;
        for (DeckReconciler.Adjustment adj : adjustments) {
            String card = CardDataReloader.data().catalog().find(adj.cardId()).map(c -> c.name()).orElse("#" + adj.cardId());
            p.sendSystemMessage(Component.translatable("ygocraft.trade.deck_adjusted", adj.deckName(), adj.removed(), card));
        }
    }

    private void cancel(ServerPlayer player, String key) {
        invites.remove(player.getUUID());
        invites.values().removeIf(i -> i.from().equals(player.getUUID()));
        TradeSession s = sessions.get(player.getUUID());
        if (s != null) close(player.level().getServer(), s, key);
    }

    private void close(MinecraftServer server, TradeSession s, String key) {
        for (int i = 0; i < 2; i++) {
            sessions.remove(s.player(i));
            ServerPlayer p = server.getPlayerList().getPlayer(s.player(i));
            if (p != null) { sendClosed(p, key); p.sendSystemMessage(Component.translatable(key)); }
        }
    }

    private static void sendClosed(ServerPlayer p, String key) {
        YgoNetworking.send(p, new Message.TradeState(false, "", 0, List.of(), List.of(), 0, List.of(), 0, 0, 0, 0, key));
    }

    private void sendBoth(MinecraftServer server, TradeSession s, UUID actor, String error) {
        long now = System.currentTimeMillis();
        for (int side = 0; side < 2; side++) {
            ServerPlayer p = server.getPlayerList().getPlayer(s.player(side));
            ServerPlayer partner = server.getPlayerList().getPlayer(s.player(1 - side));
            PlayerProfile profile = ProfileManager.get().online(s.player(side)).orElse(null);
            if (p == null || profile == null) continue;
            String key = actor == null || actor.equals(s.player(side)) ? error : null;
            List<Message.CollectionEntry> collection;
            long wallet;
            profile.lock().lock();
            try {
                collection = entries(profile.collectionView(), 4000);
                wallet = profile.wallet();
            } finally {
                profile.lock().unlock();
            }
            YgoNetworking.send(p, new Message.TradeState(true, partner == null ? "?" : partner.getName().getString(), wallet,
                    collection, entries(s.cards(side), 100), s.currency(side), entries(s.cards(1 - side), 100), s.currency(1 - side),
                    s.stage(side).ordinal(), s.stage(1 - side).ordinal(), (int) s.lockRemaining(now), key));
        }
    }

    private static List<Message.CollectionEntry> entries(Map<Long, Integer> map, int max) {
        List<Message.CollectionEntry> out = new ArrayList<>();
        map.entrySet().stream().sorted(Map.Entry.comparingByKey()).limit(max)
                .forEach(e -> out.add(new Message.CollectionEntry(e.getKey(), e.getValue())));
        return out;
    }

    private static int owned(PlayerProfile p, long cardId) {
        p.lock().lock();
        try { return p.count(cardId); } finally { p.lock().unlock(); }
    }

    private static long wallet(PlayerProfile p) {
        p.lock().lock();
        try { return p.wallet(); } finally { p.lock().unlock(); }
    }

    /** Pour les tests : échange en cours de ce joueur. */
    public TradeSession sessionOf(UUID p) { return sessions.get(p); }

}
