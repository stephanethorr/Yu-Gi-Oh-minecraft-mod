package com.ygocraft.mod.entity;

import com.ygocraft.core.duelist.DuelistSpawnRules;
import com.ygocraft.mod.config.ServerConfigLoader;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.UUID;

/**
 * Apparition des duellistes errants, autour des joueurs, dans TOUTES les dimensions (Overworld, Nether, End, mods) :
 * aucune table de biomes, on cherche simplement un sol libre près du joueur. Les règles (combien, quand) sont dans
 * {@link DuelistSpawnRules} ; ici on ne fait que compter les PNJ chargés et trouver un emplacement (mémoire seule,
 * aucun I/O : quelques lectures de blocs toutes les quelques secondes par joueur).
 */
public final class DuelistSpawner {
    private DuelistSpawner() {}

    private static final int VILLAGE_CHECK_TICKS = 200;
    private static final SplittableRandom RNG = new SplittableRandom();
    /** Dernier village vu par joueur : on ne compte qu'à la 2e vérification (le temps que ses PNJ soient chargés). */
    private static final Map<UUID, Long> lastVillage = new HashMap<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(DuelistSpawner::tick);
    }

    private static void tick(MinecraftServer server) {
        var cfg = ServerConfigLoader.get();
        if (cfg == null || !cfg.duelists().enabled()) return;
        DuelistSpawnRules.Settings s = cfg.duelists();
        long now = server.getTickCount();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator() || com.ygocraft.mod.shadow.ShadowRealm.inRealm(p) && !cfg.shadow().duelists()) continue;
            long phase = now + (p.getUUID().hashCode() & 0xFFFF);          // joueurs répartis sur des ticks différents
            if (phase % VILLAGE_CHECK_TICKS == 0) checkVillage(p, s);
            if (phase % (s.wildIntervalSeconds() * 20L) == 0) spawnWildNear(p, RNG.nextDouble(), s);
        }
        if (now % 1200 == 0) lastVillage.keySet().removeIf(u -> server.getPlayerList().getPlayer(u) == null);
    }

    /** Rayon (blocs) d'un village repéré par sa cloche, quand la structure elle-même n'est pas référencée. */
    static final int BELL_VILLAGE_RADIUS = 48;

    /**
     * Village où se trouve le joueur, ou null : la structure « village » (villages générés), sinon le point de
     * rassemblement (cloche) le plus proche à moins de {@link #BELL_VILLAGE_RADIUS} blocs (villages placés, de mods…).
     */
    public static BoundingBox villageAt(ServerPlayer p) {
        ServerLevel level = p.level();
        StructureStart start = level.structureManager().getStructureWithPieceAt(p.blockPosition(), StructureTags.VILLAGE);
        if (start != null && start.isValid()) return start.getBoundingBox();
        var bell = level.getPoiManager().findClosest(h -> h.is(net.minecraft.world.entity.ai.village.poi.PoiTypes.MEETING),
                p.blockPosition(), BELL_VILLAGE_RADIUS, net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY);
        if (bell.isEmpty()) return null;
        BlockPos b = bell.get();
        return new BoundingBox(b.getX() - BELL_VILLAGE_RADIUS, b.getY() - 16, b.getZ() - BELL_VILLAGE_RADIUS,
                b.getX() + BELL_VILLAGE_RADIUS, b.getY() + 16, b.getZ() + BELL_VILLAGE_RADIUS);
    }

    /** Un joueur dans un village : on y fait venir un duelliste s'il en manque (2 à 4 par village). */
    private static void checkVillage(ServerPlayer p, DuelistSpawnRules.Settings s) {
        BoundingBox bb = villageAt(p);
        if (bb == null) { lastVillage.remove(p.getUUID()); return; }
        long key = DuelistSpawnRules.villageKey(bb.minX(), bb.minZ());
        Long previous = lastVillage.put(p.getUUID(), key);
        if (previous == null || previous != key) return;
        fillVillage(p, bb, s);
    }

    /** @return le duelliste ajouté au village, ou null s'il en a déjà assez / aucun emplacement */
    public static DuelistEntity fillVillage(ServerPlayer p, BoundingBox bb, DuelistSpawnRules.Settings s) {
        ServerLevel level = p.level();
        long key = DuelistSpawnRules.villageKey(bb.minX(), bb.minZ());
        // seulement les habitants (rattachés à un village) : un duelliste errant de passage ne compte pas, sinon le village
        // pourrait rester sous son nombre visé (test client « Duellistes du village : 1 (visés 2) »)
        int present = level.getEntitiesOfClass(DuelistEntity.class, new AABB(bb.minX() - 16, bb.minY() - 16, bb.minZ() - 16,
                bb.maxX() + 17, bb.maxY() + 17, bb.maxZ() + 17), d -> d.home() != null).size();
        if (DuelistSpawnRules.villageToSpawn(present, key, s) == 0) return null;
        for (int attempt = 0; attempt < 12; attempt++) {
            int x = RNG.nextInt(bb.minX(), bb.maxX() + 1), z = RNG.nextInt(bb.minZ(), bb.maxZ() + 1);
            BlockPos pos = ground(level, x, p.getBlockY(), z);
            if (pos == null) continue;
            return YgoEntities.spawnDuelist(level, pos, RNG.nextFloat() * 360f, EntitySpawnReason.NATURAL, null, pos);
        }
        return null;
    }

    /**
     * Tentative d'apparition d'un duelliste errant à 24-48 blocs du joueur. @param roll tirage ∈ [0, 1)
     * (0 = toujours, sous réserve du plafond de la zone) @return le duelliste apparu, ou null
     */
    public static DuelistEntity spawnWildNear(ServerPlayer p, double roll, DuelistSpawnRules.Settings s) {
        ServerLevel level = p.level();
        // la « zone » est centrée sur le joueur : jamais plus de wild_cap_per_zone duellistes errants autour de lui
        if (!DuelistSpawnRules.wildShouldSpawn(wildAround(level, p.blockPosition(), s.zoneRadius()), roll, s)) return null;
        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = RNG.nextDouble() * Math.PI * 2, dist = 24 + RNG.nextDouble() * 24;
            int x = (int) Math.floor(p.getX() + Math.cos(angle) * dist), z = (int) Math.floor(p.getZ() + Math.sin(angle) * dist);
            BlockPos pos = ground(level, x, p.getBlockY(), z);
            if (pos == null) continue;
            return YgoEntities.spawnDuelist(level, pos, RNG.nextFloat() * 360f, EntitySpawnReason.NATURAL, null, null);
        }
        return null;
    }

    /** Duellistes errants (sans village d'attache) dans la zone. */
    public static int wildAround(ServerLevel level, BlockPos pos, int radius) {
        return level.getEntitiesOfClass(DuelistEntity.class, new AABB(pos.getX() - radius, pos.getY() - radius, pos.getZ() - radius,
                pos.getX() + radius, pos.getY() + radius, pos.getZ() + radius), d -> d.home() == null).size();
    }

    /** Sol libre (bloc solide dessous, 2 blocs d'air) dans une colonne déjà chargée, près de {@code y0}, ou null. */
    static BlockPos ground(ServerLevel level, int x, int y0, int z) {
        for (int dy = 12; dy >= -12; dy--) {
            BlockPos pos = new BlockPos(x, y0 + dy, z);
            if (!level.isLoaded(pos) || !level.getWorldBorder().isWithinBounds(pos)) return null;
            BlockState below = level.getBlockState(pos.below());
            if (below.isFaceSturdy(level, pos.below(), Direction.UP) && level.getBlockState(pos).isAir()
                    && level.getBlockState(pos.above()).isAir()) return pos;
        }
        return null;
    }
}
