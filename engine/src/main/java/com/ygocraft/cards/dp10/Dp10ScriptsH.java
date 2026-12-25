package com.ygocraft.cards.dp10;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.CardInstance;

/** Duelist Pack: Yusei 3, lot H. */
final class Dp10ScriptsH {
    private Dp10ScriptsH() {}

    static void register(CardScriptRegistry r) {
        // Card of Sacrifice — Draw 2 cards, if the combined ATK of all your face-up Attack Position monsters (minimum 2) is less
        // than the ATK of your opponent's face-up monster with the lowest ATK. You cannot Summon or change Battle Position the
        // turn you activate this card.
        r.register(SimpleScript.of(88513608L, EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).drawsCards()
                .condition(Dp10ScriptsH::outmatched)
                .cost(Cost.of(ctx -> !ctx.hasSummonedThisTurn(ctx.controller())
                        && ctx.state().player(ctx.controller()).monsters().stream().noneMatch(CardInstance::positionChangedThisTurn), ctx -> {
                    int me = ctx.controller();
                    ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SUMMON, (x, c) -> true);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_CHANGE_POSITION, (x, c) -> c.controller() == me);
                }))
                .resolve(ctx -> { if (outmatched(ctx)) ctx.draw(ctx.controller(), 2); }).build()));
    }

    private static boolean outmatched(EffectContext ctx) {
        var mine = ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.isFaceUp() && c.position().isAttack()).toList();
        var weakest = ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp)
                .mapToInt(ctx::effectiveAtk).min();
        return mine.size() >= 2 && weakest.isPresent() && mine.stream().mapToInt(ctx::effectiveAtk).sum() < weakest.getAsInt()
                && ctx.state().player(ctx.controller()).deck().size() >= 2;
    }
}
