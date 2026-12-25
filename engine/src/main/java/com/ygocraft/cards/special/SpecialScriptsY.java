package com.ygocraft.cards.special;

import com.ygocraft.cards.crv.CrvScriptsE;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import static com.ygocraft.cards.special.SpecialScriptsJ.rule;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Novembre 2006 : Champion Pack Game One, Ultimate Edition 2. */
final class SpecialScriptsY {
    private SpecialScriptsY() {}

    private static final String ATTACKED = "attacked";

    static void register(CardScriptRegistry r) {
        // Satellite Cannon — pas détruit au combat par un monstre de Niveau 7 ou moins ; +1000 ATK à chacune de vos
        // End Phases (charges affichées en compteurs) ; perdues après le calcul des dommages quand il attaque.
        r.register(SimpleScript.of(50400231L,
                rule("sturdy", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> {
                    if (c != ctx.source()) return false;
                    CardInstance other = ctx.attacker() == c ? ctx.attackTarget() : ctx.attackTarget() == c ? ctx.attacker() : null;
                    return other != null && other.zone() == ZoneType.MONSTER_ZONE && ctx.levelAtMost(other, 7);
                }),
                EffectDefinition.builder("charge", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && faceUp(ctx.source())
                                && ctx.state().turnPlayer() == ctx.controller())
                        .resolve(ctx -> {
                            if (faceUp(ctx.source()))
                                ctx.setCardCounter(ctx.source(), CrvScriptsE.COUNTER, charges(ctx) + 1);
                        }).build(),
                EffectDefinition.builder("power", CONTINUOUS).scalingAura(Filters.self(), ctx -> 1000 * charges(ctx), ctx -> 0).build(),
                EffectDefinition.builder("discharge", CONTINUOUS).onEvent((ctx, e) -> {
                    CardInstance me = ctx.source();
                    if (e instanceof DuelEvent.AttackDeclared a) ctx.setCardCounter(me, ATTACKED, a.attackerUid() == me.uid ? 1 : 0);
                    boolean fired = e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.AFTER_CALCULATION
                            && ctx.cardCounter(me, ATTACKED) == 1;
                    boolean hidden = e instanceof DuelEvent.PositionChanged pc && pc.uid() == me.uid && !me.isFaceUp();
                    if (fired || hidden) {
                        ctx.setCardCounter(me, ATTACKED, 0);
                        ctx.setCardCounter(me, CrvScriptsE.COUNTER, 0);
                    }
                }).build()));

        // Dragon Master Knight — Fusion seulement ; +500 ATK par autre monstre Dragon que vous contrôlez.
        r.register(SimpleScript.of(62873545L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                EffectDefinition.builder("dragons", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 500 * (int) ctx.state().player(ctx.controller()).monsters().stream()
                                .filter(m -> m != ctx.source() && m.isFaceUp() && ctx.race(m) == MonsterRace.DRAGON).count(),
                        ctx -> 0).build()));
    }

    private static boolean faceUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static int charges(EffectContext ctx) { return ctx.cardCounter(ctx.source(), CrvScriptsE.COUNTER); }
}
