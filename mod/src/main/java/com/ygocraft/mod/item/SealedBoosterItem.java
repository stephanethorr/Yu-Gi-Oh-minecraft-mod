package com.ygocraft.mod.item;

import com.ygocraft.core.booster.BoosterDefinition;
import com.ygocraft.core.booster.SealedBoosters;
import com.ygocraft.mod.collection.ShopService;
import net.minecraft.core.component.DataComponents;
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
 * Booster scellé (trouvé dans les coffres) : l'objet porte l'id du booster ({@link SealedBoosters#RANDOM_ID} pour le
 * Booster aléatoire). Clic droit → ouverture animée (même écran que la boutique), cartes ajoutées à la collection.
 */
public final class SealedBoosterItem extends Item {
    static final String BOOSTER_KEY = "ygocraft_booster";

    public SealedBoosterItem(Properties properties) { super(properties); }

    /** Un booster scellé de ce booster (nom affiché = nom du booster). */
    public static ItemStack create(BoosterDefinition def) {
        ItemStack stack = new ItemStack(YgoItems.SEALED_BOOSTER);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.putString(BOOSTER_KEY, def.id()));
        stack.set(DataComponents.ITEM_NAME, SealedBoosters.RANDOM_ID.equals(def.id())
                ? Component.translatable("item.ygocraft.sealed_booster.random")
                : Component.translatable("item.ygocraft.sealed_booster.named", def.name()));
        return stack;
    }

    /** Booster scellé à partir d'un id et d'un nom (onglet créatif). */
    public static ItemStack create(String boosterId, Component name) {
        ItemStack stack = new ItemStack(YgoItems.SEALED_BOOSTER);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.putString(BOOSTER_KEY, boosterId));
        stack.set(DataComponents.ITEM_NAME, name);
        return stack;
    }

    public static String boosterId(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getStringOr(BOOSTER_KEY, "");
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);
        String key = ShopService.openSealed(sp, boosterId(stack));
        if (key != null) {
            sp.sendSystemMessage(Component.translatable(key));
            return InteractionResult.FAIL;
        }
        if (!sp.getAbilities().instabuild) stack.shrink(1);
        return InteractionResult.SUCCESS_SERVER;
    }
}
