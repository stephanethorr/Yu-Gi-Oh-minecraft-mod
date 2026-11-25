package com.ygocraft.mod.duel;

import com.ygocraft.core.duel.DuelTable;
import com.ygocraft.mod.config.ServerConfigLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Tables de duel posées dans le monde (état en mémoire : une table se libère au redémarrage, ce qui est voulu).
 * Thread serveur uniquement.
 */
public final class TableManager {
    private TableManager() {}

    private static final double SEAT_RANGE = 8;                 // un joueur assis doit rester près de la table
    private static final Map<String, DuelTable> tables = new HashMap<>();

    public static String key(String dimension, int x, int y, int z) { return dimension + "|" + x + "|" + y + "|" + z; }

    public static void removed(String key) { tables.remove(key); }

    /** Clic droit sur une table (Maj enfoncée = entraînement contre le bot si on est seul). */
    public static void onUse(ServerPlayer player, String key, Vec3 table, boolean sneaking) {
        DuelTable t = tables.computeIfAbsent(key, k -> new DuelTable());
        var server = player.level().getServer();
        DuelManager dm = DuelManager.get();
        var outcome = t.click(player.getUUID(), sneaking, dm::isRunning, id -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            return p != null && p.level() == player.level() && p.position().distanceTo(table) <= SEAT_RANGE;
        });
        switch (outcome) {
            case SAT_DOWN -> player.sendSystemMessage(Component.translatable("ygocraft.table.sat",
                    t.seat(0) != null && t.seat(0).equals(player.getUUID()) ? 1 : 2));
            case STOOD_UP -> player.sendSystemMessage(Component.translatable("ygocraft.table.stood"));
            case TABLE_BUSY -> player.sendSystemMessage(Component.translatable("ygocraft.table.busy"));
            case START_DUEL -> {
                ServerPlayer a = server.getPlayerList().getPlayer(t.seat(0)), b = server.getPlayerList().getPlayer(t.seat(1));
                String[] error = new String[1];
                String id = a == null || b == null ? null : dm.startBetween(a, b, error);
                if (id != null) t.duelStarted(id);
                else {
                    t.startFailed(player.getUUID());
                    player.sendSystemMessage(Component.translatable(error[0] == null ? "ygocraft.table.busy" : error[0]));
                }
            }
            case START_BOT_DUEL -> {
                String err = dm.startBotDuel(player);
                if (err == null) t.duelStarted(dm.duelIdOf(player.getUUID()));
                else { t.reset(); player.sendSystemMessage(Component.translatable(err)); }
            }
            case SPECTATE -> {
                int range = ServerConfigLoader.get().duel().spectatorRange();
                if (player.position().distanceTo(table) > range) {
                    player.sendSystemMessage(Component.translatable("ygocraft.table.too_far", range));
                    return;
                }
                String err = dm.spectateDuel(player, t.duelId(), table);   // rester près de la Table
                if (err != null) player.sendSystemMessage(Component.translatable(err));
            }
        }
    }

    /** Pour les tests : place occupée par ce joueur ? */
    public static boolean isSeated(String key, UUID player) {
        DuelTable t = tables.get(key);
        return t != null && t.isSeated(player);
    }
}
