package com.ygocraft.mod.duel;

import com.ygocraft.core.duel.DuelLobby;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.network.YgoNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Tables de duel posées dans le monde (état en mémoire : une table se libère au redémarrage, ce qui est voulu).
 * Clic droit : le joueur rejoint le salon d'attente de la table ({@link DuelLobby}) et un écran s'ouvre — 1v1 ou 2v2,
 * choix d'équipe, « Prêt » ; le duel part quand tout le monde est prêt (docs/TAG_DUEL.md). Pendant un duel : clic droit
 * pour l'observer. Maj + clic droit sur une table vide : duel d'entraînement contre le bot. Thread serveur uniquement.
 */
public final class TableManager {
    private TableManager() {}

    private static final double SEAT_RANGE = 8;                 // un joueur du salon doit rester près de la table

    private static final class Table {
        final String key;
        final Vec3 pos;
        DuelLobby lobby = new DuelLobby(DuelLobby.Mode.ONE_VS_ONE);
        String duelId;
        Table(String key, Vec3 pos) { this.key = key; this.pos = pos; }
    }

    private static final Map<String, Table> tables = new HashMap<>();
    private static final Map<UUID, String> tableOf = new HashMap<>();   // joueur → table dont il est dans le salon

    public static String key(String dimension, int x, int y, int z) { return dimension + "|" + x + "|" + y + "|" + z; }

    public static void removed(String key) {
        Table t = tables.remove(key);
        if (t != null) for (DuelLobby.Member m : t.lobby.members()) tableOf.remove(m.id());
    }

    /** Clic droit sur une table (Maj enfoncée = entraînement contre le bot si la table est vide). */
    public static void onUse(ServerPlayer player, String key, Vec3 pos, boolean sneaking) {
        Table t = tables.computeIfAbsent(key, k -> new Table(k, pos));
        DuelManager dm = DuelManager.get();
        if (t.duelId != null && dm.isRunning(t.duelId)) { spectate(player, t); return; }
        t.duelId = null;
        if (t.lobby.contains(player.getUUID())) { send(player, t); return; }          // rouvre l'écran
        if (sneaking && t.lobby.members().isEmpty()) {
            String err = dm.startBotDuel(player);
            if (err == null) t.duelId = dm.duelIdOf(player.getUUID());
            else player.sendSystemMessage(Component.translatable(err));
            return;
        }
        if (dm.isBusy(player.getUUID()) || tableOf.containsKey(player.getUUID()) || DiskLobbyManager.inLobby(player.getUUID())) {
            player.sendSystemMessage(Component.translatable("ygocraft.command.error.busy"));
            return;
        }
        String err = t.lobby.join(player.getUUID(), player.getName().getString());
        if (err != null) { player.sendSystemMessage(Component.translatable(err)); return; }
        tableOf.put(player.getUUID(), key);
        broadcast(player.level().getServer(), t);
    }

    /** Action d'un joueur dans le salon de sa table (écran). */
    public static void onAction(ServerPlayer player, Message.LobbyAction a) {
        if (!tableOf.containsKey(player.getUUID())) { DiskLobbyManager.onAction(player, a); return; }   // salon du Duel Disk
        String key = tableOf.get(player.getUUID());
        Table t = key == null ? null : tables.get(key);
        if (t == null || a.op() == null) return;
        MinecraftServer server = player.level().getServer();
        String err = switch (a.op()) {
            case MODE -> {
                DuelLobby.Mode mode = a.value() == 1 ? DuelLobby.Mode.TAG : DuelLobby.Mode.ONE_VS_ONE;
                DuelLobby changed = t.lobby.withMode(mode);
                if (changed == null) yield DuelLobby.E_FULL;
                t.lobby = changed;
                yield null;
            }
            case TEAM -> t.lobby.chooseTeam(player.getUUID(), a.value());
            case READY -> t.lobby.setReady(player.getUUID(), a.value() == 1);
            case LEAVE -> {
                leave(player.getUUID(), t, "");
                yield null;
            }
        };
        if (err != null) player.sendSystemMessage(Component.translatable(err));
        broadcast(server, t);
        if (t.lobby.canStart()) start(server, t);
    }

