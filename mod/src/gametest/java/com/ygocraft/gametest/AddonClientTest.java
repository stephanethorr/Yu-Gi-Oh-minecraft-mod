package com.ygocraft.gametest;

import com.ygocraft.mod.client.screen.BinderScreen;
import com.ygocraft.mod.profile.ProfileManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.ChatScreen;

/** Add-on d'exemple (examples/addon) dans le vrai jeu : sa fonction de datapack et sa carte ; captures « 90_addon_… ». */
public final class AddonClientTest implements FabricClientGameTest {
    private static final long CARD = 990000001L;

    @Override
    public void runTest(ClientGameTestContext ctx) {
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().waitFor(s -> ProfileManager.get().online(s.getPlayerList().getPlayers().getFirst().getUUID()).isPresent(), 400);
            long before = world.getServer().computeOnServer(s ->
                    ProfileManager.get().online(s.getPlayerList().getPlayers().getFirst().getUUID()).orElseThrow().wallet());
            // le kit de départ peut déjà contenir la carte (son extension est débloquée) : on compte la différence
            int owned = world.getServer().computeOnServer(s -> ProfileManager.get().online(s.getPlayerList().getPlayers()
                    .getFirst().getUUID()).orElseThrow().collectionView().getOrDefault(CARD, 0));
            world.getServer().runOnServer(s -> {
                var source = s.createCommandSourceStack();
                s.getCommands().performPrefixedCommand(source, "function ygocraft_addon_example:reward");
                s.getCommands().performPrefixedCommand(source, "ygo admin card @a " + CARD);
            });
            ctx.waitTicks(20);
            String state = world.getServer().computeOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                var profile = ProfileManager.get().online(player.getUUID()).orElseThrow();
                return (profile.wallet() - before) + " points, carte +" + (profile.collectionView().getOrDefault(CARD, 0) - owned);
            });
            if (!state.equals("50 points, carte +1")) throw new AssertionError("Fonction de l'add-on : " + state);
            ctx.setScreen(() -> new ChatScreen("", false));
            ctx.waitTicks(10);
            ctx.takeScreenshot("90_addon_1_fonction");
            ctx.setScreen(() -> null);
            world.getServer().runOnServer(s -> com.ygocraft.mod.collection.CollectionService.openFor(s.getPlayerList().getPlayers().getFirst()));
            ctx.waitForScreen(BinderScreen.class);
            ctx.waitTicks(40);
            ctx.takeScreenshot("90_addon_2_classeur");
            ctx.setScreen(() -> null);
        }
    }
}
