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

    /** Poudre d'Orichalque (minerai) ; 4 poudres = 1 Orichalque, ingrédient de chaque recette du mod. */
    public static final Item ORICHALCUM_POWDER = register("orichalcum_powder", new Item(props("orichalcum_powder")));
    public static final Item ORICHALCUM = register("orichalcum", new Item(props("orichalcum").rarity(Rarity.UNCOMMON)));

    /** Boutique portable (bloc d'émeraude + Orichalque + 7 boosters scellés quelconques) : la boutique sans PNJ. */
    public static final Item PORTABLE_SHOP = register("portable_shop",
            new PortableShopItem(props("portable_shop").stacksTo(1).rarity(Rarity.RARE)));

    /** Œuf du Marchand de boosters (opérateurs seulement). */
    public static final Item MERCHANT_SUMMONER = register("merchant_summoner",
            new com.ygocraft.mod.entity.MerchantSummonerItem(props("merchant_summoner").stacksTo(16).rarity(Rarity.EPIC)));

    public static final Item MONEY_BAG_SMALL = register("money_bag_small",
            new MoneyBagItem("small", props("money_bag_small").stacksTo(16)));
    public static final Item MONEY_BAG_MEDIUM = register("money_bag_medium",
            new MoneyBagItem("medium", props("money_bag_medium").stacksTo(16).rarity(Rarity.UNCOMMON)));
    public static final Item MONEY_BAG_LARGE = register("money_bag_large",
            new MoneyBagItem("large", props("money_bag_large").stacksTo(16).rarity(Rarity.RARE)));

    /** Objets du Millénium, dans l'ordre de {@code Millennium.Item} (un seul exemplaire, résistent au feu). */
    public static final Item[] MILLENNIUM = java.util.Arrays.stream(com.ygocraft.core.millennium.Millennium.Item.values())
            .map(m -> register(m.id, new Item(props(m.id).stacksTo(1).fireResistant().rarity(Rarity.EPIC))))
            .toArray(Item[]::new);

    private static Item.Properties props(String name) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, name)));
    }

    private static Item register(String name, Item item) {
        return Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, name), item);
    }

    /** Force le chargement de la classe (enregistrement) depuis l'entrypoint. */
    public static void init() {}
}
