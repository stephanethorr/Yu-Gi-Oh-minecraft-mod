package com.ygocraft.mod.replay;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.ygocraft.core.duel.DuelSession;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.replay.Replay;
import com.ygocraft.core.replay.ReplayPlayer;
import com.ygocraft.core.replay.ReplayStore;
import com.ygocraft.engine.DuelConfig;
import com.ygocraft.engine.card.CardRepository;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.data.CardDataReloader;
import com.ygocraft.mod.duel.DuelManager;
import com.ygocraft.mod.network.ModInfo;
import com.ygocraft.mod.network.YgoNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

    private static final Map<String, Recording> recordings = new HashMap<>();
    private static final Set<UUID> loading = new HashSet<>();                  // une relecture en préparation par joueur
    private static int nextViewing;

    public static void init() {
        // à l'arrêt du serveur : on attend les replays en cours d'écriture
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            try { IO.submit(() -> { }).get(10, TimeUnit.SECONDS); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            catch (ExecutionException | TimeoutException e) { YgoCraftMod.LOG.warn("Replays not fully saved", e); }
        });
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
        if (!loading.add(uuid)) return;
        ReplayStore store = store(server);
        CardRepository cards = CardDataReloader.catalog();
        IO.execute(() -> {
            var replay = store.load(uuid, id).orElse(null);
            var result = replay == null ? null : ReplayPlayer.play(replay, cards, YgoCraftMod.SCRIPTS);
            server.execute(() -> {
                loading.remove(uuid);
                ServerPlayer p = server.getPlayerList().getPlayer(uuid);
                if (p == null || DuelManager.get().isBusy(uuid)) return;
                if (replay == null) { p.sendSystemMessage(Component.translatable("ygocraft.replay.missing")); return; }
                if (result.diverged()) p.sendSystemMessage(Component.translatable("ygocraft.replay.diverged", replay.modVersion()));
                if (result.frames().isEmpty()) return;
                send(p, replay, result.frames());
            });
        });
    }

    /** Les images vues par ce joueur, d'un bloc : la lecture (et le favori) se font chez lui. */
    private static void send(ServerPlayer player, Replay replay, List<ReplayPlayer.Frame> frames) {
        String id = PREFIX + ++nextViewing;
        YgoNetworking.send(player, new Message.DuelOpened(id, -2 - replay.viewer(), replay.names(), List.of("", ""),
                replay.memberNames()));
        for (int i = 0; i < frames.size(); i++)
            YgoNetworking.send(player, new Message.DuelSnapshot(id, i, frames.get(i).view(), frames.get(i).events()));
        // invite finale : l'envoi est complet, avec la date du duel (nom du favori)
        YgoNetworking.send(player, new Message.DuelPrompt(id, frames.size(), Message.PromptKind.WAIT, -1,
                Long.toString(replay.savedAt()), false, List.of(), 0));
    }
}
