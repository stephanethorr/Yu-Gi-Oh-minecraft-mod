package com.ygocraft.mod.item;

import com.ygocraft.mod.YgoCraftMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** Items du mod (aucune carte n'est un item : seulement les objets « physiques »). */
public final class YgoItems {
    private YgoItems() {}

    public static final Item BINDER = register("binder",
            new BinderItem(props("binder").stacksTo(1).rarity(Rarity.UNCOMMON)));

    public static final Item DUEL_DISK = register("duel_disk",
            new DuelDiskItem(props("duel_disk").stacksTo(1).rarity(Rarity.RARE)));

    public static final Item SEALED_BOOSTER = register("sealed_booster",
            new SealedBoosterItem(props("sealed_booster").stacksTo(16).rarity(Rarity.UNCOMMON)));

    private static Item.Properties props(String name) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, name)));
    }

    private static Item register(String name, Item item) {
        return Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, name), item);
    }

    /** Force le chargement de la classe (enregistrement) depuis l'entrypoint. */
    public static void init() {}
}
