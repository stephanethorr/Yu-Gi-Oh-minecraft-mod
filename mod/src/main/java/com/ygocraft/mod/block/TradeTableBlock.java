package com.ygocraft.mod.block;

import com.ygocraft.mod.trade.TradeTableManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Table d'échange : clic droit pour s'installer ; dès qu'un deuxième joueur s'installe, l'écran d'échange s'ouvre
 * pour les deux. Clic droit à nouveau pour se lever. Alternative au Duel Disk (touche « Défier ») et à /ygo trade.
 */
public final class TradeTableBlock extends Block {
    public TradeTableBlock(Properties properties) { super(properties); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp) TradeTableManager.onUse(sp, DuelTableBlock.key(level, pos), Vec3.atCenterOf(pos));
        return InteractionResult.SUCCESS_SERVER;
    }
}
