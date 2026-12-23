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
 * Booster aléatoire). Clic droit → ouverture animée d'UN booster (même écran que la boutique) ; Maj + clic droit →
 * toute la pile tenue en main est ouverte d'un coup (ouverture groupée). Cartes ajoutées à la collection.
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

    /**
     * Ajoute jusqu'à {@code count} boosters à l'inventaire, un par un tant qu'il y a de la place ({@code add} détruit le
     * surplus en mode créatif ; un joueur mort perdrait son inventaire). @return nombre réellement ajouté
     */
    public static int addToInventory(net.minecraft.server.level.ServerPlayer player, BoosterDefinition def, int count) {
        var inventory = player.getInventory();
        int added = 0;
        while (player.isAlive() && added < count) {
            ItemStack one = create(def);
            if (inventory.getSlotWithRemainingSpace(one) < 0 && inventory.getFreeSlot() < 0) break;
            inventory.add(one);
            added++;
        }
        return added;
    }

    public static String boosterId(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getStringOr(BOOSTER_KEY, "");
    }

    /** Clic droit : 1 ; Maj + clic droit : toute la pile (au plus {@code BoosterShop.MAX_BULK}). */
    public static int countToOpen(boolean sneaking, int stackSize) {
        return sneaking ? Math.clamp(stackSize, 1, com.ygocraft.core.booster.BoosterShop.MAX_BULK) : 1;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        ItemStack stack = player.getItemInHand(hand);
        int count = countToOpen(sp.isShiftKeyDown(), stack.getCount());
        String key = ShopService.openSealed(sp, boosterId(stack), count);
        if (key != null) {
            sp.sendSystemMessage(Component.translatable(key));
            return InteractionResult.FAIL;
        }
        if (!sp.getAbilities().instabuild) stack.shrink(count);
        return InteractionResult.SUCCESS_SERVER;
    }
}
