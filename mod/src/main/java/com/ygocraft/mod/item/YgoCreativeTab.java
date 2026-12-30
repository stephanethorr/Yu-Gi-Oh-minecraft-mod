package com.ygocraft.mod.item;

import com.ygocraft.core.booster.SealedBoosters;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.block.YgoBlocks;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

/** Onglet créatif « YGOCraft » : tous les objets du mod (Duel Disk dans les 16 couleurs, boosters scellés compris). */
public final class YgoCreativeTab {
    private YgoCreativeTab() {}

    public static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
            Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, "main"),
            FabricCreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.ygocraft"))
                    .icon(() -> new ItemStack(YgoItems.DUEL_DISK))
                    .displayItems((params, out) -> {
                        out.accept(YgoItems.BINDER);
                        out.accept(YgoItems.DUEL_DISK);
                        for (DyeColor c : DyeColor.values()) {
                            ItemStack disk = new ItemStack(YgoItems.DUEL_DISK);
                            disk.set(DataComponents.DYED_COLOR, new DyedItemColor(c.getTextureDiffuseColor() & 0xFFFFFF));
                            out.accept(disk);
                        }
                        out.accept(YgoItems.MONEY_BAG_SMALL);
                        out.accept(YgoItems.MONEY_BAG_MEDIUM);
                        out.accept(YgoItems.MONEY_BAG_LARGE);
                        out.accept(YgoItems.MERCHANT_SUMMONER);
                        out.accept(YgoBlocks.DUEL_TABLE_ITEM);
                        out.accept(YgoBlocks.TRADE_TABLE_ITEM);
                        out.accept(com.ygocraft.mod.places.Places.DUEL_LIFT_ITEM);
                        com.ygocraft.mod.block.ShadowBlocks.ALL.forEach(out::accept);
                        out.accept(com.ygocraft.mod.shadow.ShadowFluids.BLACK_WATER.bucket);
                        out.accept(com.ygocraft.mod.shadow.ShadowFluids.BLOOD.bucket);
                        out.accept(com.ygocraft.mod.shadow.FragmentExit.SOUL_FRAGMENT);
                        out.accept(SealedBoosterItem.create(SealedBoosters.RANDOM_ID, Component.translatable("item.ygocraft.sealed_booster.random")));
                        for (SealedBoosters.Bundled b : SealedBoosters.BUNDLED)        // un booster de chaque extension
                            out.accept(SealedBoosterItem.create(b.id(), Component.translatable("item.ygocraft.sealed_booster.named", b.setName())));
                        out.accept(YgoItems.PORTABLE_SHOP);
                        out.accept(YgoBlocks.ORICHALCUM_ORE_ITEM);
                        out.accept(YgoItems.ORICHALCUM_POWDER);
                        out.accept(YgoItems.ORICHALCUM);
                        for (var m : YgoItems.MILLENNIUM) out.accept(m);
                    })
                    .build());

    public static void init() {}
}
