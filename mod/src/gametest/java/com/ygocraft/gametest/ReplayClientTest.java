package com.ygocraft.gametest;

import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.replay.ReplayOp;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import com.ygocraft.mod.client.replay.ReplayPlayback;
import com.ygocraft.mod.client.screen.DuelScreen;
import com.ygocraft.mod.duel.DuelManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.util.List;

/** Un duel contre le bot, abandonné, puis revu avec {@code /ygo replay}. */
public final class ReplayClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().waitFor(server -> com.ygocraft.mod.profile.ProfileManager.get()
                    .online(server.getPlayerList().getPlayers().getFirst().getUUID()).map(p -> p.starterGranted()).orElse(false), 20 * 20);
            String error = world.getServer().computeOnServer(server ->
                    DuelManager.get().startBotDuel(server.getPlayerList().getPlayers().getFirst()));
            if (error != null) throw new AssertionError(error);
            ctx.waitForScreen(DuelScreen.class);
            for (int i = 0; i < 40; i++) {                                   // quelques actions à enregistrer
                ctx.runOnClient(mc -> {
                    var duel = YgoClientNetworking.DUEL;
                    var prompt = duel.prompt();
                    if (prompt == null || prompt.seq() != duel.seq()) return;
                    Action action = prompt.kind() == Message.PromptKind.OPEN ? new Action.NextPhase()
                            : prompt.kind() == Message.PromptKind.RESPOND ? new Action.Pass() : null;
                    if (action != null) send(action);
                });
                ctx.waitTicks(8);
            }
            world.getServer().runOnServer(server -> DuelManager.get().forfeit(server.getPlayerList().getPlayers().getFirst()));
            ctx.waitTicks(40);                                               // fin du duel et écriture (hors thread serveur)
            ctx.setScreen(() -> null);

            long id = world.getServer().computeOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                var dir = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("ygocraft").resolve("replays");
                try {
                    var saved = new com.ygocraft.core.replay.ReplayStore(dir).list(player.getUUID());
                    if (saved.size() != 1) throw new AssertionError("Replays enregistrés : " + saved.size());
                    return saved.getFirst().id();
                } catch (java.io.IOException e) { throw new AssertionError(e); }
            });
            world.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(
                    server.getPlayerList().getPlayers().getFirst().createCommandSourceStack(), "ygo replay " + id));
            ctx.waitForScreen(DuelScreen.class);
            ctx.waitTicks(10);
            int first = position(ctx);
            if (first != 1) throw new AssertionError("La relecture doit commencer à l'étape 1 : " + first);
            for (int i = 0; i < 3; i++) {
                ctx.runOnClient(mc -> ReplayPlayback.control(ReplayOp.NEXT_TURN));
                ctx.waitTicks(10);
            }
            if (position(ctx) <= first) throw new AssertionError("La relecture n'avance pas");
            ctx.runOnClient(mc -> {
                var duel = YgoClientNetworking.DUEL;
                if (!duel.isReplay()) throw new AssertionError("Pas en mode relecture");
                for (var c : duel.view().cards())
                    if (c.zone() == ZoneType.HAND && c.hidden()) throw new AssertionError("Les deux mains doivent être visibles : " + c);
                ReplayPlayback.toggleTheirs();
                for (var c : duel.view().cards())
                    if (c.zone() == ZoneType.HAND && c.hidden() == (c.controller() == duel.bottomPlayer()))
                        throw new AssertionError("Main adverse non cachée : " + c);
                ReplayPlayback.toggleTheirs();
                var problems = ((DuelScreen) mc.gui.screen()).testLayoutProblems();
                if (!problems.isEmpty()) throw new AssertionError("Mise en page : " + problems);
                var screen = (DuelScreen) mc.gui.screen();
                // chaque pile non vide, des deux joueurs, s'ouvre en relecture
                for (boolean mine : new boolean[]{true, false})
                    for (var zone : List.of(ZoneType.EXTRA_DECK, ZoneType.GRAVEYARD, ZoneType.BANISHED)) {
                        int player = mine ? duel.bottomPlayer() : 1 - duel.bottomPlayer();
                        if (duel.view().cards().stream().noneMatch(c -> c.zone() == zone && c.controller() == player)) continue;
                        if (!screen.testOpenPile(mine, zone)) throw new AssertionError("Pile non consultable : " + mine + " " + zone);
                        screen.testClosePile();
                    }
            });
            int before = position(ctx);
            ctx.runOnClient(mc -> ReplayPlayback.control(ReplayOp.BACK_MANY));
            ctx.waitTicks(5);
            if (position(ctx) != Math.max(1, before - ReplayOp.MANY)) throw new AssertionError("Recul de 5 : " + position(ctx));
            ctx.runOnClient(mc -> ReplayPlayback.seek(before - 1));
            ctx.waitTicks(60);                                               // illustrations
            ctx.takeScreenshot("90_replay");
            ctx.runOnClient(mc -> ReplayPlayback.toggleKept());              // favori : écrit sur ce PC
            ctx.waitTicks(20);
            if (!ctx.computeOnClient(mc -> ReplayPlayback.kept())) throw new AssertionError("Favori non enregistré");
            ctx.runOnClient(mc -> mc.gui.screen().onClose());
            ctx.waitTicks(10);
            if (ctx.computeOnClient(mc -> mc.gui.screen() instanceof DuelScreen)) throw new AssertionError("Quitter doit fermer l'écran");

            // bouton du Classeur : la liste des duels s'affiche dans le chat ouvert
            world.getServer().runOnServer(server ->
                    com.ygocraft.mod.collection.CollectionService.openFor(server.getPlayerList().getPlayers().getFirst()));
            ctx.waitForScreen(com.ygocraft.mod.client.screen.BinderScreen.class);
            ctx.waitTicks(20);
            if (!ctx.computeOnClient(mc -> ((com.ygocraft.mod.client.screen.BinderScreen) mc.gui.screen()).testClick("tab:replay")))
                throw new AssertionError("Bouton de relecture absent du Classeur");
            ctx.waitForScreen(com.ygocraft.mod.client.replay.ReplayListScreen.class);
            ctx.waitTicks(20);
            ctx.takeScreenshot("91_replay_liste");
            ctx.setScreen(() -> null);
            tagReplay(ctx, world);
        }
    }

    /** Un 2 contre 2 (trois joueurs factices) enregistré par le serveur, puis revu à l'écran. */
    private static void tagReplay(ClientGameTestContext ctx, TestSingleplayerContext world) {
        List<java.util.UUID> others = List.of(java.util.UUID.randomUUID(), java.util.UUID.randomUUID(), java.util.UUID.randomUUID());
        world.getServer().runOnServer(server -> {
            for (int i = 0; i < 3; i++) join(server, others.get(i), "Duo" + i);
        });
        world.getServer().waitFor(server -> others.stream()
                .allMatch(u -> com.ygocraft.mod.profile.ProfileManager.get().online(u).isPresent()), 20 * 20);
        world.getServer().runOnServer(server -> {
            var me = server.getPlayerList().getPlayers().getFirst();
            var players = others.stream().map(u -> server.getPlayerList().getPlayer(u)).toList();
            String[] error = new String[1];
            String id = DuelManager.get().startTag(List.of(me, players.get(0)), List.of(players.get(1), players.get(2)), error);
            if (id == null) throw new AssertionError("2 contre 2 refusé : " + error[0]);
            var all = java.util.stream.Stream.concat(java.util.stream.Stream.of(me), players.stream()).toList();
            for (int seq = 0; seq < 120; seq++)                          // seul le bon joueur au bon numéro est accepté
                for (var p : all)
                    for (Action a : new Action[]{new Action.Pass(), new Action.NextPhase()})
                        DuelManager.get().onDuelAction(p, new Message.DuelActionMsg(id, seq, a));
            DuelManager.get().forfeit(players.get(2));
        });
        ctx.waitTicks(40);
        ctx.setScreen(() -> null);
        long id = world.getServer().computeOnServer(server -> {
            var dir = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("ygocraft").resolve("replays");
            try {
                return new com.ygocraft.core.replay.ReplayStore(dir)
                        .list(server.getPlayerList().getPlayers().getFirst().getUUID()).getFirst().id();
            } catch (java.io.IOException e) { throw new AssertionError(e); }
        });
        world.getServer().runOnServer(server -> server.getCommands().performPrefixedCommand(
                server.getPlayerList().getPlayers().getFirst().createCommandSourceStack(), "ygo replay " + id));
        ctx.waitForScreen(DuelScreen.class);
        ctx.waitTicks(10);
        ctx.runOnClient(mc -> ReplayPlayback.seek(Integer.MAX_VALUE));
        ctx.waitTicks(60);
        ctx.runOnClient(mc -> {
            var duel = YgoClientNetworking.DUEL;
            if (!duel.isReplay() || !duel.view().isTag()) throw new AssertionError("Pas une relecture en 2 contre 2");
            if (duel.view().turnNumber() < 3) throw new AssertionError("Le 2 contre 2 n'a pas avancé : tour " + duel.view().turnNumber());
            var problems = ((DuelScreen) mc.gui.screen()).testLayoutProblems();
            if (!problems.isEmpty()) throw new AssertionError("Mise en page 2v2 : " + problems);
        });
        ctx.takeScreenshot("92_replay_2v2");
        ctx.runOnClient(mc -> mc.gui.screen().onClose());
    }

    private static void join(net.minecraft.server.MinecraftServer server, java.util.UUID id, String name) {
        var me = server.getPlayerList().getPlayers().getFirst();
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
                new com.mojang.authlib.GameProfile(id, name), false);
        var player = new net.minecraft.server.level.ServerPlayer(server, me.level(), cookie.gameProfile(), cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
    }

    private static void send(Action action) {
        var duel = YgoClientNetworking.DUEL;
        YgoClientNetworking.send(new Message.DuelActionMsg(duel.duelId(), duel.seq(), action));
    }

    private static int position(ClientGameTestContext ctx) {
        return ctx.computeOnClient(mc -> Integer.parseInt(YgoClientNetworking.DUEL.prompt().trigger().split("/")[0]));
    }
}
