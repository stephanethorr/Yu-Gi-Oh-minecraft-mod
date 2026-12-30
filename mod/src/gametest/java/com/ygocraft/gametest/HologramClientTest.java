package com.ygocraft.gametest;

import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.mod.client.network.YgoClientNetworking;
import com.ygocraft.mod.client.render.HologramRenderer;
import com.ygocraft.mod.client.screen.DuelScreen;
import com.ygocraft.mod.duel.DuelManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Hologrammes : duel contre le bot, puis on ferme l'écran et on regarde les monstres dans le monde. */
public final class HologramClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().waitFor(server -> com.ygocraft.mod.profile.ProfileManager.get()
                    .online(server.getPlayerList().getPlayers().getFirst().getUUID()).map(p -> p.starterGranted()).orElse(false), 20 * 20);
            var home = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().position());
            look(world, 14);                                   // la scène est dressée devant le regard au début du duel
            ctx.waitTicks(10);
            String error = world.getServer().computeOnServer(server ->
                    DuelManager.get().startBotDuel(server.getPlayerList().getPlayers().getFirst()));
            if (error != null) throw new AssertionError("Duel contre le bot refusé : " + error);
            ctx.waitForScreen(DuelScreen.class);
            ctx.waitTicks(20);

            summonBothSides(ctx);
            ctx.setScreen(() -> null);
            look(world, 14);
            ctx.waitTicks(100);                                // illustrations téléchargées, apparition finie
            int shown = ctx.computeOnClient(mc -> HologramRenderer.shown());
            long onField = YgoClientNetworking.DUEL.view().cards().stream().filter(c -> c.zone() == ZoneType.MONSTER_ZONE).count();
            if (onField == 0 || shown != onField)
                throw new AssertionError("Hologrammes affichés : " + shown + ", monstres sur le Terrain : " + onField);
            ctx.takeScreenshot("80_hologrammes");

            // face verso : on finit le tour, puis on pose un monstre ; vue de côté pour voir les deux camps
            ctx.runOnClient(mc -> mc.gui.setScreen(new DuelScreen()));
            ctx.waitTicks(5);
            endTurn(ctx);
            if (YgoClientNetworking.DUEL.closed() == null) setMonster(ctx);
            ctx.setScreen(() -> null);
            move(world, 3.5, 1.2, 1, 40, 25);
            ctx.waitTicks(40);
            ctx.takeScreenshot("81_hologrammes_face_verso");
            world.getServer().runOnServer(server ->
                    DuelManager.get().playing(server.getPlayerList().getPlayers().getFirst().getUUID())
                            .ifPresent(id -> DuelManager.get().cancel(id, "test")));
            ctx.waitTicks(60);
            if (ctx.computeOnClient(mc -> HologramRenderer.shown()) != 0)
                throw new AssertionError("Hologrammes encore là après la fin du duel");
            ctx.setScreen(() -> null);

            // à la Table de duel (Maj + clic = contre le bot) : les monstres flottent au-dessus
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst()
                    .teleportTo(home.x, home.y, home.z));
            ctx.waitTicks(5);
            look(world, 35);
            ctx.waitTicks(10);
            world.getServer().runOnServer(server -> {
                var p = server.getPlayerList().getPlayers().getFirst();
                var pos = p.blockPosition().south(2);
                var state = com.ygocraft.mod.block.YgoBlocks.DUEL_TABLE.defaultBlockState()
                        .setValue(com.ygocraft.mod.block.DuelTableBlock.FACING, net.minecraft.core.Direction.SOUTH)
                        .setValue(com.ygocraft.mod.block.DuelTableBlock.PART, com.ygocraft.mod.block.DuelTableBlock.MAIN);
                p.level().setBlockAndUpdate(pos, state);
                state.getBlock().setPlacedBy(p.level(), pos, state, p, net.minecraft.world.item.ItemStack.EMPTY);
                for (var part : java.util.List.of(pos.east(), pos.west(), pos.south(), pos.south().east(), pos.south().west()))
                    if (!p.level().getBlockState(part).is(com.ygocraft.mod.block.YgoBlocks.DUEL_TABLE))
                        throw new AssertionError("Grande table incomplète en " + part);
                com.ygocraft.mod.duel.TableManager.onUse(p, com.ygocraft.mod.block.DuelTableBlock.key(p.level(), pos),
                        net.minecraft.world.phys.Vec3.atCenterOf(pos), true);
            });
            ctx.waitForScreen(DuelScreen.class);
            ctx.waitTicks(20);
            summonBothSides(ctx);
            ctx.setScreen(() -> null);
            ctx.waitTicks(80);
            move(world, 2.6, 0, 2.5, 90, 14);                  // vue de côté : les deux moitiés de la Table
            ctx.waitTicks(20);
            ctx.takeScreenshot("82_hologrammes_table");
            // casser un coin de la table : toute la table tombe
            world.getServer().runOnServer(server -> {
                var p = server.getPlayerList().getPlayers().getFirst();
                var main = net.minecraft.core.BlockPos.containing(home.x, home.y, home.z).south(2);
                p.level().destroyBlock(main.south().east(), false);
                for (var part : java.util.List.of(main, main.east(), main.west(), main.south(), main.south().west()))
                    if (!p.level().getBlockState(part).isAir()) throw new AssertionError("Morceau de table resté en " + part);
            });
        }
    }

    private static void summonBothSides(ClientGameTestContext ctx) {
        for (int turn = 0; turn < 8; turn++) {
            DuelScreenClientTest.waitForOurTurn(ctx);
            if (YgoClientNetworking.DUEL.closed() != null) return;
            int me = YgoClientNetworking.DUEL.bottomPlayer();
            if (DuelScreenClientTest.myAttackers(me).isEmpty()) DuelScreenClientTest.summonAnyMonster(ctx, me);
            if (!DuelScreenClientTest.myAttackers(me).isEmpty() && YgoClientNetworking.DUEL.view().cards().stream()
                    .anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() != me)) return;
            endTurn(ctx);
        }
    }

    /** « Phase suivante » jusqu'à notre tour d'après. */
    private static void endTurn(ClientGameTestContext ctx) {
        int turn = YgoClientNetworking.DUEL.view().turnNumber();
        for (int i = 0; i < 10 && YgoClientNetworking.DUEL.closed() == null
                && YgoClientNetworking.DUEL.view().turnNumber() == turn; i++) {
            DuelScreenClientTest.waitForOurTurn(ctx);
            ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickButton("ygocraft.prompt.next_phase"));
            ctx.waitTicks(20);
        }
        DuelScreenClientTest.waitForOurTurn(ctx);
    }

    private static void setMonster(ClientGameTestContext ctx) {
        int me = YgoClientNetworking.DUEL.bottomPlayer();
        for (var c : YgoClientNetworking.DUEL.view().cards().stream()
                .filter(v -> v.zone() == ZoneType.HAND && v.controller() == me).toList()) {
            ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickCard(c.uid()));
            ctx.waitTicks(2);
            boolean monster = ctx.computeOnClient(mc -> ((DuelScreen) mc.gui.screen()).testButtonKeys()
                    .containsAll(java.util.List.of("ygocraft.ui.action.set", "ygocraft.ui.action.summon")));
            if (!monster) continue;
            ctx.runOnClient(mc -> ((DuelScreen) mc.gui.screen()).testClickButton("ygocraft.ui.action.set"));
            ctx.waitTicks(10);
            return;
        }
    }

    private static void move(TestSingleplayerContext world, double dx, double dy, double dz, float yaw, float pitch) {
        world.getServer().runOnServer(server -> {
            var p = server.getPlayerList().getPlayers().getFirst();
            p.connection.teleport(new net.minecraft.world.entity.PositionMoveRotation(p.position().add(dx, dy, dz),
                    net.minecraft.world.phys.Vec3.ZERO, yaw, pitch), java.util.Set.of());
        });
    }

    private static void look(TestSingleplayerContext world, float pitch) {
        world.getServer().runOnServer(server -> {
            var p = server.getPlayerList().getPlayers().getFirst();
            p.connection.teleport(new net.minecraft.world.entity.PositionMoveRotation(p.position(),
                    net.minecraft.world.phys.Vec3.ZERO, 0, pitch), java.util.Set.of());
        });
    }
}
