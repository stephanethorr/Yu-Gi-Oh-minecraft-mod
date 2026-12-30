package com.ygocraft.mod.career;

import com.ygocraft.core.career.Career;
import com.ygocraft.mod.entity.DuelistEntity;
import com.ygocraft.mod.entity.YgoEntities;
import com.ygocraft.mod.places.Places;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;

/** Champions : un boss de la carrière sur le repère de chaque arène chargée près d'un joueur. */
public final class Champions {
    private Champions() {}

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 != 0) return;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) spawnNear(p);
        });
    }

    /**
     * Le champion ne bouge pas de son repère : tous deux sont dans la même section d'entités, chargés et sauvés ensemble,
     * donc « aucun champion sur le repère » suffit à éviter les doublons après un rechargement.
     */
    private static void spawnNear(ServerPlayer player) {
        var level = player.level();
        for (var anchor : Places.championAnchors(level, player.getBoundingBox().inflate(64))) {
            if (!level.getEntitiesOfClass(DuelistEntity.class, anchor.getBoundingBox().inflate(1.5),
                    d -> d.championStep() >= 0).isEmpty()) continue;
            Career.Step step = Career.championAt(anchor.blockPosition().asLong());
            DuelistEntity d = YgoEntities.spawnDuelist(level, anchor.blockPosition(), anchor.getYRot(),
                    EntitySpawnReason.STRUCTURE, step.duelist(), anchor.blockPosition());
            if (d != null) d.becomeChampion(step.index());
        }
    }
}
