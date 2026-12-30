package com.ygocraft.gametest;

import com.ygocraft.core.tutorial.Tutorial.Lesson;
import com.ygocraft.mod.client.screen.DuelScreen;
import com.ygocraft.mod.duel.DuelManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Lance un duel guidé dans le vrai client : la consigne s'affiche sur l'écran de duel (capture), puis on le quitte. */
public final class TutorialClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            ctx.waitTicks(40);                                                  // profil chargé, bouton annoncé
            ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(
                    net.minecraft.client.Minecraft.getInstance().player));
            ctx.waitTicks(10);
            ctx.takeScreenshot("80_tutoriel_bouton");
            ctx.setScreen(() -> null);
            String error = world.getServer().computeOnServer(server ->
                    DuelManager.get().startTutorial(server.getPlayerList().getPlayers().getFirst(), Lesson.SPELLS));
            if (error != null) throw new AssertionError("Duel guidé refusé : " + error);
            ctx.waitForScreen(DuelScreen.class);
            ctx.waitTicks(80);
            ctx.takeScreenshot("80_tutoriel");
            world.getServer().runOnServer(server -> DuelManager.get().unduel(server.getPlayerList().getPlayers().getFirst()));
            ctx.waitTicks(10);
            ctx.setScreen(() -> null);
        }
    }
}
