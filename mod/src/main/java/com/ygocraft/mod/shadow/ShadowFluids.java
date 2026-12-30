package com.ygocraft.mod.shadow;

import com.ygocraft.mod.YgoCraftMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.material.WaterFluid;

/**
 * Eaux du Royaume des ombres : l'eau noire et le sang. Ce sont des eaux (mêmes propriétés, tag {@code #water}), seule
 * la couleur change ; chacune a son seau.
 */
public final class ShadowFluids {
    private ShadowFluids() {}

    public static final Liquid BLACK_WATER = new Liquid("black_water", MapColor.COLOR_BLACK);
    public static final Liquid BLOOD = new Liquid("blood", MapColor.COLOR_RED);

    /** Une couleur : source, écoulement, bloc et seau. */
    public static final class Liquid {
        public final String name;
        public final FlowingFluid source, flowing;
        public final LiquidBlock block;
        public final Item bucket;

        private Liquid(String name, MapColor color) {
            this.name = name;
            Identifier id = id(name);
            source = Registry.register(BuiltInRegistries.FLUID, id, new Source(this));
            flowing = Registry.register(BuiltInRegistries.FLUID, id("flowing_" + name), new Flowing(this));
            block = Registry.register(BuiltInRegistries.BLOCK, id, new Block(source, BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(color).replaceable().noCollision()
                    .strength(100f).pushReaction(PushReaction.POPPED).noLootTable().liquid()));
            bucket = Registry.register(BuiltInRegistries.ITEM, id(name + "_bucket"), new BucketItem(source, new Item.Properties()
                    .craftRemainder(Items.BUCKET).stacksTo(1).setId(ResourceKey.create(Registries.ITEM, id(name + "_bucket")))));
        }
    }

    private static Identifier id(String name) { return Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, name); }

    private static final class Block extends LiquidBlock {
        private Block(FlowingFluid fluid, BlockBehaviour.Properties p) { super(fluid, p); }
    }

    /** L'eau, avec ses propres états, bloc et seau. */
    private abstract static class Water extends WaterFluid {
        abstract Liquid liquid();

        @Override public Fluid getFlowing() { return liquid().flowing; }
        @Override public Fluid getSource() { return liquid().source; }
        @Override public Item getBucket() { return liquid().bucket; }
        @Override public boolean isSame(Fluid f) { return f == liquid().source || f == liquid().flowing; }
        @Override protected boolean canConvertToSource(ServerLevel level) { return true; }

        @Override
        public BlockState createLegacyBlock(FluidState state) {
            return liquid().block.defaultBlockState().setValue(LiquidBlock.LEVEL, getLegacyLevel(state));
        }

        @Override
        public boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid other, Direction dir) {
            return dir == Direction.DOWN && !isSame(other) && !other.defaultFluidState().is(net.minecraft.tags.FluidTags.WATER);
        }
    }

    private static final class Source extends Water {
        private final Liquid liquid;
        private Source(Liquid liquid) { this.liquid = liquid; }
        @Override Liquid liquid() { return liquid; }
        @Override public int getAmount(FluidState state) { return 8; }
        @Override public boolean isSource(FluidState state) { return true; }
    }

    private static final class Flowing extends Water {
        private final Liquid liquid;
        private Flowing(Liquid liquid) {
            this.liquid = liquid;
            registerDefaultState(getStateDefinition().any().setValue(LEVEL, 7));
        }
        @Override Liquid liquid() { return liquid; }
        @Override
        protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
            super.createFluidStateDefinition(builder);
            builder.add(LEVEL);
        }
        @Override public int getAmount(FluidState state) { return state.getValue(LEVEL); }
        @Override public boolean isSource(FluidState state) { return false; }
    }

    /** Force l'enregistrement (chargement de la classe). */
    public static void init() {}
}
