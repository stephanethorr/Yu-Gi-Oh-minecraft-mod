package com.ygocraft.mod.duel;

import com.ygocraft.core.duel.DuelSession;
import com.ygocraft.core.hologram.HologramScene;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.settings.Sleeves;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.mod.api.YgoEvents;
import com.ygocraft.mod.network.YgoNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Envoie les monstres des duels en cours aux joueurs proches, pour les hologrammes. Ne lit que la vue SPECTATEUR.
 * La scène est renvoyée 2x/s (le client l'oublie sinon) : arrivée, départ ou déconnexion n'ont rien à gérer.
 * Thread serveur uniquement.
 */
public final class HologramService {
    private HologramService() {}

    private static final double VIEW_RANGE = 48;
    private static final int PERIOD_TICKS = 10;

    /** Emplacement d'un duel, fixé à son début : dimension, devant de chaque camp, joueurs qui ont reçu la scène. */
    private static final class Stage {
        final String dimension;
        final HologramScene.Side[] sides;
        final Set<UUID> viewers = new HashSet<>();
        final Map<Integer, Message.Holo> last = new HashMap<>();   // dernière place de chaque monstre (attaques)
        Stage(String dimension, HologramScene.Side[] sides) { this.dimension = dimension; this.sides = sides; }
    }

    private static final Map<String, Stage> stages = new HashMap<>();
    private static MinecraftServer server;

    public static void init() {
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> { stages.clear(); server = null; });
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            server = s;
            if (s.getTickCount() % PERIOD_TICKS != 0) return;
            Set<String> running = new HashSet<>();
            for (DuelSession d : DuelManager.get().sessions()) {
                running.add(d.id());
                send(d, List.of());
            }
            stages.entrySet().removeIf(e -> {
                if (running.contains(e.getKey())) return false;
                clear(e.getKey(), e.getValue());
                return true;
            });
        });
        // attaque : envoyée tout de suite (le monstre détruit n'est déjà plus dans la vue)
        YgoEvents.DUEL_ACTION.register((id, events) -> {
            List<DuelEvent.AttackDeclared> attacks = events.stream()
                    .filter(DuelEvent.AttackDeclared.class::isInstance).map(DuelEvent.AttackDeclared.class::cast).toList();
            if (attacks.isEmpty() || server == null) return;
            for (DuelSession d : DuelManager.get().sessions()) if (d.id().equals(id)) send(d, attacks);
        });
    }

    private static void send(DuelSession duel, List<DuelEvent.AttackDeclared> attacks) {
        Stage stage = stages.computeIfAbsent(duel.id(), k -> place(duel));
        if (stage == null) return;
        List<Message.Holo> monsters = HologramScene.build(duel.engine().viewFor(DuelView.SPECTATOR), stage.sides);
        Map<Integer, Message.Holo> known = new HashMap<>(stage.last);
        monsters.forEach(m -> known.put(m.uid(), m));
        List<Message.HoloAttack> lunges = new ArrayList<>();
        for (DuelEvent.AttackDeclared a : attacks) {
            Message.Holo from = known.get(a.attackerUid());
            if (from == null) continue;
            Message.Holo to = known.get(a.targetUid());
            if (to != null) lunges.add(new Message.HoloAttack(from.uid(), to.x(), to.y(), to.z()));
            else {                                               // attaque directe : le devant du camp d'en face
                HologramScene.Side s = stage.sides[1 - from.camp()];
                lunges.add(new Message.HoloAttack(from.uid(), s.x() - s.dirX(), s.y(), s.z() - s.dirZ()));
            }
        }
        stage.last.clear();
        monsters.forEach(m -> stage.last.put(m.uid(), m));

        UUID[] seats = DuelManager.get().seats(duel.id());
        if (seats == null) return;
        var msg = new Message.HologramState(duel.id(), SleeveService.of(seats[0]),
                server.getPlayerList().getPlayer(seats[1]) == null ? SleeveService.BOT_SLEEVE : SleeveService.of(seats[1]),
                monsters, lunges);
        HologramScene.Side a = stage.sides[0], b = stage.sides[1];
        Vec3 center = new Vec3((a.x() + b.x()) / 2, a.y(), (a.z() + b.z()) / 2);
        stage.viewers.clear();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.level().dimension().toString().equals(stage.dimension) || p.position().distanceTo(center) > VIEW_RANGE) continue;
            stage.viewers.add(p.getUUID());
            YgoNetworking.send(p, msg);
        }
    }

    private static void clear(String id, Stage stage) {
        var msg = new Message.HologramState(id, Sleeves.CLASSIC, Sleeves.CLASSIC, List.of(), List.of());
        for (UUID u : stage.viewers) {
            ServerPlayer p = server.getPlayerList().getPlayer(u);
            if (p != null) YgoNetworking.send(p, msg);
        }
    }

    /** Grande table : les rangées de Monstres sont sur les cases du tapis, le camp 0 du côté de son joueur. */
    private static Stage bigTable(String dimension, Vec3 main, ServerPlayer[] camp) {
        for (var level : server.getAllLevels()) {
            if (!level.dimension().toString().equals(dimension)) continue;
            var state = level.getBlockState(net.minecraft.core.BlockPos.containing(main));
            if (!state.is(com.ygocraft.mod.block.YgoBlocks.DUEL_TABLE)
                    || state.getValue(com.ygocraft.mod.block.DuelTableBlock.PART) != com.ygocraft.mod.block.DuelTableBlock.MAIN) return null;
            var f = state.getValue(com.ygocraft.mod.block.DuelTableBlock.FACING);
            Vec3 axis = new Vec3(f.getStepX(), 0, f.getStepZ()), center = main.add(axis.scale(0.5));
            // +1 : le camp 0 est au bout « avant » de la table (côté du bloc principal)
            double k = camp[0] != null ? Math.signum(center.subtract(camp[0].position()).dot(axis))
                    : -Math.signum(center.subtract(camp[1].position()).dot(axis));
            if (k == 0) k = 1;
            double y = center.y + 0.34, dx = axis.x * k, dz = axis.z * k;
            return new Stage(dimension, new HologramScene.Side[]{
                    new HologramScene.Side(center.x - dx * 0.28, y, center.z - dz * 0.28, dx, dz, 0.5, 0.45f),
                    new HologramScene.Side(center.x + dx * 0.28, y, center.z + dz * 0.28, -dx, -dz, 0.5, 0.45f)});
        }
        return null;
    }

    /** Où dresser la scène : autour de la Table de duel, sinon entre les Duellistes (contre un bot : devant le joueur). */
    private static Stage place(DuelSession duel) {
        ServerPlayer[] camp = new ServerPlayer[2];
        for (UUID u : duel.duelists()) {
            ServerPlayer p = server.getPlayerList().getPlayer(u);
            int seat = duel.seatOf(u);
            if (p != null && camp[seat] == null) camp[seat] = p;
        }
        if (camp[0] == null && camp[1] == null) return null;
        var table = TableManager.tableOfDuel(duel.id());
        if (table != null) {
            Vec3 t = table.getValue();
            Vec3 d = camp[0] != null ? camp[0].position().subtract(t) : t.subtract(camp[1].position());
            // vers le camp 0, calé sur un côté de la table
            double dx = Math.abs(d.x) >= Math.abs(d.z) ? Math.signum(d.x) : 0, dz = dx == 0 ? Math.signum(d.z) : 0;
            if (dx == 0 && dz == 0) dz = 1;
            Stage big = bigTable(table.getKey(), t, camp);
            if (big != null) return big;
            double y = t.y + 0.52;                       // au ras du plateau : une rangée par moitié de table
            return new Stage(table.getKey(), new HologramScene.Side[]{
                    new HologramScene.Side(t.x + dx * 0.35, y, t.z + dz * 0.35, -dx, -dz, 0.36, 0.35f),
                    new HologramScene.Side(t.x - dx * 0.35, y, t.z - dz * 0.35, dx, dz, 0.36, 0.35f)});
        }
        ServerPlayer first = camp[0] != null ? camp[0] : camp[1];
        Vec3 look = Vec3.directionFromRotation(0, first.getYRot());
        Vec3 a = camp[0] != null ? camp[0].position() : camp[1].position().add(look.scale(8));
        Vec3 b = camp[1] != null ? camp[1].position() : a.add(look.scale(8));
        Vec3 flat = new Vec3(b.x - a.x, 0, b.z - a.z);
        double dist = flat.length();
        Vec3 dir = dist < 0.5 ? look : flat.scale(1 / dist);
        double ahead = Math.min(3, Math.max(1, dist * 0.3));
        return new Stage(first.level().dimension().toString(), new HologramScene.Side[]{
                new HologramScene.Side(a.x + dir.x * ahead, a.y, a.z + dir.z * ahead, dir.x, dir.z, 1.1, 1f),
                new HologramScene.Side(b.x - dir.x * ahead, b.y, b.z - dir.z * ahead, -dir.x, -dir.z, 1.1, 1f)});
    }
}
