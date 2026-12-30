package com.ygocraft.mod.block;

import com.ygocraft.mod.YgoCraftMod;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Pierre au sommet du portail d'un sanctuaire : émet un rayon de balise violet (dessiné par le client). Incassable et
 * sans objet : pas de balise ni de socle à miner.
 */
public final class ShadowBeacon extends BaseEntityBlock {
    private static final Identifier ID = Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, "shadow_beacon");

    public static final ShadowBeacon BLOCK = Registry.register(BuiltInRegistries.BLOCK, ID, new ShadowBeacon(
            BlockBehaviour.Properties.of().strength(-1f, 3600000f).sound(SoundType.STONE).lightLevel(s -> 15)
                    .setId(ResourceKey.create(Registries.BLOCK, ID))));

    public static final BlockEntityType<Entity> TYPE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ID,
            FabricBlockEntityTypeBuilder.create(Entity::new, BLOCK).build());

    private ShadowBeacon(BlockBehaviour.Properties p) { super(p); }

    /** Force l'enregistrement (chargement de la classe). */
    public static void init() {}

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Entity(pos, state); }

    public static final class Entity extends BlockEntity {
        Entity(BlockPos pos, BlockState state) { super(TYPE, pos, state); }
    }
}
