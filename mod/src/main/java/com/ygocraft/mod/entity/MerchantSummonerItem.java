package com.ygocraft.mod.entity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * Œuf du Marchand de boosters : clic droit sur un bloc = un marchand apparaît dessus, tourné vers le joueur.
 * Réservé aux opérateurs (refusé sinon, sans consommer l'objet) ; non craftable, onglet créatif uniquement.
 */
public class MerchantSummonerItem extends Item {
    public MerchantSummonerItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel level) || !(ctx.getPlayer() instanceof ServerPlayer player))
            return InteractionResult.SUCCESS;
        if (!MerchantEntity.isOperator(player)) {
            player.sendSystemMessage(Component.translatable("ygocraft.merchant.op_only"));
            return InteractionResult.FAIL;
        }
        var pos = ctx.getClickedPos().relative(ctx.getClickedFace());
        float yaw = player.getYRot() + 180f;                           // face au joueur
        if (YgoEntities.spawnMerchant(level, pos, yaw, EntitySpawnReason.SPAWN_ITEM_USE) == null) return InteractionResult.FAIL;
        if (!player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        return InteractionResult.SUCCESS_SERVER;
    }
}
