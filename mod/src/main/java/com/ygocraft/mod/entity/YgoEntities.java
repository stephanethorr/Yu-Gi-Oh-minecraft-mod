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

/** Entités du mod : le marchand de boosters et les duellistes errants. */
public final class YgoEntities {
    private YgoEntities() {}

    private static final ResourceKey<EntityType<?>> MERCHANT_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, "merchant"));

    public static final EntityType<MerchantEntity> MERCHANT = Registry.register(BuiltInRegistries.ENTITY_TYPE, MERCHANT_KEY,
            EntityType.Builder.<MerchantEntity>of(MerchantEntity::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f).fireImmune().clientTrackingRange(10).build(MERCHANT_KEY));

    private static final ResourceKey<EntityType<?>> DUELIST_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, "duelist"));

    /** Duelliste errant (PNJ, clic droit = duel contre le bot). */
    public static final EntityType<DuelistEntity> DUELIST = Registry.register(BuiltInRegistries.ENTITY_TYPE, DUELIST_KEY,
            EntityType.Builder.<DuelistEntity>of(DuelistEntity::new, MobCategory.MISC)
                    .sized(0.6f, 1.95f).clientTrackingRange(10).build(DUELIST_KEY));

    private static final ResourceKey<EntityType<?>> GUARDIAN_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, "shadow_guardian"));

    /** Gardien des sanctuaires du Royaume des ombres. */
    public static final EntityType<ShadowGuardianEntity> SHADOW_GUARDIAN = Registry.register(BuiltInRegistries.ENTITY_TYPE, GUARDIAN_KEY,
            EntityType.Builder.<ShadowGuardianEntity>of(ShadowGuardianEntity::new, MobCategory.MISC)
                    .sized(1.7f, 2.8f).fireImmune().clientTrackingRange(10).build(GUARDIAN_KEY));

    private static final ResourceKey<EntityType<?>> WRAITH_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, "wraith"));

    /** Spectre : le monstre du Royaume des ombres. */
    public static final EntityType<WraithEntity> WRAITH = Registry.register(BuiltInRegistries.ENTITY_TYPE, WRAITH_KEY,
            EntityType.Builder.<WraithEntity>of(WraithEntity::new, MobCategory.MONSTER)
                    .sized(0.7f, 2.0f).fireImmune().clientTrackingRange(8).build(WRAITH_KEY));

    public static void init() {
        FabricDefaultAttributeRegistry.register(WRAITH, WraithEntity.attributes());
        FabricDefaultAttributeRegistry.register(SHADOW_GUARDIAN, Mob.createMobAttributes()
                .add(net.minecraft.world.entity.ai.attributes.Attributes.SCALE, 1.85));
        FabricDefaultAttributeRegistry.register(MERCHANT, Mob.createMobAttributes());
        FabricDefaultAttributeRegistry.register(DUELIST, Mob.createMobAttributes()
                .add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.3));
        DuelistSpawner.init();
    }

    /**
     * Fait apparaître un duelliste. @param persona personnage voulu (null = au hasard, selon l'UUID)
     * @param home village d'attache (null = errant) @return le duelliste, ou null si impossible
     */
    public static DuelistEntity spawnDuelist(ServerLevel level, BlockPos pos, float yaw, EntitySpawnReason reason,
                                             com.ygocraft.core.duelist.DuelistPersona persona, BlockPos home) {
        DuelistEntity d = DUELIST.create(level, reason);
        if (d == null) return null;
        if (persona != null) d.setUUID(com.ygocraft.core.duelist.DuelistRoster.uuidFor(persona,
                new java.util.SplittableRandom(level.getRandom().nextLong())));
        d.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
        d.setYHeadRot(yaw);
        d.setYBodyRot(yaw);
        d.setHome(home);
        d.applyName();
        level.addFreshEntity(d);
        return d;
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
