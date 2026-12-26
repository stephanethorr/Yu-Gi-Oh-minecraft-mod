package com.ygocraft.cards.dt06c;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;

/** Duel Terminal 6b, lot B. */
final class Dt06cScriptsB {
    private Dt06cScriptsB() {}

    static void register(CardScriptRegistry r) {
        // Evigishki Merrowgeist — the engine asks which Material to detach before the victim leaves the field
        r.register(SimpleScript.of(76372778L, EffectDefinition.builder("shuffle", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.MAY_DETACH_TO_SHUFFLE_BATTLE_VICTIM, (ctx, c) -> c == ctx.source()).build()));
    }
}
