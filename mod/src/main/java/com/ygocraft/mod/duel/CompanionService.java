package com.ygocraft.mod.duel;

import com.ygocraft.core.hologram.Companion;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.data.CardDataReloader;
import com.ygocraft.mod.network.YgoNetworking;
import com.ygocraft.mod.profile.ProfileManager;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Monstre compagnon : une fois par seconde, dit à chaque joueur quels joueurs proches (lui compris) en ont un.
 * Aucune entité : le client le dessine derrière le joueur. Personne pendant son duel. Thread serveur uniquement.
 */
public final class CompanionService {
    private CompanionService() {}

    private static final double VIEW_RANGE = 48;
    private static final Set<UUID> showing = new HashSet<>();      // à qui on a envoyé une liste non vide

    public static void init() { ServerTickEvents.END_SERVER_TICK.register(CompanionService::tick); }

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) return;
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        Map<ServerPlayer, Long> monsters = new HashMap<>();
        for (ServerPlayer p : players) {
            if (p.isSpectator() || DuelManager.get().playing(p.getUUID()).isPresent()) continue;
            var profile = ProfileManager.get().online(p.getUUID()).orElse(null);
            if (profile == null || profile.activeDeckId() == null) continue;
            long art = Companion.of(profile.decks().get(profile.activeDeckId()), CardDataReloader.catalog());
            if (art != 0) monsters.put(p, art);
        }
        Set<UUID> before = new HashSet<>(showing);
        showing.clear();
        for (ServerPlayer viewer : players) {
            List<Message.Companion> near = new ArrayList<>();
            monsters.forEach((p, art) -> {
                if (p.level() == viewer.level() && p.distanceTo(viewer) <= VIEW_RANGE)
                    near.add(new Message.Companion(p.getUUID().toString(), art));
            });
            if (!near.isEmpty()) showing.add(viewer.getUUID());
            else if (!before.contains(viewer.getUUID())) continue;
            YgoNetworking.send(viewer, new Message.CompanionState(near));
        }
    }
}
