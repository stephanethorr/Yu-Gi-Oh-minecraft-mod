package com.ygocraft.mod.places;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Élévateur de duel : marcher dessus le fait monter de {@code height} blocs (ou redescendre s'il est en haut).
 * Clic droit quand il est en bas : change la hauteur. Le trajet lui-même est dans {@link DuelLifts}.
 */
public final class DuelLiftBlock extends Block {
    public static final IntegerProperty HEIGHT = IntegerProperty.create("height", 1, 10);
    public static final BooleanProperty UP = BooleanProperty.create("up");

    public DuelLiftBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HEIGHT, 8).setValue(UP, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HEIGHT, UP);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(UP)) return InteractionResult.PASS;
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            int max = Math.min(10, level.getMaxY() - pos.getY());       // jamais au-dessus de la limite du monde
            int height = state.getValue(HEIGHT) >= max ? Math.min(5, max) : state.getValue(HEIGHT) + 1;
            if (height < 1) return InteractionResult.PASS;
            level.setBlockAndUpdate(pos, state.setValue(HEIGHT, height));
            sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("ygocraft.lift.height", height));
        }
        return InteractionResult.SUCCESS;
    }

    /** En haut et plus personne autour : il redescend seul, pour le joueur suivant. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(UP)) return;
        boolean someone = level.players().stream().anyMatch(p -> !p.isSpectator()
                && Math.abs(p.getX() - pos.getX() - 0.5) < 6 && Math.abs(p.getZ() - pos.getZ() - 0.5) < 6 && p.getY() > pos.getY() - 1);
        if (someone || !DuelLifts.start(level, pos, state)) level.scheduleTick(pos, this, 200);
    }
}
