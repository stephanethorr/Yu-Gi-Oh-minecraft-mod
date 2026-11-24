package com.ygocraft.gametest;

import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import com.ygocraft.mod.client.screen.DuelScreen;
import com.ygocraft.mod.duel.DuelManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.util.List;

/**
 * Lance le VRAI client Minecraft (sur GitHub Actions, écran virtuel), démarre un duel contre le
 * bot et joue quelques actions en passant par le vrai code de l'écran. Des captures sont
 * enregistrées à chaque étape (artefact « screenshots » du build GitHub).
 */
public final class DuelScreenClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();

            world.getServer().runOnServer(server ->
                    DuelManager.get().startBotDuel(server.getPlayerList().getPlayers().getFirst()));
            ctx.waitForScreen(DuelScreen.class);
            ctx.waitTicks(20);
            ctx.takeScreenshot("01_duel_ouvert");

            // attendre notre tour (le bot joue peut-être en premier)
            ctx.waitFor(mc -> {
                var p = YgoClientNetworking.DUEL.prompt();
                return p != null && p.kind() == PromptKind.OPEN;
            }, 20 * 60);
            ctx.waitTicks(5);
            ctx.takeScreenshot("02_notre_tour");

            // sélectionner un monstre de Niveau <= 4 de notre main, puis « Invoquer »
            int me = YgoClientNetworking.DUEL.bottomPlayer();
            List<CardView> hand = YgoClientNetworking.DUEL.view().cards().stream()
                    .filter(c -> c.zone() == ZoneType.HAND && c.controller() == me).toList();
            boolean summoned = false;
            for (CardView c : hand) {
                ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickCard(c.uid()));
                ctx.waitTicks(2);
                boolean canSummon = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testButtonKeys()
                        .contains("ygocraft.ui.action.summon"));
                if (!canSummon) continue;
                ctx.takeScreenshot("03_carte_selectionnee");
                ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickButton("ygocraft.ui.action.summon"));
                ctx.waitTicks(10);
                if (YgoClientNetworking.DUEL.view().cards().stream()
                        .anyMatch(v -> v.zone() == ZoneType.MONSTER_ZONE && v.controller() == me)) {
                    summoned = true;
                    break;
                }
                // Niveau 5+ sans sacrifice : le serveur refuse → on annule le mode sélection et on essaie la suivante
                ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickButton("ygocraft.ui.cancel"));
            }
            ctx.takeScreenshot("04_apres_invocation");
            if (!summoned) throw new AssertionError("Aucun monstre n'a pu être invoqué depuis l'écran de duel");

            // fin de tour puis quelques tours du bot
            for (int i = 0; i < 3; i++) {
                ctx.runOnClient(mc -> {
                    if (mc.gui.screen() instanceof DuelScreen s) s.testClickButton("ygocraft.prompt.next_phase");
                });
                ctx.waitTicks(10);
            }
            ctx.waitTicks(20 * 8);
            ctx.takeScreenshot("05_quelques_tours_plus_tard");

            if (YgoClientNetworking.DUEL.lastErrorKey() != null)
                System.out.println("[YGOCraft test] dernière erreur affichée : " + YgoClientNetworking.DUEL.lastErrorKey());
        }
    }
}
