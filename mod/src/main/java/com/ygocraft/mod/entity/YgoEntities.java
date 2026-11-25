package com.ygocraft.mod.entity;

import com.ygocraft.mod.YgoCraftMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;

/** Entités du mod : le marchand de boosters (et, plus tard, les duellistes errants). */
public final class YgoEntities {
    private YgoEntities() {}

    private static final ResourceKey<EntityType<?>> MERCHANT_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, "merchant"));

    public static final EntityType<MerchantEntity> MERCHANT = Registry.register(BuiltInRegistries.ENTITY_TYPE, MERCHANT_KEY,
            EntityType.Builder.<MerchantEntity>of(MerchantEntity::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f).fireImmune().clientTrackingRange(10).build(MERCHANT_KEY));

    public static void init() {
        FabricDefaultAttributeRegistry.register(MERCHANT, Mob.createMobAttributes());
    }

    /** Fait apparaître un marchand, tourné vers {@code yaw}. @return le marchand, ou null si impossible */
    public static MerchantEntity spawnMerchant(ServerLevel level, BlockPos pos, float yaw, EntitySpawnReason reason) {
        MerchantEntity m = MERCHANT.create(level, reason);
        if (m == null) return null;
        m.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
        m.setYHeadRot(yaw);
        m.setYBodyRot(yaw);
        level.addFreshEntity(m);
        return m;
    }
}
