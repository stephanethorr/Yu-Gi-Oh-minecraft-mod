package com.ygocraft.cards.tlm;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.tlm.TlmScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** TLM, lot I : positions face verso et bannissement (Shifting Shadows, Mid Shield Gardna, D.D. Survivor). */
final class TlmScriptsI {
    private TlmScriptsI() {}

    private static long faceDownDefenders(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.position() == BattlePosition.FACE_DOWN_DEFENSE).count();
    }

    static void register(CardScriptRegistry r) {
        // Shifting Shadows — Once per turn, by paying 300 Life Points, rearrange the face-down Defense Position monsters in your
        // Main Monster Zones, then return them in face-down Defense Position.
        add(r, new SimpleScript(59237154L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("shift", EffectType.IGNITION).oncePerTurn().cost(EffectParts.Cost.payLp(300))
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && faceDownDefenders(ctx) >= 2)
                        .resolve(ctx -> ctx.shuffleFaceDownMonsters(ctx.controller())).build())));

        // Mid Shield Gardna — Once per turn, you can flip this card into face-down Defense Position. Negate the activation of any
        // Spell Card that targets this 1 face-down monster. At that time, flip this card into face-up Defense Position.
        // shortcut: annulée quand la Magie se résout (EDOPro : dès son activation) ; même résultat sauf si Gardna change entre-temps.
        add(r, new SimpleScript(75487237L, List.of(TlmScriptsA.hide(),
                EffectDefinition.builder("shield", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.FACE_DOWN_NEGATES_TARGETING_SPELL, Filters.self()).build())));

        // D.D. Survivor — During the End Phase, if this card was banished while face-up, on your side of the field, this turn:
        // Special Summon this banished card. This effect can only activate once per turn.
        // Pas de zone libre : envoyée au Cimetière (EDOPro).
        add(r, SimpleScript.of(48092532L, EffectDefinition.builder("survivor", EffectType.TRIGGER).specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.BANISHED
                        && m.from() == ZoneType.MONSTER_ZONE && ctx.source().zone() == ZoneType.BANISHED && ctx.source().isFaceUp()
                        && ctx.wasFaceUpWhenItLeftTheField(ctx.source()) && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner)
                .resolve(ctx -> ctx.atEndPhase(end -> {
                    CardInstance me = ctx.source();
                    if (me.zone() != ZoneType.BANISHED || end.usedThisTurn("survivor")) return;
                    end.markUsedThisTurn("survivor");
                    if (end.state().player(me.owner).freeMonsterZone() < 0) end.sendToGraveyard(me);
                    else if (end.canBeSpecialSummoned(me)) end.specialSummon(me, me.owner, BattlePosition.FACE_UP_ATTACK);
                })).build()));
    }
}
