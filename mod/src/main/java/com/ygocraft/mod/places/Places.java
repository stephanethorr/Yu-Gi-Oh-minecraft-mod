package com.ygocraft.mod.places;

import com.ygocraft.mod.YgoCraftMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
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

    private static final Identifier LIFT_ID = Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, "duel_lift");

    public static final Block DUEL_LIFT = Registry.register(BuiltInRegistries.BLOCK, LIFT_ID,
            new DuelLiftBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, LIFT_ID))
                    .strength(2.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()));

    public static final Item DUEL_LIFT_ITEM = Registry.register(BuiltInRegistries.ITEM, LIFT_ID,
            new BlockItem(DUEL_LIFT, new Item.Properties().useBlockDescriptionPrefix()
                    .setId(ResourceKey.create(Registries.ITEM, LIFT_ID))));

    public static void init() { DuelLifts.init(); }

    /** Repère (entité {@code minecraft:marker}) sur l'estrade d'une arène : là où placer un champion. */
    public static final String CHAMPION_TAG = "ygocraft.places.champion";
    /** Duelliste attaché à un lieu : ne repart jamais. */
    public static final String RESIDENT_TAG = "ygocraft.places.resident";

    /** Repères de champion chargés dans la zone. */
    public static List<Marker> championAnchors(ServerLevel level, AABB area) {
        return level.getEntities(EntityTypeTest.forClass(Marker.class), area, (Entity e) -> e.entityTags().contains(CHAMPION_TAG));
    }
}
