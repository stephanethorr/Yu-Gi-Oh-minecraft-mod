package com.ygocraft.mod.entity;

import com.ygocraft.mod.duel.DuelManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Le Gardien des sanctuaires du Royaume des ombres : un duelliste immobile et invulnérable, qui ne s'en va jamais.
 * Le battre rend la liberté au prisonnier ({@code ShadowRealm.guardianBeaten}).
 */
public class ShadowGuardianEntity extends DuelistEntity {
    public ShadowGuardianEntity(EntityType<? extends ShadowGuardianEntity> type, Level level) {
        super(type, level);
    }

    public static ShadowGuardianEntity spawn(ServerLevel level, BlockPos pos, float yaw) {
        ShadowGuardianEntity g = YgoEntities.SHADOW_GUARDIAN.create(level, EntitySpawnReason.STRUCTURE);
        if (g == null) return null;
        g.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
        g.setYHeadRot(yaw);
        g.setYBodyRot(yaw);
        g.applyName();
        level.addFreshEntity(g);
        return g;
    }

    private static Component title() { return Component.translatable("entity.ygocraft.shadow_guardian"); }

    @Override
    public void applyName() {
        setCustomName(title());
        setCustomNameVisible(true);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    public String challenge(ServerPlayer player) {
        String err = isInDuel() ? "ygocraft.duelist.error.busy"
                : DuelManager.get().startGuardianDuel(player, title().getString());
        if (err != null) {
            player.sendSystemMessage(Component.translatable(err));
            return err;
        }
        engage(player);
        player.sendSystemMessage(Component.translatable("ygocraft.shadow.guardian.accepted"));
        return null;
    }

    @Override protected boolean leavesWhenAlone() { return false; }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurtServer(level, source, amount);
    }
}
