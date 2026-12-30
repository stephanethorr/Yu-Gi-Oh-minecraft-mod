package com.ygocraft.cards.dpbc;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

/** Duelist Pack: Battle City, lot E. */
final class DpbcScriptsE {
    private DpbcScriptsE() {}

    static void register(CardScriptRegistry r) {
        // Juragedo
        r.register(new SimpleScript(59546797L, List.of(
                EffectDefinition.builder("jura_drop", EffectType.QUICK).fromHand().hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().phase() == Phase.BATTLE
                                && ctx.state().battleStep() == BattleStep.BATTLE && canCome(ctx))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.HAND || !canCome(ctx)) return;
                            if (ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source())))
                                ctx.gainLifePoints(ctx.controller(), 1000);
                        }).build(),
                EffectDefinition.builder("jura_boost", EffectType.QUICK).allowedInDamageStep()
                        .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp()
                                && (ctx.state().battleStep() != BattleStep.DAMAGE || ctx.damageNotYetCalculated()))
                        .cost(Cost.of(ctx -> ctx.canBeTributed(ctx.source()), ctx -> ctx.tribute(ctx.source())))
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()
                                && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0)) && ctx.target(0).isFaceUp())
                                ctx.modifyStatsUntil(ctx.target(0), 1000, 0, EffectContext.Until.END_OF_NEXT_TURN);
                        }).build())));
    }

    private static boolean canCome(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source());
    }
}
