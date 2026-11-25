package com.ygocraft.mod.trade;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Tables d'échange posées dans le monde : un joueur en attente par table (état en mémoire, thread serveur). */
public final class TradeTableManager {
    private TradeTableManager() {}

    private static final double RANGE = 8;
    private static final Map<String, UUID> waiting = new HashMap<>();

    public static void onUse(ServerPlayer player, String key, Vec3 table) {
        UUID first = waiting.get(key);
        if (first != null && first.equals(player.getUUID())) {                     // se lever
            waiting.remove(key);
            player.sendSystemMessage(Component.translatable("ygocraft.trade_table.left"), true);
            return;
        }
        ServerPlayer other = first == null ? null : player.level().getServer().getPlayerList().getPlayer(first);
        if (other == null || other.level() != player.level() || other.position().distanceTo(table) > RANGE) {
            waiting.put(key, player.getUUID());                                    // place libre (ou l'autre est parti)
            player.sendSystemMessage(Component.translatable("ygocraft.trade_table.waiting"), true);
            return;
        }
        waiting.remove(key);
        String err = TradeManager.get().startBetween(other, player);
        if (err != null) {
            player.sendSystemMessage(Component.translatable(err), true);
            other.sendSystemMessage(Component.translatable(err), true);
        }
    }

    public static void removed(String key) { waiting.remove(key); }

    /** Pour les tests : quelqu'un attend-il à cette table ? */
    public static boolean isWaiting(String key, UUID player) { return player.equals(waiting.get(key)); }
}
