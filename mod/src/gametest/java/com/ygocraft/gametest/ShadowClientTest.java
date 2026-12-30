package com.ygocraft.gametest;

import com.ygocraft.core.config.ServerConfig;
import com.ygocraft.core.shadow.ShadowRules;
import com.ygocraft.mod.block.ShadowBlocks;
import com.ygocraft.mod.config.ServerConfigLoader;
import com.ygocraft.mod.duel.DuelManager;
import com.ygocraft.mod.entity.ShadowGuardianEntity;
import com.ygocraft.mod.entity.YgoEntities;
import com.ygocraft.mod.shadow.ShadowRealm;
import com.ygocraft.mod.shadow.ShadowStore;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Royaume des ombres sur un vrai client : on perd contre un errant → envoyé, inventaire intact, pas de mort, l'état
 * survit à la réouverture du monde, retour exact ; puis les captures « sh_ » (biomes, relief, éléments, ruines, blocs).
 */
public final class ShadowClientTest implements FabricClientGameTest {
    private static final List<String> FEATURES = List.of("dead_tree", "great_tree", "pale_tree", "rock", "spire", "ribcage", "bone_spikes", "skull_pile",
            "soul_crystals", "tufts");
    private static final List<String> RUINS = List.of("colosseum", "black_pyramid", "cathedral", "sanctuary", "broken_tower",
            "fallen_temple", "necropolis", "broken_arches", "dry_well", "giant_sword", "dead_camp", "sand_wreck", "stone_hand",
            "ritual_circle", "hanging_cage", "giant_skull", "bone_altar", "colossus_head", "pale_spiral");
    private static final List<String> BIOMES = List.of("ash_dunes", "dead_woods", "ossuary", "stele_waste", "pale_desert");

    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.getInput().resizeWindow(1280, 720);
        TestSingleplayerContext world = ctx.worldBuilder()
                .adjustSettings(state -> state.setGenerateStructures(true)).create();
        try {
            world = safety(ctx, world);
            pictures(ctx, world);
        } finally {
            ctx.runOnClient(mc -> { if (mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
            world.close();
        }
    }

    // =========================================================================== sécurité

    private static ServerPlayer player(MinecraftServer s) { return s.getPlayerList().getPlayers().getFirst(); }

    private static void check(boolean ok, String what) {
        System.out.println("[YGOCraft test] ombres : " + what + (ok ? " OK" : " ÉCHEC"));
        if (!ok) throw new AssertionError("Royaume des ombres : " + what);
    }

    private static String inventory(MinecraftServer s) {
        var inv = player(s).getInventory();
        return java.util.stream.IntStream.range(0, inv.getContainerSize())        // la boussole prêtée ne compte pas
                .mapToObj(i -> inv.getItem(i).is(net.minecraft.world.item.Items.COMPASS) ? "0 minecraft:air" : inv.getItem(i).toString())
                .collect(Collectors.joining(","));
    }

    private static void waitRealm(TestSingleplayerContext world, boolean inside) {
        world.getServer().waitFor(s -> ShadowRealm.inRealm(player(s)) == inside, 20 * 60);
    }

    private static TestSingleplayerContext safety(ClientGameTestContext ctx, TestSingleplayerContext world) {
        world.getConnection().waitForChunksRender();
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("give @a minecraft:diamond 17");
        ctx.waitTicks(60);
        String before = world.getServer().computeOnServer(ShadowClientTest::inventory);

        // un duel perdu contre le bot d'entraînement n'envoie pas ; contre un duelliste errant, si
        world.getServer().runOnServer(s -> DuelManager.get().startBotDuel(player(s)));
        ctx.waitTicks(10);
        world.getServer().runOnServer(s -> DuelManager.get().unduel(player(s)));
        ctx.waitTicks(140);
        check(!world.getServer().computeOnServer(s -> ShadowRealm.inRealm(player(s))), "bot d'entraînement : pas d'envoi");

        ShadowRealm.duelLossOdds = 1;                                                // le hasard fausserait le test
        double[] origin = world.getServer().computeOnServer(s -> {
            ServerPlayer p = player(s);
            var duelist = YgoEntities.spawnDuelist(p.level(), p.blockPosition().offset(2, 0, 0), 0f,
                    net.minecraft.world.entity.EntitySpawnReason.COMMAND, null, null);
            if (duelist.challenge(p) != null) throw new AssertionError("Défi refusé");
            return new double[]{p.getX(), p.getY(), p.getZ()};
        });
        ctx.waitTicks(10);
        world.getServer().runOnServer(s -> DuelManager.get().unduel(player(s)));     // abandon = défaite
        ctx.setScreen(() -> null);
        waitRealm(world, true);
        world.getConnection().waitForChunksRender();
        check(before.equals(world.getServer().computeOnServer(ShadowClientTest::inventory)), "inventaire intact à l'arrivée");
        check(world.getServer().computeOnServer(s -> player(s).onGround()
                || !player(s).level().getBlockState(player(s).blockPosition().below()).isAir()), "arrivée sur un sol");
        ctx.waitTicks(40);
        ctx.takeScreenshot("sh_00_arrivee");

        world.getServer().runCommand("kill @a");
        ctx.waitTicks(20);
        check(world.getServer().computeOnServer(s -> player(s).isAlive() && ShadowRealm.inRealm(player(s))), "pas de mort au royaume");
        check(before.equals(world.getServer().computeOnServer(ShadowClientTest::inventory)), "inventaire intact après /kill");
        check("ygocraft.shadow.error.too_soon".equals(world.getServer().computeOnServer(s -> ShadowRealm.leave(player(s)))),
                "sortie refusée avant le délai");

        // fermeture puis réouverture du monde : toujours prisonnier, et le point de départ est gardé
        var save = world.getWorldSave();
        world.close();
        world = save.open();
        world.getConnection().waitForChunksRender();
        check(world.getServer().computeOnServer(s -> {
            var prisoner = ShadowStore.get(s, player(s).getUUID());
            return ShadowRealm.inRealm(player(s)) && prisoner != null && prisoner.sent();
        }), "prisonnier après réouverture du monde");

        ServerConfig original = world.getServer().computeOnServer(s -> ServerConfigLoader.get());
        world.getServer().runOnServer(s -> ServerConfigLoader.set(withShadow(original, new ShadowRules.Settings(true, true, true, 0, false, false, false, 5))));
        check(world.getServer().computeOnServer(s -> ShadowRealm.leave(player(s))) == null, "sortie après le délai");
        world.getServer().runOnServer(s -> ServerConfigLoader.set(original));
        waitRealm(world, false);
        check(world.getServer().computeOnServer(s -> player(s).position().distanceTo(
                new net.minecraft.world.phys.Vec3(origin[0], origin[1], origin[2])) < 0.6), "retour au point de départ");
        check(before.equals(world.getServer().computeOnServer(ShadowClientTest::inventory)), "inventaire intact au retour");

        // royaume coupé pendant qu'on y est : retour ; commande opérateur : envoi puis retour
        world.getServer().runCommand("ygo admin shadow send @p");
        waitRealm(world, true);
        world.getServer().runOnServer(s -> ServerConfigLoader.set(withShadow(original, new ShadowRules.Settings(false, true, true, 20, false, false, false, 5))));
        waitRealm(world, false);
        world.getServer().runOnServer(s -> ServerConfigLoader.set(original));
        world.getServer().runCommand("ygo admin shadow send @p");
        waitRealm(world, true);
        world.getServer().runCommand("ygo admin shadow return @p");
        waitRealm(world, false);
        check(true, "commande opérateur et désactivation");

        // monstres coupés : un générateur du royaume reste en place mais ne produit rien
        world.getServer().runOnServer(s -> ServerConfigLoader.set(withShadow(original,
                new ShadowRules.Settings(true, true, true, 20, false, false, false, 5))));
        world.getServer().runCommand("ygo admin shadow send @p");
        waitRealm(world, true);
        BlockPos spawnerAt = world.getServer().computeOnServer(s -> {
            ServerPlayer p = player(s);
            ServerLevel level = p.level();
            level.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, new AABB(p.blockPosition()).inflate(64))
                    .forEach(m -> m.discard());
            BlockPos at = p.blockPosition().offset(3, 0, 0);
            level.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.SPAWNER.defaultBlockState());
            ((net.minecraft.world.level.block.entity.SpawnerBlockEntity) level.getBlockEntity(at))
                    .setEntityId(YgoEntities.WRAITH, level.getRandom());
            return at;
        });
        ctx.waitTicks(20 * 45);                                                      // un générateur tire en 10 à 40 s
        check(world.getServer().computeOnServer(s -> player(s).level().getBlockState(spawnerAt).is(net.minecraft.world.level.block.Blocks.SPAWNER)
                && player(s).level().getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class,
                        new AABB(spawnerAt).inflate(12)).isEmpty()), "monstres coupés : générateur muet");
        world.getServer().runCommand("ygo admin shadow return @p");
        waitRealm(world, false);
        world.getServer().runOnServer(s -> ServerConfigLoader.set(original));

