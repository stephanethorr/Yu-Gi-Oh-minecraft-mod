package com.ygocraft.mod.item;

import com.ygocraft.core.economy.MoneyBags;
import com.ygocraft.mod.config.ServerConfigLoader;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.world.item.ItemStack;

import java.util.SplittableRandom;

/** Sacs d'argent dans les coffres générés (toute table {@code chests/…}) : au plus un par coffre, plus rare s'il est gros. */
public final class ChestMoneyBags {
    private ChestMoneyBags() {}

    public static void init() {
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            if (!table.is(key -> key.identifier().getPath().startsWith("chests/"))) return;
            SplittableRandom rng = new SplittableRandom(context.getRandom().nextLong());
            MoneyBags.pickForChest(ServerConfigLoader.get().economy().moneyBags(), rng)
                    .ifPresent(bag -> drops.add(new ItemStack(switch (bag.size()) {
                        case "large" -> YgoItems.MONEY_BAG_LARGE;
                        case "medium" -> YgoItems.MONEY_BAG_MEDIUM;
                        default -> YgoItems.MONEY_BAG_SMALL;
                    })));
        });
    }
}
