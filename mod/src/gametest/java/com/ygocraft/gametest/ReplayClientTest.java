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
                for (var c : duel.view().cards()) {
                    if (c.zone() != ZoneType.HAND) continue;
                    if (c.hidden() == (c.controller() == duel.bottomPlayer()))
                        throw new AssertionError("Vue incorrecte : main " + c);
                }
                var problems = ((DuelScreen) mc.gui.screen()).testLayoutProblems();
                if (!problems.isEmpty()) throw new AssertionError("Mise en page : " + problems);
            });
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
        }
    }

    private static void send(Action action) {
        var duel = YgoClientNetworking.DUEL;
        YgoClientNetworking.send(new Message.DuelActionMsg(duel.duelId(), duel.seq(), action));
    }

    private static int position(ClientGameTestContext ctx) {
        return ctx.computeOnClient(mc -> Integer.parseInt(YgoClientNetworking.DUEL.prompt().trigger().split("/")[0]));
    }
}
