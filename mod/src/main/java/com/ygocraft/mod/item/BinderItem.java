package com.ygocraft.mod.item;

import com.ygocraft.mod.collection.CollectionService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * Le Classeur : objet ordinaire (jeter, ranger, perdre, refabriquer). Clic droit → ouvre la collection VIRTUELLE de celui
 * qui clique, quel que soit le classeur : aucune carte n'est un item, rien n'est rangé dans l'objet.
 */
public final class BinderItem extends Item {
    public BinderItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        CollectionService.openFor(sp);
        return InteractionResult.SUCCESS_SERVER;
    }
}
