package com.ygocraft.gametest;

import com.ygocraft.mod.block.YgoBlocks;
import com.ygocraft.mod.entity.BoosterVillagers;
import com.ygocraft.mod.entity.DuelistEntity;
import com.ygocraft.mod.entity.MerchantEntity;
import com.ygocraft.mod.item.SealedBoosterItem;
import com.ygocraft.mod.places.Places;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/** Lieux à découvrir : chaque structure est posée par {@code /place}, son contenu vérifié, puis capturée (« places_… »). */
public final class PlacesClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            villagerTakesJob(ctx, world);
            world.getServer().runOnServer(server -> run(server, "gamemode spectator @a"));
            BlockPos spawn = world.getServer().computeOnServer(server -> player(server).blockPosition());
            String[] names = {"shop", "arena", "ruins", "zone"};
            for (int i = 0; i < names.length; i++) {
                String name = names[i];
                BlockPos at = spawn.offset((i + 1) * 96, 0, 0);
                world.getServer().runOnServer(server -> run(server, "tp @a " + at.getX() + " " + (at.getY() + 20) + " " + at.getZ()));
                ctx.waitTicks(20);
                world.getConnection().waitForChunksRender();
                world.getServer().runOnServer(server ->
                        run(server, "place structure ygocraft:places/" + name + " " + at.getX() + " " + at.getY() + " " + at.getZ()));
                ctx.waitTicks(20);                                   // les duellistes prennent leur nom au premier tick
                String view = world.getServer().computeOnServer(server -> check(server, name, at));
                world.getServer().runOnServer(server -> run(server, view));
                ctx.waitTicks(40);
                world.getConnection().waitForChunksRender();
                ctx.takeScreenshot("places_" + name);
                if (name.equals("zone")) lift(ctx, world, at);
                if (name.equals("shop")) {                           // le vendeur, de près, sous l'auvent
                    world.getServer().runOnServer(server -> {
                        var m = player(server).level().getEntitiesOfClass(MerchantEntity.class, new AABB(at).inflate(32)).getFirst();
                        Vec3 eye = m.position().add(Vec3.directionFromRotation(0, m.getYRot()).scale(3.5));
                        run(server, String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f 8", eye.x, eye.y + 0.3, eye.z, m.getYRot() + 180));
                    });
                    ctx.waitTicks(20);
                    ctx.takeScreenshot("places_shop_vendeur");
                }
            }
        }
        generation(ctx);
    }

    /** Poser le pied sur un élévateur fait monter le joueur au sommet de la tour ; y reposer le pied le redescend. */
    private static void lift(ClientGameTestContext ctx, TestSingleplayerContext world, BlockPos at) {
        BlockPos base = world.getServer().computeOnServer(server -> {
            ServerLevel level = player(server).level();
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-32, 0, -32), at.offset(32, 0, 32)))
                if (level.getBlockState(p).is(Places.DUEL_LIFT)) return p.immutable();
            throw new AssertionError("Zone de duel : aucun élévateur");
        });
        double ground = base.getY() + 1, top = base.getY() + 11;
        world.getServer().runOnServer(server -> run(server, "gamemode survival @a"));
        stepOn(world, base.getX(), ground, base.getZ());
        ctx.waitTicks(25);
        double middle = ctx.computeOnClient(mc -> mc.player.getY());
        if (middle < ground + 2 || middle > top - 2) throw new AssertionError("Élévateur à mi-course : y = " + middle);
        ctx.takeScreenshot("places_zone_elevateur");
        ctx.waitTicks(60);
        arrived(ctx, world, base.above(10), top);
        world.getServer().runOnServer(server -> run(server, "tp @a ~ ~ " + (base.getZ() + (base.getZ() < at.getZ() ? 1.5 : -0.5))));
        ctx.waitTicks(10);                                   // descendu du bloc, sur la tour
        stepOn(world, base.getX(), top, base.getZ());
        ctx.waitTicks(90);
        arrived(ctx, world, base, ground);
        worldCeiling(ctx, world, at);
        world.getServer().runOnServer(server -> run(server, "gamemode spectator @a"));
    }

    /** Posé à 3 blocs de la limite du monde, l'élévateur ne monte que de 3 ; sa recette existe. */
    private static void worldCeiling(ClientGameTestContext ctx, TestSingleplayerContext world, BlockPos at) {
        BlockPos low = world.getServer().computeOnServer(server -> {
            ServerLevel level = player(server).level();
            if (server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE,
                    Identifier.fromNamespaceAndPath("ygocraft", "duel_lift"))).isEmpty())
                throw new AssertionError("Pas de recette d'élévateur");
            BlockPos p = new BlockPos(at.getX(), level.getMaxY() - 3, at.getZ());
            level.setBlockAndUpdate(p, Places.DUEL_LIFT.defaultBlockState());
            return p;
        });
        stepOn(world, low.getX(), low.getY() + 1, low.getZ());
        ctx.waitTicks(60);
        arrived(ctx, world, low.above(3), low.getY() + 4);
    }

    private static void stepOn(TestSingleplayerContext world, int x, double y, int z) {
        world.getServer().runOnServer(server -> run(server, String.format(Locale.ROOT, "tp @a %.1f %.2f %.1f 0 75", x + 0.5, y, z + 0.5)));
    }

    private static void arrived(ClientGameTestContext ctx, TestSingleplayerContext world, BlockPos block, double feet) {
        double y = ctx.computeOnClient(mc -> mc.player.getY());
        boolean there = world.getServer().computeOnServer(server -> player(server).level().getBlockState(block).is(Places.DUEL_LIFT));
        float health = ctx.computeOnClient(mc -> mc.player.getHealth());
        if (!there || Math.abs(y - feet) > 0.1 || health < 20)
            throw new AssertionError("Élévateur : bloc arrivé " + there + ", joueur y = " + y + " (attendu " + feet + "), vie " + health);
    }

    /** Un vrai villageois sans métier, contre une Table d'échange, devient de lui-même Marchand de boosters. */
    private static void villagerTakesJob(ClientGameTestContext ctx, TestSingleplayerContext world) {
        int id = world.getServer().computeOnServer(server -> {
            ServerPlayer pl = player(server);
            BlockPos pos = pl.blockPosition().relative(pl.getDirection(), 3);
            var v = EntityTypes.VILLAGER.create(pl.level(), EntitySpawnReason.COMMAND);
            v.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0f, 0f);
            pl.level().addFreshEntity(v);
            pl.level().setBlockAndUpdate(pos.east(), YgoBlocks.TRADE_TABLE.defaultBlockState());
            return v.getId();
        });
        ctx.waitFor(mc -> mc.level != null && mc.level.getEntity(id) instanceof Villager v
                && BoosterVillagers.isBoosterMerchant(v), 600);
        world.getServer().runOnServer(server -> {
            ServerLevel level = player(server).level();
            level.getEntity(id).discard();
        });
    }

    /** Dans un monde normal, chacun des trois lieux se génère quelque part à portée (comme {@code /locate}). */
    private static void generation(ClientGameTestContext ctx) {
        try (TestSingleplayerContext world = ctx.worldBuilder().setUseConsistentSettings(false).create()) {
            String found = world.getServer().computeOnServer(server -> {
                ServerLevel level = server.overworld();
                var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
                StringBuilder out = new StringBuilder();
                for (String name : new String[] {"shop", "arena", "ruins", "zone"}) {
                    var structure = registry.getOrThrow(ResourceKey.create(Registries.STRUCTURE,
                            Identifier.fromNamespaceAndPath("ygocraft", "places/" + name)));
                    var hit = level.getChunkSource().getGenerator().findNearestMapStructure(level,
                            HolderSet.direct(structure), BlockPos.ZERO, 100, false);
                    if (hit == null) throw new AssertionError("Lieu introuvable dans un monde normal : " + name);
                    out.append(name).append(' ').append(hit.getFirst().toShortString()).append(" ; ");
                }
                return out.toString();
            });
            System.out.println("[YGOCraft test] lieux générés : " + found);
        }
    }

    /** Vérifie le contenu du lieu posé autour de {@code at}. @return la commande qui place la caméra devant son entrée */
    private static String check(MinecraftServer server, String name, BlockPos at) {
        ServerPlayer pl = player(server);
        ServerLevel level = pl.level();
        int tables = 0, chests = 0, boosters = 0;
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-32, 0, -32), at.offset(32, 20, 32))) {
            var state = level.getBlockState(p);
            if (state.isAir() || p.getY() <= at.getY() - 1) continue;
            minX = Math.min(minX, p.getX()); maxX = Math.max(maxX, p.getX());
            minZ = Math.min(minZ, p.getZ()); maxZ = Math.max(maxZ, p.getZ());
            if (state.is(YgoBlocks.DUEL_TABLE)) tables++;
            if (level.getBlockEntity(p) instanceof ChestBlockEntity chest) {
                chests++;
                chest.unpackLootTable(pl);
                for (int i = 0; i < chest.getContainerSize(); i++) {
                    var stack = chest.getItem(i);
                    if ("random".equals(SealedBoosterItem.boosterId(stack))) boosters += stack.getCount();
                }
            }
        }
        if (chests != 1 || boosters < 1) throw new AssertionError(name + " : coffres " + chests + ", boosters " + boosters);
        AABB area = new AABB(at).inflate(32);
        var merchants = level.getEntitiesOfClass(MerchantEntity.class, area);
        var duelists = level.getEntitiesOfClass(DuelistEntity.class, area, d -> d.entityTags().contains(Places.RESIDENT_TAG));
        var anchors = Places.championAnchors(level, area);
        Vec3 center = new Vec3((minX + maxX + 1) / 2.0, at.getY(), (minZ + maxZ + 1) / 2.0);
        Vec3 front = new Vec3(1, 0, 1);                              // ruines : de trois quarts
        switch (name) {
            case "shop" -> {
                if (merchants.size() != 1 || !merchants.getFirst().isNoAi() || merchants.getFirst().getCustomName() == null)
                    throw new AssertionError("Boutique : vendeur " + merchants);
                float yaw = merchants.getFirst().getYRot();
                front = Vec3.directionFromRotation(0, yaw).add(Vec3.directionFromRotation(0, yaw - 90).scale(0.45));   // trois quarts, côté terrasse
            }
            case "arena" -> {
                if (tables != 1 || duelists.size() != 1 || duelists.getFirst().getCustomName() == null
                        || duelists.getFirst().home() == null || anchors.size() != 1)
                    throw new AssertionError("Arène : tables " + tables + ", duellistes " + duelists + ", repères " + anchors.size());
                front = center.subtract(anchors.getFirst().position()).multiply(1, 0, 1);
            }
            case "zone" -> {
                if (tables != 1 || duelists.size() != 1) throw new AssertionError("Zone de duel : tables " + tables + ", duellistes " + duelists);
                front = maxX - minX < maxZ - minZ ? new Vec3(1, 0, 0.45) : new Vec3(0.45, 0, 1);   // de flanc, un peu de biais : les deux tours
            }
            default -> {
                if (tables != 1) throw new AssertionError("Ruines : tables " + tables);
            }
        }
        front = front.normalize();
        double dist = switch (name) { case "arena" -> 23; case "shop" -> 15; case "zone" -> 30; default -> 12; };
        double height = switch (name) { case "arena" -> 19; case "shop" -> 8; case "zone" -> 18; default -> 7; };
        Vec3 eye = center.add(front.scale(dist)).add(0, height, 0);
        double yaw = Math.toDegrees(Math.atan2(front.x, -front.z));
        double pitch = Math.toDegrees(Math.atan2(height - 1, dist));
        System.out.println("[YGOCraft test] lieu " + name + " : " + boosters + " booster(s) au coffre");
        return String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, yaw, pitch);
    }

    private static ServerPlayer player(MinecraftServer server) { return server.getPlayerList().getPlayers().getFirst(); }

    private static void run(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
    }
}
