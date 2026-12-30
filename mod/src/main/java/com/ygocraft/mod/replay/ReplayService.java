package com.ygocraft.mod.replay;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.ygocraft.core.duel.DuelSession;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.replay.ReplayOp;
import com.ygocraft.core.replay.ReplayPlayer;
import com.ygocraft.core.replay.ReplayStore;
import com.ygocraft.engine.DuelConfig;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardRepository;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.data.CardDataReloader;
import com.ygocraft.mod.duel.DuelManager;
import com.ygocraft.mod.network.ModInfo;
import com.ygocraft.mod.network.YgoNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * « Revoir ses duels » : enregistre chaque duel terminé et le rejoue sur l'écran de duel, en lecture seule. État en
 * mémoire : thread serveur uniquement ; disque et moteur de relecture : un exécuteur à part.
 */
public final class ReplayService {
    private ReplayService() {}

    private static final String PREFIX = "replay:";
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ygocraft-replay");
        t.setDaemon(true);                                    // sinon le jeu ne se ferme plus
        t.setPriority(Thread.NORM_PRIORITY - 1);
        return t;
    });

    private record Recording(long seed, DuelConfig config) {}

    private static final class Viewing {
        final String id;
        final Message.DuelOpened opened;
        final ReplayPlayer.Result result;
        final List<Integer> turns;
        int index, seq;

        Viewing(String id, Message.DuelOpened opened, ReplayPlayer.Result result) {
            this.id = id;
            this.opened = opened;
            this.result = result;
            this.turns = result.frames().stream().map(f -> f.view().turnNumber()).toList();
        }
    }

    private static final Map<String, Recording> recordings = new HashMap<>();
    private static final Map<UUID, Viewing> viewings = new HashMap<>();
    private static int nextViewing;

    public static void init() {
        // à l'arrêt du serveur : on attend les replays en cours d'écriture
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            try { IO.submit(() -> { }).get(10, TimeUnit.SECONDS); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            catch (ExecutionException | TimeoutException e) { YgoCraftMod.LOG.warn("Replays not fully saved", e); }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> viewings.remove(listener.getPlayer().getUUID()));
    }

    // ------------------------------------------------------------------ enregistrement

    public static void started(String duelId, long seed, DuelConfig config) { recordings.put(duelId, new Recording(seed, config)); }

    public static void forget(String duelId) { recordings.remove(duelId); }

    /** Duel terminé : une copie pour chaque joueur humain, avec son camp. */
    public static void finished(MinecraftServer server, DuelSession s, UUID bot) {
        Recording rec = recordings.remove(s.id());
        if (rec == null || server == null) return;
        ReplayStore store = store(server);
        long now = System.currentTimeMillis();
        for (UUID member : s.duelists()) {
            if (member.equals(bot)) continue;
            var replay = s.replay(s.seatOf(member), ModInfo.version(), now, rec.seed(), rec.config());
            IO.execute(() -> {
                try { store.save(member, replay); }
                catch (IOException | RuntimeException e) { YgoCraftMod.LOG.warn("Could not save replay of duel {}", s.id(), e); }
            });
        }
    }

    private static ReplayStore store(MinecraftServer server) {
        return new ReplayStore(server.getWorldPath(LevelResource.ROOT).resolve("ygocraft").resolve("replays"));
    }

    // ------------------------------------------------------------------ commandes

    /** {@code /ygo replay} : ses derniers duels, avec un bouton [Revoir] ; {@code /ygo replay <n>} : le revoir. */
    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("replay")
                .executes(ctx -> { list(ctx.getSource().getPlayerOrException()); return 1; })
                .then(Commands.argument("id", LongArgumentType.longArg(0)).executes(ctx -> {
                    open(ctx.getSource().getPlayerOrException(), LongArgumentType.getLong(ctx, "id"));
                    return 1;
                }));
    }

    private static void list(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        ReplayStore store = store(server);
        UUID uuid = player.getUUID();
        IO.execute(() -> {
            List<ReplayStore.Entry> entries;
            try { entries = store.list(uuid); }
            catch (IOException e) { YgoCraftMod.LOG.warn("Could not list replays", e); entries = List.of(); }
            List<ReplayStore.Entry> found = entries;
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayer(uuid);
                if (p == null) return;
                if (found.isEmpty()) { p.sendSystemMessage(Component.translatable("ygocraft.replay.empty")); return; }
                p.sendSystemMessage(Component.translatable("ygocraft.replay.list", found.size()));
                var date = DateTimeFormatter.ofPattern("dd/MM HH:mm").withZone(ZoneId.systemDefault());
                for (var e : found) {
                    var r = e.replay();
                    String result = r.winner() == r.viewer() ? "won" : r.winner() == 1 - r.viewer() ? "lost" : "draw";
                    Component watch = Component.translatable("ygocraft.replay.watch").withStyle(st -> st.withColor(0x55FF55)
                            .withUnderlined(true).withClickEvent(new ClickEvent.RunCommand("ygo replay " + e.id())));
                    p.sendSystemMessage(Component.translatable("ygocraft.replay.entry", date.format(Instant.ofEpochMilli(r.savedAt())),
                            r.names().get(0), r.names().get(1), Component.translatable("ygocraft.replay." + result), r.turns())
                            .append(" ").append(watch));
                }
            });
        });
    }

    private static void open(ServerPlayer player, long id) {
        MinecraftServer server = player.level().getServer();
        UUID uuid = player.getUUID();
        if (DuelManager.get().isBusy(uuid)) { player.sendSystemMessage(Component.translatable("ygocraft.command.error.busy")); return; }
        ReplayStore store = store(server);
        CardRepository cards = CardDataReloader.catalog();
        IO.execute(() -> {
            var replay = store.load(uuid, id).orElse(null);
            var result = replay == null ? null : ReplayPlayer.play(replay, cards, YgoCraftMod.SCRIPTS);
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayer(uuid);
                if (p == null || DuelManager.get().isBusy(uuid)) return;
                if (replay == null) { p.sendSystemMessage(Component.translatable("ygocraft.replay.missing")); return; }
                if (result.frames().isEmpty()) {
                    p.sendSystemMessage(Component.translatable("ygocraft.replay.diverged", replay.modVersion()));
                    return;
                }
                if (result.diverged()) p.sendSystemMessage(Component.translatable("ygocraft.replay.diverged", replay.modVersion()));
                String duelId = PREFIX + ++nextViewing;
                Viewing v = new Viewing(duelId, new Message.DuelOpened(duelId, -2 - replay.viewer(), replay.names(),
                        List.of("", ""), replay.memberNames()), result);
                viewings.put(uuid, v);
                YgoNetworking.send(p, v.opened);
                show(p, v, true);
            });
        });
    }

    // ------------------------------------------------------------------ lecture

    /** @return true si l'action visait une relecture (elle n'est alors pas transmise aux duels). */
    public static boolean onAction(ServerPlayer player, Message.DuelActionMsg msg) {
        if (!msg.duelId().startsWith(PREFIX)) return false;
        Viewing v = viewings.get(player.getUUID());
        if (v == null || !v.id.equals(msg.duelId())) return true;
        if (msg.action() instanceof Action.Surrender || DuelManager.get().isBusy(player.getUUID())) {
            viewings.remove(player.getUUID());
            YgoNetworking.send(player, new Message.DuelClosed(v.id, -1, "ygocraft.duel.end." + DuelSession.REASON_CANCELLED));
        } else if (msg.action() instanceof Action.Select s && s.uids().size() == 1) {
            int target = ReplayOp.target(s.uids().getFirst(), v.index, v.turns);
            if (target == v.index) return true;
            boolean forward = target == v.index + 1;
            v.index = target;
            if (!forward) YgoNetworking.send(player, v.opened);     // saut ou retour : l'écran repart de zéro
            show(player, v, forward);
        }
        return true;
    }

    private static void show(ServerPlayer player, Viewing v, boolean animate) {
        var frame = v.result.frames().get(v.index);
        v.seq++;
        YgoNetworking.send(player, new Message.DuelSnapshot(v.id, v.seq, frame.view(), animate ? frame.events() : List.of()));
        YgoNetworking.send(player, new Message.DuelPrompt(v.id, v.seq, Message.PromptKind.WAIT, -1,
                (v.index + 1) + "/" + v.result.frames().size(), false, List.of(), 0));
    }
}
