package com.ygocraft.engine.effect;

import java.util.List;

/**
 * Comportement d'une carte, lié à ses données par {@link #cardId()} (passcode).
 * Les Monstres Normaux n'ont pas besoin de script.
 */
public interface CardScript {
    long cardId();

    List<EffectDefinition> effects();

    default EffectDefinition effect(String key) {
        for (EffectDefinition e : effects()) if (e.key().equals(key)) return e;
        return null;
    }
}
