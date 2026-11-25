package com.ygocraft.engine.chain;

import com.ygocraft.engine.card.SpellSpeed;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.state.CardInstance;

import java.util.List;

/**
 * Un maillon de chaîne : figé au moment de l'activation (coût payé, cibles choisies).
 * {@code targetIncarnations[i]} = incarnation de la cible {@code i} à l'activation (vide = non vérifié).
 */
public record ChainLink(int number, CardInstance source, EffectDefinition effect, int controller,
                        SpellSpeed speed, List<Integer> targetUids, List<Integer> targetIncarnations) {
    public ChainLink {
        targetUids = List.copyOf(targetUids);
        targetIncarnations = List.copyOf(targetIncarnations);
    }

    public ChainLink(int number, CardInstance source, EffectDefinition effect, int controller, SpellSpeed speed, List<Integer> targetUids) {
        this(number, source, effect, controller, speed, targetUids, List.of());
    }
}
