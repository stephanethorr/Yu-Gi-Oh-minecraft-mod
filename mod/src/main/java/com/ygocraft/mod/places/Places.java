package com.ygocraft.mod.places;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Lieux à découvrir (boutique, arène, ruines) : structures en datapack ({@code data/ygocraft/worldgen}), dessinées par
 * {@code tools/places/PlacesStructures.java}. Ici : les étiquettes d'entité que ces structures posent.
 */
public final class Places {
    private Places() {}

    /** Repère (entité {@code minecraft:marker}) sur l'estrade d'une arène : là où placer un champion. */
    public static final String CHAMPION_TAG = "ygocraft.places.champion";
    /** Duelliste attaché à un lieu : ne repart jamais. */
    public static final String RESIDENT_TAG = "ygocraft.places.resident";

    /** Repères de champion chargés dans la zone. */
    public static List<Marker> championAnchors(ServerLevel level, AABB area) {
        return level.getEntities(EntityTypeTest.forClass(Marker.class), area, (Entity e) -> e.entityTags().contains(CHAMPION_TAG));
    }
}
