package com.ygocraft.mod.block;

import com.ygocraft.mod.YgoCraftMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ColorRGBA;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Blocs du Royaume des ombres (textures : {@code tools/ShadowArt}). */
public final class ShadowBlocks {
    private ShadowBlocks() {}

    /** Dans l'ordre d'affichage (inventaire créatif). */
    public static final List<Block> ALL = new ArrayList<>();

    public static final Block SHADOW_SAND = register("shadow_sand", p -> new ColoredFallingBlock(new ColorRGBA(0xFF26262A), p),
            of(0.5f, SoundType.SAND));
    public static final Block ASH_BLOCK = register("ash_block", Block::new, of(0.5f, SoundType.SAND));
    public static final Block SHADOW_DIRT = register("shadow_dirt", Block::new, of(0.5f, SoundType.GRAVEL));
    public static final Block ASH_GRAVEL = register("ash_gravel", p -> new ColoredFallingBlock(new ColorRGBA(0xFF4A4A50), p),
            of(0.6f, SoundType.GRAVEL));
    public static final Block PALE_SAND = register("pale_sand", p -> new ColoredFallingBlock(new ColorRGBA(0xFF9A98A0), p),
            of(0.5f, SoundType.SAND));
    public static final Block PALE_LOG = register("pale_log", RotatedPillarBlock::new, of(2f, SoundType.WOOD));
    public static final Block PALE_BRICKS = register("pale_bricks", Block::new, stone(1.5f));
    public static final Block GLOOM_STONE = register("gloom_stone", Block::new, stone(1.5f));
    public static final Block GLOOM_BRICKS = register("gloom_bricks", Block::new, stone(2f));
    public static final Block CRACKED_GLOOM_BRICKS = register("cracked_gloom_bricks", Block::new, stone(1.5f));
    public static final Block RUNE_STONE = register("rune_stone", Block::new, stone(2f).lightLevel(s -> 7));
    public static final Block DEAD_LOG = register("dead_log", RotatedPillarBlock::new, of(2f, SoundType.WOOD));
    public static final Block DEAD_PLANKS = register("dead_planks", Block::new, of(2f, SoundType.WOOD));
    public static final Block DEAD_BRANCH = register("dead_branch", Branch::new, of(0.4f, SoundType.WOOD).noOcclusion());
    public static final Block DEAD_LEAVES = register("dead_leaves", Block::new,
            of(0.2f, SoundType.GRASS).noOcclusion());
    public static final Block ANCIENT_BONE = register("ancient_bone", RotatedPillarBlock::new, of(2f, SoundType.BONE_BLOCK));
    public static final Block ANCIENT_SKULL = register("ancient_skull", Block::new, of(1f, SoundType.BONE_BLOCK).noOcclusion());
    public static final Block BONE_LITTER = register("bone_litter", Tuft::new, plant(SoundType.BONE_BLOCK));
    public static final Block ASH_TUFT = register("ash_tuft", Tuft::new, plant(SoundType.GRASS));
    public static final Block SOUL_CRYSTAL = register("soul_crystal", Block::new,
            of(0.6f, SoundType.AMETHYST).lightLevel(s -> 12).noOcclusion());

    private static BlockBehaviour.Properties of(float strength, SoundType sound) {
        return BlockBehaviour.Properties.of().strength(strength).sound(sound);
    }

    private static BlockBehaviour.Properties stone(float strength) {
        return of(strength, SoundType.STONE).requiresCorrectToolForDrops().strength(strength, 6f);
    }

    private static BlockBehaviour.Properties plant(SoundType sound) {
        return of(0f, sound).noCollision().noOcclusion().replaceable();
    }

    private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
        Identifier id = Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, name);
        Block block = Registry.register(BuiltInRegistries.BLOCK, id, factory.apply(props.setId(ResourceKey.create(Registries.BLOCK, id))));
        Registry.register(BuiltInRegistries.ITEM, id, new BlockItem(block,
                new Item.Properties().useBlockDescriptionPrefix().setId(ResourceKey.create(Registries.ITEM, id))));
        ALL.add(block);
        return block;
    }

    /** Force l'enregistrement (chargement de la classe). */
    public static void init() {}

    /** Branche morte : tige fine orientable. */
    static final class Branch extends RotatedPillarBlock {
        private static final VoxelShape X = Block.box(0, 5, 5, 16, 11, 11), Y = Block.box(5, 0, 5, 11, 16, 11),
                Z = Block.box(5, 5, 0, 11, 11, 16);

        Branch(BlockBehaviour.Properties p) { super(p); }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            Direction.Axis axis = state.getValue(AXIS);
            return axis == Direction.Axis.X ? X : axis == Direction.Axis.Y ? Y : Z;
        }
    }

    /** Touffe ou débris posés au sol (modèle en croix). */
    static final class Tuft extends Block {
        Tuft(BlockBehaviour.Properties p) { super(p); }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return Block.box(2, 0, 2, 14, 8, 14);
        }

        @Override
        protected boolean canSurvive(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos) {
            return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
        }

        @Override
        protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
                                         net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                                         BlockPos neighbourPos, BlockState neighbour, net.minecraft.util.RandomSource random) {
            return canSurvive(state, level, pos) ? state : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        }
    }
}