        // les fragments d'âme : la boussole est prêtée à l'arrivée, cinq fragments remis au Gardien libèrent
        world.getServer().runOnServer(s -> player(s).getEnderChestInventory().setItem(0,
                new net.minecraft.world.item.ItemStack(com.ygocraft.mod.shadow.FragmentExit.SOUL_FRAGMENT, 9)));
        world.getServer().runCommand("ygo admin shadow send @p");
        waitRealm(world, true);
        check(world.getServer().computeOnServer(s -> compasses(s) == 1), "boussole des âmes à l'arrivée");
        check(world.getServer().computeOnServer(s -> player(s).getEnderChestInventory().getItem(0).isEmpty()),
                "réserve de fragments reprise à l'arrivée");
        world.getServer().runOnServer(s -> {
            ServerPlayer p = player(s);
            var guardian = ShadowGuardianEntity.spawn(p.level(), p.blockPosition().offset(2, 0, 0), 0f);
            p.getInventory().setItem(p.getInventory().getSelectedSlot(),
                    new net.minecraft.world.item.ItemStack(com.ygocraft.mod.shadow.FragmentExit.SOUL_FRAGMENT, 4));
            guardian.challenge(p);                                   // pas assez : on reste, rien n'est pris
            if (!ShadowRealm.inRealm(p) || DuelManager.get().isBusy(p.getUUID()) || p.getMainHandItem().getCount() != 4)
                throw new AssertionError("Fragments insuffisants mal traités");
            p.getMainHandItem().grow(2);
            guardian.challenge(p);
            guardian.discard();
        });
        waitRealm(world, false);
        check(world.getServer().computeOnServer(s -> compasses(s) == 0 && player(s).getMainHandItem().isEmpty()),
                "fragments remis : retour, boussole et surplus repris");
        world.getServer().runOnServer(s -> player(s).getInventory().setItem(player(s).getInventory().getSelectedSlot(),
                net.minecraft.world.item.ItemStack.EMPTY));

