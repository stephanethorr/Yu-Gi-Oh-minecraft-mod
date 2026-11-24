package com.ygocraft.mod.item;

import com.ygocraft.mod.collection.CollectionService;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/**
 * Le Classeur : clic droit → ouvre la collection VIRTUELLE du joueur (aucune carte n'est un item).
 * Il est lié à son propriétaire au premier usage ; un autre joueur ne peut pas l'ouvrir.
 */
public final class BinderItem extends Item {
    static final String OWNER_KEY = "ygocraft_owner";
    static final String OWNER_NAME_KEY = "ygocraft_owner_name";

    public BinderItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        String owner = tag.getStringOr(OWNER_KEY, "");
        if (owner.isEmpty()) {
            bind(stack, sp);
        } else if (!owner.equals(sp.getUUID().toString())) {
            sp.sendSystemMessage(Component.translatable("ygocraft.binder.not_yours", tag.getStringOr(OWNER_NAME_KEY, "?")));
            return InteractionResult.FAIL;
        }
        CollectionService.openFor(sp);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** Lie le classeur à ce joueur (nom affiché dans l'infobulle via le nom de l'objet). */
    public static void bind(ItemStack stack, ServerPlayer player) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> {
            t.putString(OWNER_KEY, player.getUUID().toString());
            t.putString(OWNER_NAME_KEY, player.getName().getString());
        });
        stack.set(DataComponents.CUSTOM_NAME, Component.translatable("item.ygocraft.binder.owned", player.getName().getString()));
    }
}
