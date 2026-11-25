package com.ygocraft.mod.duel;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.settings.Sleeves;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Pochette (dos des cartes) de chaque joueur connecté, envoyée par son client ; validée (inconnue → dos de base). */
public final class SleeveService {
    private SleeveService() {}

    private static final Map<UUID, String> sleeves = new ConcurrentHashMap<>();

    /** Pochette du bot d'entraînement. */
    public static final String BOT_SLEEVE = "classic_red";

    public static void onSet(ServerPlayer player, Message.SetSleeve msg) {
        sleeves.put(player.getUUID(), Sleeves.clean(msg.sleeveId()));
    }

    public static String of(UUID player) { return sleeves.getOrDefault(player, Sleeves.CLASSIC); }

    public static void forget(UUID player) { sleeves.remove(player); }
}
