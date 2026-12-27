package com.ygocraft.cards.dt06c;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;

/** Duel Terminal 6b, lot B. */
final class Dt06cScriptsB {
    private Dt06cScriptsB() {}

    static void register(CardScriptRegistry r) {
        // Evigishki Merrowgeist
        r.register(SimpleScript.of(76372778L, EffectDefinition.builder("shuffle", EffectType.TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.DESTRUCTION_PENDING
                        && ctx.doomedVictimOf(ctx.source()) != null)
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    var victim = ctx.doomedVictimOf(ctx.source());
                    if (victim != null) ctx.shuffleDoomedIntoDeck(victim);
                }).build()));
    }
}
