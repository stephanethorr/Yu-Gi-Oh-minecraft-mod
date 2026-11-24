package com.ygocraft.engine.chain;

import com.ygocraft.engine.card.SpellSpeed;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.state.CardInstance;

import java.util.List;

/** Un maillon de chaîne : figé au moment de l'activation (coût payé, cibles choisies). */
public record ChainLink(int number, CardInstance source, EffectDefinition effect, int controller,
                        SpellSpeed speed, List<Integer> targetUids) {
    public ChainLink { targetUids = List.copyOf(targetUids); }
}
