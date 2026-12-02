package com.ygocraft.mod.item;

import com.ygocraft.mod.duel.DuelManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Duel Disk : clic droit SUR un joueur proche (10 à 20 blocs selon la config) pour le défier.
 * Pendant le duel, les deux joueurs doivent rester à portée (sinon avertissement puis abandon).
 */
public final class DuelDiskItem extends Item {
    public DuelDiskItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (player.level().isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer from) || !(target instanceof ServerPlayer to)) return InteractionResult.PASS;
        String key = DuelManager.get().challengeWithDisk(from, to);
        if (key != null) {
            Component msg = Component.translatable(key, to.getName());
            if (key.contains(".error.")) from.sendSystemMessage(msg.copy().withStyle(s -> s.withColor(0xFF5555)));
            else from.sendSystemMessage(msg);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    /** Clic droit dans le vide : liste des joueurs à portée qui ont un Duel Disk (1v1 ou 2v2). */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) com.ygocraft.mod.duel.DiskLobbyManager.showPlayers(sp);
        return InteractionResult.SUCCESS;
    }
}