    /** 1x/s (appelé par DuelManager) : les joueurs partis, déconnectés ou trop loin quittent le salon. */
    static void tick(MinecraftServer server) {
        for (Table t : List.copyOf(tables.values())) {
            boolean changed = false;
            for (DuelLobby.Member m : t.lobby.members()) {
                ServerPlayer p = server.getPlayerList().getPlayer(m.id());
                if (p != null && p.position().distanceTo(t.pos) <= SEAT_RANGE) continue;
                leave(m.id(), t, "ygocraft.table.left_range");
                if (p != null) p.sendSystemMessage(Component.translatable("ygocraft.table.left_range"));
                changed = true;
            }
            if (changed) broadcast(server, t);
        }
    }

    /** Table sur laquelle se joue ce duel : centre du bloc et dimension, ou null (hologrammes). */
    static Map.Entry<String, Vec3> tableOfDuel(String duelId) {
        for (Table t : tables.values())
            if (duelId.equals(t.duelId)) return Map.entry(t.key.substring(0, t.key.indexOf('|')), t.pos);
        return null;
    }

    /** Pour les tests : ce joueur est-il dans le salon de cette table ? */
    public static boolean isSeated(String key, UUID player) {
        Table t = tables.get(key);
        return t != null && t.lobby.contains(player);
    }

    // ------------------------------------------------------------------ interne

    private static void leave(UUID player, Table t, String reason) {
        t.lobby.leave(player);
        tableOf.remove(player);
        ServerPlayer p = server(player);
        if (p != null) YgoNetworking.send(p, new Message.LobbyState(false, false, List.of(), -1, reason));
    }

    private static void start(MinecraftServer server, Table t) {
        List<List<ServerPlayer>> teams = new ArrayList<>();
        for (int team = 0; team < 2; team++) {
            List<ServerPlayer> players = new ArrayList<>();
            for (UUID u : t.lobby.team(team)) players.add(server.getPlayerList().getPlayer(u));
            if (players.contains(null)) return;                           // le tick suivant le retire du salon
            teams.add(players);
        }
        String[] error = new String[1];
        DuelManager dm = DuelManager.get();
        String id = t.lobby.mode() == DuelLobby.Mode.TAG ? dm.startTag(teams.get(0), teams.get(1), error)
                : dm.startBetween(teams.get(0).getFirst(), teams.get(1).getFirst(), error);
        List<DuelLobby.Member> members = t.lobby.members();
        if (id == null) {                                                 // deck invalide… : tout le monde reste, pas prêt
            for (DuelLobby.Member m : members) {
                t.lobby.setReady(m.id(), false);
                ServerPlayer p = server.getPlayerList().getPlayer(m.id());
                if (p != null) p.sendSystemMessage(Component.translatable(error[0] == null ? "ygocraft.table.busy" : error[0]));
            }
            broadcast(server, t);
            return;
        }
        t.duelId = id;
        for (DuelLobby.Member m : members) leave(m.id(), t, "");          // l'écran du salon se ferme : le duel s'ouvre
        t.lobby = new DuelLobby(t.lobby.mode());
    }

    private static void spectate(ServerPlayer player, Table t) {
        int range = ServerConfigLoader.get().duel().spectatorRange();
        if (player.position().distanceTo(t.pos) > range) {
            player.sendSystemMessage(Component.translatable("ygocraft.table.too_far", range));
            return;
        }
        String err = DuelManager.get().spectateDuel(player, t.duelId, t.pos);   // rester près de la Table
        if (err != null) player.sendSystemMessage(Component.translatable(err));
    }

    private static void broadcast(MinecraftServer server, Table t) {
        if (server == null) return;
        for (DuelLobby.Member m : t.lobby.members()) {
            ServerPlayer p = server.getPlayerList().getPlayer(m.id());
            if (p != null) YgoNetworking.send(p, t.lobby.stateFor(m.id()));
        }
    }

    private static void send(ServerPlayer p, Table t) { YgoNetworking.send(p, t.lobby.stateFor(p.getUUID())); }

    private static MinecraftServer serverRef;

    private static ServerPlayer server(UUID id) {
        MinecraftServer s = serverRef;
        return s == null ? null : s.getPlayerList().getPlayer(id);
    }

    static void setServer(MinecraftServer server) { serverRef = server; }
}
