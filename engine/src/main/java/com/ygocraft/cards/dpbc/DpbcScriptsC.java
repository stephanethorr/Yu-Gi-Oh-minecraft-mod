package com.ygocraft.cards.dpbc;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;

/** Duelist Pack: Battle City, lot C. */
final class DpbcScriptsC {
    private DpbcScriptsC() {}

    static void register(CardScriptRegistry r) {
        // Multiple Destruction
        r.register(SimpleScript.of(14057297L, EffectDefinition.builder("activate", CARD_ACTIVATION).hardOncePerTurn().drawsCards()
                .condition(ctx -> others(ctx, ctx.controller()).size() >= 3 && others(ctx, ctx.opponent()).size() >= 3
                        && ctx.state().player(ctx.controller()).deck().size() >= 5 && ctx.state().player(ctx.opponent()).deck().size() >= 5)
                .resolve(ctx -> {
                    int moved = 0;
                    for (int p : new int[]{ctx.controller(), ctx.opponent()}) {
                        List<CardInstance> held = others(ctx, p);
                        if (held.size() > 1) held = ctx.select(p, "ygocraft.select.order_bottom", held, held.size(), held.size());
                        for (CardInstance c : held) {
                            ctx.sendToDeckBottom(c);
                            moved++;
                        }
                    }
                    if (moved == 0) return;
                    int me = ctx.controller();
                    ctx.setLifePoints(me, Math.max(0, ctx.state().player(me).lifePoints() - 300 * moved));
                    if (ctx.state().isOver() || ctx.state().player(me).lifePoints() <= 0) return;
                    ctx.draw(me, 5);
                    ctx.draw(ctx.opponent(), 5);
                }).build()));

        // Anti-Magic Arrows
        r.register(new SimpleScript(97120394L, List.of(
                EffectDefinition.builder("silent", CONTINUOUS).restriction(RestrictionKind.NO_RESPONSE_TO_ITS_ACTIVATION, (ctx, c) -> false).build(),
                EffectDefinition.builder("activate", CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().phase() == Phase.BATTLE && ctx.state().battleStep() == BattleStep.START)
                        .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.NO_SPELL_TRAP_ACTIVATIONS, (x, c) -> true)).build())));
    }

    /** Main du joueur, sans la carte qui s'active (elle quitte la main en s'activant). */
    private static List<CardInstance> others(EffectContext ctx, int p) {
        return ctx.state().player(p).hand().stream().filter(c -> c != ctx.source()).toList();
    }
}
