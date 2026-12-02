package com.ygocraft.engine.effect;

import java.util.List;

/** Implémentation minimale de {@link CardScript} pour les scripts déclaratifs. */
public record SimpleScript(long cardId, List<EffectDefinition> effects) implements CardScript {
    public SimpleScript { effects = List.copyOf(effects); }

    public static SimpleScript of(long cardId, EffectDefinition... effects) {
        return new SimpleScript(cardId, List.of(effects));
    }

    /** Le même script, l'effet {@code key} étant déclaré comme « effet qui Invoque Spécialement ». */
    public SimpleScript specialSummons(String key) {
        if (effects.stream().noneMatch(e -> e.key().equals(key))) throw new IllegalArgumentException(key);
        return new SimpleScript(cardId, effects.stream().map(e -> e.key().equals(key) ? e.withSpecialSummons() : e).toList());
    }
}
