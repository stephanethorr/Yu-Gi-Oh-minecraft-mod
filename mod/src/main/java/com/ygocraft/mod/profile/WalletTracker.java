package com.ygocraft.mod.profile;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.network.YgoNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Envoie à chaque joueur son solde dès qu'il change (vérifié deux fois par seconde) : le client l'affiche à côté de
 * l'inventaire. Aucune décision côté client : c'est un simple affichage.
 */
public final class WalletTracker {
    private WalletTracker() {}

    private static final Map<UUID, Long> lastSent = new ConcurrentHashMap<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 10 != 0) return;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                var profile = ProfileManager.get().online(p.getUUID()).orElse(null);
                if (profile == null) continue;
                long w = profile.wallet();
                Long before = lastSent.put(p.getUUID(), w);
                if (before == null || before != w) YgoNetworking.send(p, new Message.WalletState(w));
                if (before != null && before != w) com.ygocraft.mod.api.YgoEvents.CURRENCY_CHANGED.invoker().onChange(p, before, w);
            }
            lastSent.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        });
    }
}
