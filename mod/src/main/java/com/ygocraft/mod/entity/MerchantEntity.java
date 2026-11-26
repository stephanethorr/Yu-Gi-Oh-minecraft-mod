package com.ygocraft.mod.entity;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.Explosion;

/**
 * Marchand de boosters : PNJ humanoïde immobile et sans IA, invincible (coups, feu, chute, explosions, poussée),
 * qui ne disparaît jamais. Clic droit = la boutique de boosters. Seul un opérateur le fait apparaître
 * ({@link MerchantSummonerItem}, {@code /ygo merchant}) et le retire (clic droit en étant accroupi).
 */
public class MerchantEntity extends PathfinderMob {
    public MerchantEntity(EntityType<? extends MerchantEntity> type, Level level) {
        super(type, level);
        setNoAi(true);
        setInvulnerable(true);
        setPersistenceRequired();
        setSilent(true);
        setCustomName(Component.translatable("entity.ygocraft.merchant"));
        setCustomNameVisible(true);
    }

    /** Opérateur du serveur (niveau « maître du jeu »), le seul à pouvoir faire apparaître / retirer un marchand. */
    public static boolean isOperator(ServerPlayer p) {
        return Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(p.createCommandSourceStack());
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp) use(sp);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** Clic droit d'un joueur (côté serveur) : boutique ; un OP accroupi retire le marchand. @return true si retiré */
    public boolean use(ServerPlayer sp) {
        if (sp.isShiftKeyDown() && isOperator(sp)) {
            discard();
            sp.sendSystemMessage(Component.translatable("ygocraft.merchant.removed"));
            return true;
        }
        com.ygocraft.mod.collection.ShopService.openFor(sp);
        return false;
    }

    // ------------------------------------------------------------------ invincible et immobile
    // (les dégâts de chute, de feu, d'explosion et le recul passent tous par hurtServer : refusés)

    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public void push(Entity entity) {}
    @Override public void push(double x, double y, double z) {}
    @Override protected void doPush(Entity entity) {}
    @Override protected void pushEntities() {}
    @Override public boolean ignoreExplosion(Explosion explosion) { return true; }
    @Override public boolean displayFireAnimation() { return false; }
    @Override public boolean isAttackable() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean requiresCustomPersistence() { return true; }

    @Override
    public void tick() {
        super.tick();
        clearFire();                                                  // ni flammes, ni lave
    }
}
