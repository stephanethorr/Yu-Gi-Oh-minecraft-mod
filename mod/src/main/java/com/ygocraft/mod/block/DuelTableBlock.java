package com.ygocraft.mod.block;

import com.ygocraft.mod.duel.TableManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Table de duel : clic droit pour s'asseoir (2 places), le duel démarre quand les deux places sont prises ;
 * pendant un duel, clic droit pour l'observer. Maj + clic droit seul : duel d'entraînement contre le bot.
 * <p>Posée par un joueur, elle fait 3 blocs de large sur 2 de long ({@code facing} = sens de la longueur) ;
 * le bloc principal ({@code part=1}, devant au milieu) porte le modèle entier et le salon. {@code part=6} = table
 * d'un seul bloc (celles posées avant).</p>
 */
public final class DuelTableBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final int MAIN = 1, SINGLE = 6;
    /** 0-2 : rangée de devant (gauche, milieu, droite) ; 3-5 : rangée de derrière. */
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, SINGLE);
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 13, 16);

    public DuelTableBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, SINGLE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, PART); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    private static BlockPos partPos(BlockPos main, Direction facing, int part) {
        return main.relative(facing.getClockWise(), part % 3 - 1).relative(facing, part / 3);
    }

    private static BlockPos mainPos(BlockState state, BlockPos pos) {
        int part = state.getValue(PART);
        if (part == SINGLE) return pos;
        Direction f = state.getValue(FACING);
        return pos.relative(f.getClockWise(), 1 - part % 3).relative(f, -(part / 3));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction f = context.getHorizontalDirection();
        for (int part = 0; part < SINGLE; part++) {
            BlockPos p = partPos(context.getClickedPos(), f, part);
            if (!context.getLevel().getBlockState(p).canBeReplaced(context)) return null;     // pas la place
        }
        return defaultBlockState().setValue(FACING, f).setValue(PART, MAIN);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (state.getValue(PART) != MAIN) return;
        for (int part = 0; part < SINGLE; part++)
            if (part != MAIN) level.setBlock(partPos(pos, state.getValue(FACING), part), state.setValue(PART, part), Block.UPDATE_ALL);
    }

    /** Un morceau cassé : les voisins de la même table tombent à leur tour (l'objet tombe du bloc principal). */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction dir, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        int part = state.getValue(PART);
        if (part == SINGLE) return state;
        Direction f = state.getValue(FACING);
        BlockPos main = mainPos(state, pos);
        for (int other = 0; other < SINGLE; other++) {
            if (!partPos(main, f, other).equals(neighborPos)) continue;
            if (!neighbor.is(this) || neighbor.getValue(PART) != other || neighbor.getValue(FACING) != f)
                return Blocks.AIR.defaultBlockState();
        }
        return state;
    }

    /** En créatif, casser un morceau ne doit pas faire tomber la table du bloc principal. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos main = mainPos(state, pos);
        if (!level.isClientSide() && player.isCreative() && !main.equals(pos) && level.getBlockState(main).is(this))
            level.setBlock(main, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp) {
            BlockPos main = mainPos(state, pos);
            TableManager.onUse(sp, key(level, main), Vec3.atCenterOf(main), sp.isShiftKeyDown());
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    public static String key(Level level, BlockPos pos) {
        return TableManager.key(level.dimension().toString(), pos.getX(), pos.getY(), pos.getZ());
    }
}
