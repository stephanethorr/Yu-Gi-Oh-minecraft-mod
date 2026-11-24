package com.ygocraft.engine.effect;

import java.util.List;

/** Implémentation minimale de {@link CardScript} pour les scripts déclaratifs. */
public record SimpleScript(long cardId, List<EffectDefinition> effects) implements CardScript {
    public SimpleScript { effects = List.copyOf(effects); }

    public static SimpleScript of(long cardId, EffectDefinition... effects) {
        return new SimpleScript(cardId, List.of(effects));
    }
}
