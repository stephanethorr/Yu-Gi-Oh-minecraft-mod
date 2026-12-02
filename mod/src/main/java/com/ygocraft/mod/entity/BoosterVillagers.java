package com.ygocraft.mod.entity;

import com.google.common.collect.ImmutableSet;
import com.ygocraft.mod.YgoCraftMod;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.object.builder.v1.world.poi.PoiHelper;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.trading.TradeSet;

/**
 * Villageois « Marchand de boosters » : un métier de villageois ordinaire (il naît, se déplace, dort, se fait
 * attaquer par les zombies comme les autres) dont le bloc de métier est la Table d'échange. Différence avec un
 * villageois classique : pas de troc d'émeraudes, le clic droit ouvre la boutique de boosters — comme le Marchand
 * que font apparaître les opérateurs ({@link MerchantEntity}), mais sans être invincible.
 */
public final class BoosterVillagers {
    private BoosterVillagers() {}

    public static final Identifier ID = Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, "booster_merchant");
    public static final ResourceKey<PoiType> POI = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, ID);
    public static final ResourceKey<VillagerProfession> PROFESSION = ResourceKey.create(Registries.VILLAGER_PROFESSION, ID);

    /** À appeler après l'enregistrement des blocs (la Table d'échange doit exister). */
    public static void init() {
        PoiHelper.register(ID, 1, 1, com.ygocraft.mod.block.YgoBlocks.TRADE_TABLE);
        Registry.register(BuiltInRegistries.VILLAGER_PROFESSION, PROFESSION, new VillagerProfession(
                Component.translatable("entity.ygocraft.villager.booster_merchant"),
                holder -> holder.is(POI),
                holder -> holder.is(POI),
                ImmutableSet.of(),
                ImmutableSet.of(),
                SoundEvents.VILLAGER_WORK_LIBRARIAN,
                new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<ResourceKey<TradeSet>>()));   // aucun troc : la boutique
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!isBoosterMerchant(entity)) return InteractionResult.PASS;
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.SUCCESS;         // une seule ouverture par clic
            if (player instanceof ServerPlayer sp) com.ygocraft.mod.collection.ShopService.openAt(sp, entity);
            return InteractionResult.SUCCESS;
        });
    }

    /** Villageois adulte qui exerce le métier de Marchand de boosters (les enfants restent des enfants). */
    public static boolean isBoosterMerchant(Entity entity) {
        return entity instanceof Villager v && !v.isBaby() && v.getVillagerData().profession().is(PROFESSION);
    }
}
