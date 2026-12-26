package com.ygocraft.cards.redu;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.CardInstance;

/** Return of the Duelist, lot E. */
final class ReduScriptsE {
    private ReduScriptsE() {}

    static void register(CardScriptRegistry r) {
        // Three of a Kind — 3 monstres de même nom (hors Jetons) : détruit 3 cartes adverses.
        r.register(SimpleScript.of(47594192L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION)
                .destroysSpellTraps(ctx -> true).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .condition(ReduScriptsE::threeAlike)
                .target(Targeting.exactly(3, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList()))
                .build()));
    }

    private static boolean threeAlike(EffectContext ctx) {
        var mine = ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.isFaceUp() && !c.isToken()).toList();
        return mine.stream().anyMatch(a -> mine.stream().filter(b -> Filters.hasName(b, Filters.nameOf(a))).count() >= 3);
    }

}
