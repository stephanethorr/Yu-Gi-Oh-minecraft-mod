package com.ygocraft.mod.effect;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** Effets du mod. Les dégâts de chute sont annulés par MillenniumService (ALLOW_DAMAGE) ; l'effet sert d'icône. */
public final class YgoEffects {
    private YgoEffects() {}

    /** Sceptre du Millénium : plus de dégâts de chute (aucun effet de Minecraft ne le fait). */
    public static final Holder<MobEffect> NO_FALL_DAMAGE = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
            Identifier.fromNamespaceAndPath("ygocraft", "no_fall_damage"), new MobEffect(MobEffectCategory.BENEFICIAL, 0xF2D27A) {});

    public static void init() {}
}
