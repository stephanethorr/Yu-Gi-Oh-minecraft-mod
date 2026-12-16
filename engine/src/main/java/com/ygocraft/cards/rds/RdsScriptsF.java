package com.ygocraft.cards.rds;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;

import java.util.List;

import static com.ygocraft.cards.rds.RdsScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** RDS, lot F : dommages (dommages d'effet à 0, dommages après chaque Piège). */
final class RdsScriptsF {
    private RdsScriptsF() {}

    static void register(CardScriptRegistry r) {
        // Pikeru's Circle of Enchantment — Damage to you from card effects becomes 0 until the end of this turn.
        add(r, SimpleScript.of(74270067L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_TAKES_NO_EFFECT_DAMAGE, (c2, c) -> true)).build()));

        // Chain Burst — Each time a player activates a Trap Card, they take 1000 damage immediately after it resolves.
        // (Modèle : Curse of Darkness ; sa propre activation ne compte pas.)
        add(r, new SimpleScript(48276469L, List.of(EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("burst", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (!ctx.source().zone().isOnField() || !ctx.source().isFaceUp()) return;
                    if (e instanceof DuelEvent.ChainLinkAdded a) {
                        ctx.setCardCounter(ctx.source(), "trap_by_" + a.number(), ctx.isTrapCardActivation(a) && a.uid() != ctx.source().uid ? 1 + a.player() : 0);
                    } else if (e instanceof DuelEvent.ChainLinkResolved res) {
                        int by = ctx.cardCounter(ctx.source(), "trap_by_" + res.number());
                        if (by == 0) return;
                        ctx.setCardCounter(ctx.source(), "trap_by_" + res.number(), 0);
                        if (!res.fizzled()) ctx.inflictDamage(by - 1, 1000);
                    }
                }).build())));
    }
}
