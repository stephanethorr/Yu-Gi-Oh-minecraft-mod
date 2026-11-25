package com.ygocraft.mod.block;

import com.ygocraft.mod.duel.TableManager;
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
 * Table de duel : clic droit pour s'asseoir (2 places), le duel démarre quand les deux places sont prises ;
 * pendant un duel, clic droit pour l'observer. Maj + clic droit seul : duel d'entraînement contre le bot.
 */
public final class DuelTableBlock extends Block {
    public DuelTableBlock(Properties properties) { super(properties); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp) {
            TableManager.onUse(sp, key(level, pos), Vec3.atCenterOf(pos), sp.isShiftKeyDown());
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    public static String key(Level level, BlockPos pos) {
        return TableManager.key(level.dimension().toString(), pos.getX(), pos.getY(), pos.getZ());
    }
}
