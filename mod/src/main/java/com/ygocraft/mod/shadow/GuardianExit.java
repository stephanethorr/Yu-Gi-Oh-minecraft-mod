package com.ygocraft.mod.shadow;

import com.ygocraft.core.shadow.ShadowRules;
import com.ygocraft.mod.entity.ShadowGuardianEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;

/** Sortie par le duel : battre le Gardien, qui attend dans les sanctuaires. */
public final class GuardianExit implements ShadowExit {
    static final TagKey<Structure> SANCTUARY =
            TagKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath("ygocraft", "sanctuary"));

    @Override public boolean enabled(ShadowRules.Settings s) { return s.guardianExit(); }

    @Override
    public void explain(ServerPlayer player, ShadowStore.Prisoner prisoner, ShadowRules.Settings s) {
        BlockPos found = player.level().findNearestMapStructure(SANCTUARY, player.blockPosition(), 100, false);
        if (found == null) {                                   // monde sans structures : le Gardien vient à lui
            BlockPos near = player.blockPosition().relative(player.getDirection(), 4);
            ServerLevel level = player.level();
            if (level.getEntitiesOfClass(ShadowGuardianEntity.class, new AABB(near).inflate(48)).isEmpty()
                    && ShadowGuardianEntity.spawn(level, ShadowRealm.freeAbove(level, near.getX(), near.getZ()),
                            player.getYRot() + 180f) != null)
                player.sendSystemMessage(Component.translatable("ygocraft.shadow.hint.guardian_here"));
            return;
        }
        double dx = found.getX() - player.getX(), dz = found.getZ() - player.getZ();
        String[] dirs = {"e", "se", "s", "sw", "w", "nw", "n", "ne"};                 // est = +x, sud = +z
        String dir = dirs[Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8)];
        player.sendSystemMessage(Component.translatable("ygocraft.shadow.hint.guardian",
                Component.translatable("ygocraft.shadow.dir." + dir), (int) Math.sqrt(dx * dx + dz * dz),
                found.getX(), found.getZ()));
    }

    @Override
    public void tick(ServerPlayer player, ShadowStore.Prisoner prisoner, ShadowRules.Settings s) {
        if (prisoner.seconds() % 2 == 0) summon(player);
    }

    /** Le prisonnier entre dans un sanctuaire sans Gardien : il y apparaît, devant le portail. */
    public static ShadowGuardianEntity summon(ServerPlayer player) {
        ServerLevel level = player.level();
        var start = level.structureManager().getStructureWithPieceAt(player.blockPosition(), SANCTUARY);
        if (start == null || !start.isValid()) return null;
        var box = start.getBoundingBox();
        BlockPos pos = new BlockPos((box.minX() + box.maxX()) / 2, box.minY() + 1, (box.minZ() + box.maxZ()) / 2 - 3);
        if (!level.getEntitiesOfClass(ShadowGuardianEntity.class, new AABB(pos).inflate(20)).isEmpty()) return null;
        return ShadowGuardianEntity.spawn(level, pos, 0f);
    }
}
