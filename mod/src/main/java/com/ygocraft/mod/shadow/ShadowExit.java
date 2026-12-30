package com.ygocraft.mod.shadow;

import com.ygocraft.core.shadow.ShadowRules;
import net.minecraft.server.level.ServerPlayer;

/**
 * Un moyen de sortir du Royaume des ombres. Pour en ajouter un : une classe de plus dans {@link ShadowRealm#EXITS}
 * (et, s'il peut être la seule sortie, l'ajouter à {@link ShadowRules.Settings#sends()}).
 */
public interface ShadowExit {
    boolean enabled(ShadowRules.Settings settings);

    /** Explique cette sortie au prisonnier (à l'arrivée et sur {@code /ygo shadow}). */
    void explain(ServerPlayer player, ShadowStore.Prisoner prisoner, ShadowRules.Settings settings);

    /** Une fois par seconde tant qu'il est prisonnier ({@code prisoner.seconds()} déjà à jour). */
    default void tick(ServerPlayer player, ShadowStore.Prisoner prisoner, ShadowRules.Settings settings) {}
}
