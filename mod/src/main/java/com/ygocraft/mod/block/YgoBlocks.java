package com.ygocraft.mod.block;

import com.ygocraft.mod.YgoCraftMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Blocs du mod. */
public final class YgoBlocks {
    private YgoBlocks() {}

    public static final Block DUEL_TABLE = register("duel_table",
            new DuelTableBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id("duel_table")))
                    .strength(2.0f).sound(SoundType.WOOD).noOcclusion()));

    public static final Item DUEL_TABLE_ITEM = Registry.register(BuiltInRegistries.ITEM, id("duel_table"),
            new BlockItem(DUEL_TABLE, new Item.Properties().useBlockDescriptionPrefix()
                    .setId(ResourceKey.create(Registries.ITEM, id("duel_table")))));

    public static final Block TRADE_TABLE = register("trade_table",
            new TradeTableBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id("trade_table")))
                    .strength(2.0f).sound(SoundType.WOOD).noOcclusion()));

    public static final Item TRADE_TABLE_ITEM = Registry.register(BuiltInRegistries.ITEM, id("trade_table"),
            new BlockItem(TRADE_TABLE, new Item.Properties().useBlockDescriptionPrefix()
                    .setId(ResourceKey.create(Registries.ITEM, id("trade_table")))));

    private static Identifier id(String name) { return Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, name); }

    private static Block register(String name, Block block) {
        return Registry.register(BuiltInRegistries.BLOCK, id(name), block);
    }

    public static void init() {}
}
