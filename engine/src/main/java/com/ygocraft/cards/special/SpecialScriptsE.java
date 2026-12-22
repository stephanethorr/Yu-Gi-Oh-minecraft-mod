package com.ygocraft.cards.special;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext.Until;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** Promos de fin 2002 (MP1…). */
final class SpecialScriptsE {
    private SpecialScriptsE() {}

    static void register(CardScriptRegistry r) {
        // Goddess of Whim — 1 fois par tour : annoncez Pile ou Face ; juste = ATK doublée ce tour, faux = divisée par deux.
        r.register(SimpleScript.of(67959180L, EffectDefinition.builder("whim", EffectType.IGNITION).oncePerTurn()
                .resolve(ctx -> {
                    boolean right = ctx.callCoin();
                    CardInstance me = ctx.source();
                    if (!me.zone().isOnField() || !me.isFaceUp()) return;
                    int atk = ctx.effectiveAtk(me);
                    ctx.modifyStatsUntil(me, right ? atk : -(atk / 2), 0, Until.END_OF_TURN);
                }).build()));
        // Dark-Piercing Light — retourne face recto tous les monstres face verso de l'adversaire.
        r.register(SimpleScript.of(45895206L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.opponent()).monsters().stream().anyMatch(m -> !m.isFaceUp()))
                .resolve(ctx -> ctx.state().player(ctx.opponent()).monsters().stream().filter(m -> !m.isFaceUp()).toList()
                        .forEach(m -> ctx.changePosition(m, BattlePosition.FACE_UP_DEFENSE))).build()));
    }
}
