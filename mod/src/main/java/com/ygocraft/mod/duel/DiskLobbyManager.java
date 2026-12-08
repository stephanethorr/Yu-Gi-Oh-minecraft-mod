package com.ygocraft.mod.duel;

import com.ygocraft.core.duel.DuelLobby;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.network.YgoNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Duel Disk utilisé dans le vide : la liste des joueurs à portée qui ont un Duel Disk s'affiche ({@link Message.DiskPlayers}).
 * En 1v1, choisir un joueur lance le défi habituel ({@link DuelManager#challengeWithDisk}). En 2v2, on invite 3 joueurs :
 * ceux qui acceptent rejoignent le salon de celui qui invite (même écran que la Table : équipes et « Prêt ») ; tout le
 * monde doit rester à portée de lui (docs/TAG_DUEL.md). Thread serveur uniquement.
 */
public final class DiskLobbyManager {
    private DiskLobbyManager() {}

    private static final long INVITE_TTL_TICKS = 30 * 20;

    private record Invite(UUID host, long expiresAt) {}

    private static final Map<UUID, DuelLobby> lobbies = new HashMap<>();   // hôte → salon 2v2
    private static final Map<UUID, UUID> hostOf = new HashMap<>();         // membre → hôte
    private static final Map<UUID, Invite> invites = new HashMap<>();      // invité → invitation

    /** Clic droit avec le Duel Disk dans le vide : liste des joueurs à portée équipés d'un Duel Disk. */
    public static void showPlayers(ServerPlayer player) {
        int range = ServerConfigLoader.get().duel().duelDiskMaxRange();
        List<Message.DiskPlayer> list = new ArrayList<>();
        for (ServerPlayer p : nearbyWithDisk(player, range))
            list.add(new Message.DiskPlayer(p.getUUID().toString(), p.getName().getString()));
        YgoNetworking.send(player, new Message.DiskPlayers(range, list, DuelManager.get().watchable(player)));
    }

    /** Duel Disk, onglet « Regarder » : observer un duel proche (même portée que {@code /ygo spectate}). */
    public static void onSpectate(ServerPlayer player, String duelId) {
        if (!ChallengeService.hasDisk(player)) { feedback(player, "ygocraft.challenge.error.no_disk"); return; }
        String err = DuelManager.get().spectateDuel(player, duelId);
        if (err != null) feedback(player, err);
    }

    /**
     * Touche « Défier » sans viser personne : exactement le Duel Disk utilisé dans le vide, à condition d'avoir un Duel
     * Disk dans l'inventaire (revérifié ici : le client n'est jamais cru).
     */
    public static void onKeyRequest(ServerPlayer player) {
        if (!ChallengeService.hasDisk(player)) { feedback(player, "ygocraft.challenge.error.no_disk"); return; }
        showPlayers(player);
    }

    /** Joueurs (autres que lui) dans le même monde, à portée, avec un Duel Disk. */
    static List<ServerPlayer> nearbyWithDisk(ServerPlayer player, int range) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : player.level().getServer().getPlayerList().getPlayers())
            if (p != player && p.level() == player.level() && p.distanceTo(player) <= range && ChallengeService.hasDisk(p)) out.add(p);
        return out;
    }

    public static void onInvite(ServerPlayer host, Message.DiskInvite msg) {
        int range = ServerConfigLoader.get().duel().duelDiskMaxRange();
        DuelLobby.Mode mode = msg.tag() ? DuelLobby.Mode.TAG : DuelLobby.Mode.ONE_VS_ONE;
        List<ServerPlayer> nearby = nearbyWithDisk(host, range);
        List<ServerPlayer> chosen = new ArrayList<>();
        for (String id : msg.playerUuids())
            for (ServerPlayer p : nearby) if (p.getUUID().toString().equals(id) && !chosen.contains(p)) chosen.add(p);
        if (!ChallengeService.hasDisk(host)) { feedback(host, "ygocraft.challenge.error.no_disk"); return; }
        if (chosen.size() != DuelLobby.invitesNeeded(mode) || chosen.size() != msg.playerUuids().size()) {
            feedback(host, "ygocraft.disk.error.selection");
            return;
        }
        DuelManager dm = DuelManager.get();
        if (!msg.tag()) {                                                   // 1v1 : le défi habituel
            String key = dm.challengeWithDisk(host, chosen.getFirst(), true);
            if (key != null) host.sendSystemMessage(Component.translatable(key, chosen.getFirst().getName()), true);
            return;
        }
        if (dm.isBusy(host.getUUID())) { feedback(host, "ygocraft.challenge.error.you_in_duel"); return; }
        if (hostOf.containsKey(host.getUUID())) { feedback(host, "ygocraft.command.error.busy"); return; }
        if (!dm.readiness(host, true).canDuel()) { feedback(host, "ygocraft.deck.error.duel_refused"); return; }
        DuelLobby lobby = new DuelLobby(DuelLobby.Mode.TAG);
        lobby.join(host.getUUID(), host.getName().getString());
        lobbies.put(host.getUUID(), lobby);
        hostOf.put(host.getUUID(), host.getUUID());
        long now = host.level().getServer().getTickCount();
        for (ServerPlayer p : chosen) {
            if (dm.isBusy(p.getUUID())) { host.sendSystemMessage(Component.translatable("ygocraft.disk.invite_busy", p.getName())); continue; }
            invites.put(p.getUUID(), new Invite(host.getUUID(), now + INVITE_TTL_TICKS));
            YgoNetworking.send(p, new Message.ChallengeOffer(host.getName().getString(), Message.ChallengeKind.TAG_DUEL,
                    (int) (INVITE_TTL_TICKS / 20)));
        }
        broadcast(host.level().getServer(), host.getUUID());
    }

    /** Réponse à une invitation 2v2. */
    public static void onAnswer(ServerPlayer player, boolean accept) {
        Invite inv = invites.remove(player.getUUID());
        MinecraftServer server = player.level().getServer();
        if (inv == null || server.getTickCount() > inv.expiresAt()) { feedback(player, "ygocraft.command.error.no_challenge"); return; }
        ServerPlayer host = server.getPlayerList().getPlayer(inv.host());
        DuelLobby lobby = lobbies.get(inv.host());
        if (host == null || lobby == null) { feedback(player, "ygocraft.command.error.no_challenge"); return; }
        if (!accept) {
            host.sendSystemMessage(Component.translatable("ygocraft.challenge.refused_duel", player.getName()), true);
            return;
        }
        int range = ServerConfigLoader.get().duel().duelDiskMaxRange();
        if (host.level() != player.level() || host.distanceTo(player) > range) {
            player.sendSystemMessage(Component.translatable("ygocraft.disk.error.too_far", host.getName(), range));
            return;
        }
        if (DuelManager.get().isBusy(player.getUUID()) || hostOf.containsKey(player.getUUID())) {
            feedback(player, "ygocraft.command.error.busy");
            return;
        }
        String err = lobby.join(player.getUUID(), player.getName().getString());
        if (err != null) { feedback(player, err); return; }
        hostOf.put(player.getUUID(), inv.host());
        broadcast(server, inv.host());
    }

    /** Ce joueur est-il dans un salon de Duel Disk ? */
    public static boolean inLobby(UUID player) { return hostOf.containsKey(player); }

    /** Action de l'écran du salon (le mode reste 2v2). */
    public static void onAction(ServerPlayer player, Message.LobbyAction a) {
        UUID host = hostOf.get(player.getUUID());
        DuelLobby lobby = host == null ? null : lobbies.get(host);
        if (lobby == null || a.op() == null) return;
        MinecraftServer server = player.level().getServer();
        String err = switch (a.op()) {
            case MODE -> a.value() == 1 ? null : DuelLobby.E_BAD_TEAM;     // un salon de Duel Disk reste en 2v2
            case TEAM -> lobby.chooseTeam(player.getUUID(), a.value());
            case READY -> lobby.setReady(player.getUUID(), a.value() == 1);
            case LEAVE -> { leave(server, player.getUUID(), ""); yield null; }
        };
        if (err != null) player.sendSystemMessage(Component.translatable(err));
        if (lobbies.containsKey(host)) {
            broadcast(server, host);
            if (lobby.canStart()) start(server, host, lobby);
        }
    }

    /** 1x/s : invitations expirées, joueurs partis ou trop loin de l'hôte. */
    static void tick(MinecraftServer server) {
        long now = server.getTickCount();
        invites.values().removeIf(i -> now > i.expiresAt());
        int range = ServerConfigLoader.get().duel().duelDiskMaxRange();
        for (UUID host : List.copyOf(lobbies.keySet())) {
            ServerPlayer h = server.getPlayerList().getPlayer(host);
            if (h == null) { dissolve(server, host, "ygocraft.disk.lobby_host_left"); continue; }
            boolean changed = false;
            for (DuelLobby.Member m : lobbies.get(host).members()) {
                if (m.id().equals(host)) continue;
                ServerPlayer p = server.getPlayerList().getPlayer(m.id());
                if (p != null && p.level() == h.level() && p.distanceTo(h) <= range) continue;
                leave(server, m.id(), "ygocraft.disk.lobby_left_range");
                if (p != null) p.sendSystemMessage(Component.translatable("ygocraft.disk.lobby_left_range"));
                changed = true;
            }
            if (changed && lobbies.containsKey(host)) broadcast(server, host);
        }
    }

    // ------------------------------------------------------------------ interne

    private static void start(MinecraftServer server, UUID host, DuelLobby lobby) {
        List<List<ServerPlayer>> teams = new ArrayList<>();
        for (int team = 0; team < 2; team++) {
            List<ServerPlayer> players = new ArrayList<>();
            for (UUID u : lobby.team(team)) players.add(server.getPlayerList().getPlayer(u));
            if (players.contains(null)) return;
            teams.add(players);
        }
        String[] error = new String[1];
        DuelManager dm = DuelManager.get();
        String id = dm.startTag(teams.get(0), teams.get(1), error);
        if (id == null) {
            for (DuelLobby.Member m : lobby.members()) {
                lobby.setReady(m.id(), false);
                ServerPlayer p = server.getPlayerList().getPlayer(m.id());
                if (p != null) p.sendSystemMessage(Component.translatable(error[0] == null ? "ygocraft.command.error.busy" : error[0]));
            }
            broadcast(server, host);
            return;
        }
        List<ServerPlayer> all = new ArrayList<>(teams.get(0));
        all.addAll(teams.get(1));
        dm.watchRange(id, all);                                         // tout le monde reste à portée pendant le duel
        dissolve(server, host, "");
    }

    /** Un membre part ; si c'est l'hôte, le salon est dissous. */
    private static void leave(MinecraftServer server, UUID player, String reason) {
        UUID host = hostOf.get(player);
        if (host == null) return;
        if (host.equals(player)) { dissolve(server, host, reason.isEmpty() ? "ygocraft.disk.lobby_host_left" : reason); return; }
        lobbies.get(host).leave(player);
        hostOf.remove(player);
        ServerPlayer p = server.getPlayerList().getPlayer(player);
        if (p != null) YgoNetworking.send(p, new Message.LobbyState(false, true, List.of(), -1, reason));
    }

    private static void dissolve(MinecraftServer server, UUID host, String reason) {
        DuelLobby lobby = lobbies.remove(host);
        if (lobby == null) return;
        invites.values().removeIf(i -> i.host().equals(host));
        for (DuelLobby.Member m : lobby.members()) {
            hostOf.remove(m.id());
            ServerPlayer p = server.getPlayerList().getPlayer(m.id());
            if (p == null) continue;
            YgoNetworking.send(p, new Message.LobbyState(false, true, List.of(), -1, reason));
            if (!reason.isEmpty() && !m.id().equals(host)) p.sendSystemMessage(Component.translatable(reason));
        }
    }

    private static void broadcast(MinecraftServer server, UUID host) {
        DuelLobby lobby = lobbies.get(host);
        if (lobby == null) return;
        for (DuelLobby.Member m : lobby.members()) {
            ServerPlayer p = server.getPlayerList().getPlayer(m.id());
            if (p != null) YgoNetworking.send(p, lobby.stateFor(m.id()));
        }
    }

    private static void feedback(ServerPlayer p, String key) { p.sendSystemMessage(Component.translatable(key), true); }
}