        // le Gardien : il apparaît dans un sanctuaire, on peut le défier, le battre ramène
        world.getServer().runCommand("ygo admin shadow send @p");
        waitRealm(world, true);
        BlockPos sanctuary = world.getServer().computeOnServer(s -> player(s).level().findNearestMapStructure(
                net.minecraft.tags.TagKey.create(Registries.STRUCTURE,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("ygocraft", "sanctuary")),
                player(s).blockPosition(), 100, false));
        check(sanctuary != null, "un sanctuaire à portée");
        world.getServer().runOnServer(s -> {
            ServerLevel level = player(s).level();
            level.getChunk(sanctuary.getX() >> 4, sanctuary.getZ() >> 4);
            int x = sanctuary.getX() >> 4 << 4, z = sanctuary.getZ() >> 4 << 4;
            int y = ShadowRealm.freeAbove(level, x + 8, z + 12).getY();
            player(s).teleportTo(level, x + 8.5, y, z + 12.5, java.util.Set.of(), 180f, 0f, true);
        });
        world.getConnection().waitForChunksRender();
        world.getServer().waitFor(s -> !guardians(s).isEmpty(), 20 * 30);
        ctx.waitTicks(40);
        ctx.takeScreenshot("sh_01_gardien");
        // sous le sang, la brume est rouge et non bleue
        BlockPos dive = world.getServer().computeOnServer(s -> {
            var p = player(s);
            var at = p.blockPosition().above(20);
            BlockPos.betweenClosed(at.offset(-3, -1, -3), at.offset(3, -1, 3)).forEach(b ->
                    p.level().setBlockAndUpdate(b, com.ygocraft.mod.block.ShadowBlocks.PALE_BRICKS.defaultBlockState()));
            BlockPos.betweenClosed(at.offset(-3, 0, -3), at.offset(3, 3, 3)).forEach(b ->
                    p.level().setBlockAndUpdate(b, com.ygocraft.mod.shadow.ShadowFluids.BLOOD.block.defaultBlockState()));
            BlockPos back = p.blockPosition();
            p.teleportTo(p.level(), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 180f, 20f, true);
            return back;
        });
        ctx.waitTicks(40);
        ctx.takeScreenshot("sh_01c_sous_le_sang");
        world.getServer().runOnServer(s -> {
            var p = player(s);
            p.teleportTo(p.level(), dive.getX() + 0.5, dive.getY(), dive.getZ() + 0.5, java.util.Set.of(), 180f, 0f, true);
        });
        ctx.waitTicks(20);
        // un spectre tient un coup de poing, même avec Force
        var hit = world.getServer().computeOnServer(s -> {
            var p = player(s);
            var w = YgoEntities.WRAITH.spawn(p.level(), p.blockPosition().offset(3, 1, 0), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            float hp = w.getHealth();
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.STRENGTH, 200, 0));
            p.attack(w);
            String r = hp + " -> " + w.getHealth() + " alive=" + w.isAlive();
            boolean ok = hp == 24f && w.isAlive();
            w.discard();
            p.removeEffect(net.minecraft.world.effect.MobEffects.STRENGTH);
            return (ok ? "OK " : "KO ") + r;
        });
        System.out.println("[YGOCraft test] spectre : " + hit);
        check(hit.startsWith("OK"), "spectre tué en un coup : " + hit);
        check(world.getServer().computeOnServer(s -> guardians(s).getFirst().getY() >= player(s).getY() - 2),
                "le Gardien est sur le sol, pas dessous");
        world.getServer().runOnServer(s -> {
            var p = player(s);
            p.teleportTo(p.level(), p.getX(), p.getY(), p.getZ() + 14, java.util.Set.of(), 180f, -30f, true);
        });
        world.getConnection().waitForChunksRender();
        ctx.waitTicks(40);
        ctx.takeScreenshot("sh_01b_rayon");
        world.getServer().runOnServer(s -> {
            var p = player(s);
            p.teleportTo(p.level(), p.getX(), p.getY(), p.getZ() - 14, java.util.Set.of(), 180f, 0f, true);
        });
        ctx.waitTicks(20);
        world.getServer().runOnServer(s -> {
            if (guardians(s).getFirst().challenge(player(s)) != null) throw new AssertionError("Gardien : défi refusé");
        });
        ctx.waitTicks(20);
        world.getServer().runOnServer(s -> DuelManager.get().unduel(player(s)));
        ctx.setScreen(() -> null);
        ctx.waitTicks(140);
        check(world.getServer().computeOnServer(s -> ShadowRealm.inRealm(player(s))), "perdre contre le Gardien : on reste");
        world.getServer().runOnServer(s -> ShadowRealm.guardianBeaten(s, player(s).getUUID()));
        waitRealm(world, false);
        check(true, "Gardien battu : retour");
        return world;
    }

    private static int compasses(MinecraftServer s) {
        var inv = player(s).getInventory();
        return (int) java.util.stream.IntStream.range(0, inv.getContainerSize())
                .filter(i -> inv.getItem(i).is(net.minecraft.world.item.Items.COMPASS)).count();
    }

    private static List<ShadowGuardianEntity> guardians(MinecraftServer s) {
        ServerPlayer p = player(s);
        return p.level().getEntitiesOfClass(ShadowGuardianEntity.class, new AABB(p.blockPosition()).inflate(32));
    }

    private static ServerConfig withShadow(ServerConfig c, ShadowRules.Settings shadow) {
        return new ServerConfig(c.unlock(), c.banlist(), c.enforceBanlistInDuels(), c.banRules(), c.deckRules(), c.economy(),
                c.boosters(), c.duel(), c.images(), c.downloadUrl(), c.requireClientMod(), c.duelists(), c.bannedTypes(), c.daily(), shadow);
    }

    // =========================================================================== captures

    private static int ground(TestSingleplayerContext world, int x, int z) {
        return world.getServer().computeOnServer(s -> {
            ServerLevel level = s.getLevel(ShadowRealm.DIMENSION);
            level.getChunk(x >> 4, z >> 4);
            return ShadowRealm.freeAbove(level, x, z).getY();
        });
    }

    private static void shot(ClientGameTestContext ctx, TestSingleplayerContext world, String name,
                             double x, double y, double z, float yaw, float pitch) {
        world.getServer().runCommand("execute in ygocraft:shadow_realm run tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch);
        ctx.waitTicks(5);
        ctx.waitTicks(160);
        ctx.takeScreenshot(name);
    }

    private static void pictures(ClientGameTestContext ctx, TestSingleplayerContext world) {
        world.getServer().runCommand("gamemode spectator @a");
        ctx.runOnClient(mc -> {
            if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            mc.options.renderDistance().set(9);
        });
        // les biomes : au sol et d'en haut
        for (String biome : BIOMES) {
            BlockPos at = world.getServer().computeOnServer(s -> s.getLevel(ShadowRealm.DIMENSION).findClosestBiome3d(
                    h -> h.unwrapKey().map(k -> k.identifier().getPath().equals(biome)).orElse(false),
                    new BlockPos(0, 70, 0), 6400, 32, 64).getFirst());
            int y = ground(world, at.getX(), at.getZ());
            shot(ctx, world, "sh_10_" + biome + "_sol", at.getX() + .5, y + 5, at.getZ() + .5, 30, 14);
            shot(ctx, world, "sh_11_" + biome + "_haut", at.getX() + .5, y + 34, at.getZ() + .5, 30, 40);
        }
        shot(ctx, world, "sh_12_relief", 600.5, 92, 600.5, 135, 18);
        int sky = ground(world, 600, 600) + 20;
        shot(ctx, world, "sh_13_ciel_nord_est", 600.5, sky, 600.5, -35, -22);
        shot(ctx, world, "sh_14_ciel_ouest", 600.5, sky, 600.5, 100, -25);
        shot(ctx, world, "sh_15_ciel_nord", 600.5, sky, 600.5, -165, -24);

        // chaque élément naturel, posé seul sur une estrade au-dessus du terrain
        BlockPos dunes = world.getServer().computeOnServer(s -> s.getLevel(ShadowRealm.DIMENSION).findClosestBiome3d(
                h -> h.unwrapKey().map(k -> k.identifier().getPath().equals("ash_dunes")).orElse(false),
                new BlockPos(2000, 70, 2000), 6400, 32, 64).getFirst());
        for (int i = 0; i < FEATURES.size(); i++) {
            int x = dunes.getX() + i * 48, z = dunes.getZ(), y = 100;
            world.getServer().runCommand("execute in ygocraft:shadow_realm run tp @a " + x + " 106 " + (z + 14));
            ctx.waitTicks(20);
            ground(world, x, z);
            stage(world, x, y, z);
            world.getServer().runCommand("execute in ygocraft:shadow_realm run place feature ygocraft:shadow_" + FEATURES.get(i)
                    + " " + x + " " + y + " " + z);
            boolean low = FEATURES.get(i).equals("tufts") || FEATURES.get(i).equals("skull_pile");
            shot(ctx, world, "sh_2" + (char) ('a' + i) + "_" + FEATURES.get(i), x + .5, y + (low ? 4 : 7),
                    z + (low ? 8.5 : 16.5), 180, low ? 28 : 14);
        }
        // chaque ruine telle que le monde la génère, sans rien dégager
        for (int i = 0; i < RUINS.size(); i++) {
            var key = net.minecraft.resources.ResourceKey.create(Registries.STRUCTURE,
                    net.minecraft.resources.Identifier.fromNamespaceAndPath("ygocraft", RUINS.get(i)));
            BlockPos at = world.getServer().computeOnServer(s -> s.getLevel(ShadowRealm.DIMENSION).findNearestMapStructure(
                    net.minecraft.core.HolderSet.direct(s.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(key)),
                    new BlockPos(-1500, 70, 1500), 100, false));
            check(at != null, "ruine générée : " + RUINS.get(i));
            int x = (at.getX() >> 4 << 4) + 8, z = (at.getZ() >> 4 << 4) + 8;
            world.getServer().runCommand("execute in ygocraft:shadow_realm run tp @a " + x + " 110 " + (z + 24));
            ctx.waitTicks(100);
            int y = ground(world, x + 6, z + 6), far = i == 2 ? 40 : i < 3 ? 34 : RUINS.get(i).equals("pale_spiral") ? 16 : 11;
            shot(ctx, world, "sh_3" + (char) ('a' + i) + "_" + RUINS.get(i), x + far + .5, i == 2 ? 70 + 52 : Math.max(y, 70) + (i < 3 ? 34 : 11),
                    z + far + 4.5, 138, i == 2 ? 20 : i < 3 ? 34 : 28);
        }
        // les grands monuments de plus près
        for (int i = 1; i < 3; i++) {
            var key = net.minecraft.resources.ResourceKey.create(Registries.STRUCTURE,
                    net.minecraft.resources.Identifier.fromNamespaceAndPath("ygocraft", RUINS.get(i)));
            BlockPos at = world.getServer().computeOnServer(s -> s.getLevel(ShadowRealm.DIMENSION).findNearestMapStructure(
                    net.minecraft.core.HolderSet.direct(s.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(key)),
                    new BlockPos(-1500, 70, 1500), 100, false));
            int x = (at.getX() >> 4 << 4) + 8, z = (at.getZ() >> 4 << 4) + 8;
            shot(ctx, world, "sh_4" + i + "_" + RUINS.get(i) + "_face", x + .5, 70 + (i == 1 ? 30 : 30), z + (i == 1 ? 52.5 : 64.5), 180, i == 1 ? 22 : 8);
        }
        // le spectre, de face puis de trois quarts, devant le ciel
        world.getServer().runCommand("execute in ygocraft:shadow_realm run tp @a 300.5 100 300.5 0 0");
        ctx.waitTicks(60);
        for (double[] w : new double[][]{{299.0, 303.5, 180}, {302.2, 303.5, 145}})
            world.getServer().runCommand("execute in ygocraft:shadow_realm run summon ygocraft:wraith " + w[0] + " 100.3 " + w[1]
                    + " {NoAI:1b,Rotation:[" + w[2] + "f,0f]}");
        world.getServer().runCommand("execute in ygocraft:shadow_realm run fill 297 99 300 304 99 306 ygocraft:pale_sand");
        shot(ctx, world, "sh_50_spectres", 300.5, 100, 300.5, 0, 0);
        world.getServer().runCommand("execute in ygocraft:shadow_realm run kill @e[type=ygocraft:wraith]");
        world.getServer().runOnServer(s -> {
            ServerLevel level = s.getLevel(ShadowRealm.DIMENSION);
            var roster = com.ygocraft.core.duelist.DuelistRoster.ALL;
            for (int i = 0; i < 4; i++) {
                var d = YgoEntities.spawnDuelist(level, new BlockPos(298 + i * 2 - 1, 100, 304), 180f,
                        net.minecraft.world.entity.EntitySpawnReason.COMMAND, roster.get(i * 2 % roster.size()), null);
                d.setNoAi(true);
            }
        });
        shot(ctx, world, "sh_51_duellistes", 300.5, 100, 300.5, 0, 0);
        world.getServer().runOnServer(s -> ShadowGuardianEntity.spawn(s.getLevel(ShadowRealm.DIMENSION),
                new BlockPos(300, 100, 303), 180f).setNoAi(true));
        shot(ctx, world, "sh_52_gardien_geant", 300.5, 101.2, 296.5, 0, -2);
        shot(ctx, world, "sh_53_gardien_trois_quarts", 295.5, 102, 298.5, -48, 4);
        // rivières et lacs : la première eau en s'éloignant, dans les dunes (eau noire) puis l'ossuaire (sang)
        for (String biome : List.of("ash_dunes", "ossuary")) {
            var liquid = biome.equals("ossuary") ? com.ygocraft.mod.shadow.ShadowFluids.BLOOD : com.ygocraft.mod.shadow.ShadowFluids.BLACK_WATER;
            BlockPos water = world.getServer().computeOnServer(s -> {
                ServerLevel level = s.getLevel(ShadowRealm.DIMENSION);
                BlockPos start = level.findClosestBiome3d(h -> h.unwrapKey().map(k -> k.identifier().getPath().equals(biome))
                        .orElse(false), new BlockPos(0, 70, 0), 6400, 32, 64).getFirst();
                for (int d = 0; d < 600; d += 3)
                    for (int[] dir : new int[][]{{1, 0}, {0, 1}, {-1, 0}, {0, -1}, {1, 1}, {-1, -1}}) {
                        BlockPos p = new BlockPos(start.getX() + dir[0] * d, 62, start.getZ() + dir[1] * d);
                        level.getChunk(p.getX() >> 4, p.getZ() >> 4);
                        if (level.getBlockState(p).is(liquid.block)) return p;
                    }
                return null;
            });
            check(water != null, "rivière ou lac près de " + biome);
            shot(ctx, world, "sh_16_eau_" + biome, water.getX() + .5, 88, water.getZ() + 24.5, 180, 45);
        }
        // tous les nouveaux blocs, côte à côte sur un socle
        int bx = dunes.getX(), bz = dunes.getZ() - 160;
        world.getServer().runCommand("execute in ygocraft:shadow_realm run tp @a " + bx + " 110 " + (bz + 10));
        ctx.waitTicks(20);
        world.getServer().runOnServer(s -> {
            ServerLevel level = s.getLevel(ShadowRealm.DIMENSION);
            var blocks = ShadowBlocks.ALL;
            for (int i = 0; i < blocks.size(); i++) {
                BlockPos p = new BlockPos(bx + (i % 5) * 2 - 4, 104, bz - (i / 5) * 3);
                level.setBlockAndUpdate(p.below(), ShadowBlocks.GLOOM_BRICKS.defaultBlockState());
                level.setBlockAndUpdate(p, blocks.get(i).defaultBlockState());
            }
        });
        shot(ctx, world, "sh_40_blocs", bx + .5, 107, bz + 5.5, 180, 30);
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("execute in minecraft:overworld run tp @a 0 100 0");
    }

    private static void stage(TestSingleplayerContext world, int x, int y, int z) {
        world.getServer().runCommand("execute in ygocraft:shadow_realm run fill " + (x - 12) + " " + (y - 3) + " " + (z - 12) + " "
                + (x + 12) + " " + (y - 1) + " " + (z + 12) + " ygocraft:ash_block");
    }
}
