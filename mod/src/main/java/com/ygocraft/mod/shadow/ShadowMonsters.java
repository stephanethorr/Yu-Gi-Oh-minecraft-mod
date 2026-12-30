package com.ygocraft.mod.shadow;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.AABB;

import java.util.SplittableRandom;

/**
 * Monstres du royaume ({@code shadow_realm.monsters}) : uniquement des spectres. Toutes les 20 s, un de plus près de chaque joueur, jusqu'à
 * {@link #CAP} dans les environs ; jamais dans un sanctuaire, on y est à l'abri. Les biomes n'en font pas apparaître eux-mêmes : le serveur a ainsi le dernier mot.
 */
final class ShadowMonsters {
    private ShadowMonsters() {}

    private static final int CAP = 4;
    private static final SplittableRandom RNG = new SplittableRandom();

    static void spawn(MinecraftServer server) {
        ServerLevel level = server.getLevel(ShadowRealm.DIMENSION);
        if (level == null || level.getDifficulty() == Difficulty.PEACEFUL) return;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.isCreative()) continue;
            if (level.getEntitiesOfClass(Monster.class, new AABB(p.blockPosition()).inflate(64)).size() >= CAP) continue;
            double angle = RNG.nextDouble() * Math.PI * 2, distance = 24 + RNG.nextDouble() * 24;
            int x = (int) Math.floor(p.getX() + Math.cos(angle) * distance), z = (int) Math.floor(p.getZ() + Math.sin(angle) * distance);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            BlockPos pos = ShadowRealm.freeAbove(level, x, z);
            if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) continue;
            if (level.structureManager().getStructureWithPieceAt(pos, GuardianExit.SANCTUARY).isValid()) continue;
            com.ygocraft.mod.entity.YgoEntities.WRAITH.spawn(level, pos.above(), EntitySpawnReason.NATURAL);
        }
    }
}
