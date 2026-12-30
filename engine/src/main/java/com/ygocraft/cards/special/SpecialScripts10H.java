package com.ygocraft.cards.special;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

/** Produits spéciaux et booster Duel Terminal de janvier à mai 2010, lot H. */
final class SpecialScripts10H {
    private SpecialScripts10H() {}

    static void register(CardScriptRegistry r) {
        // Scrubbed Raid
        r.register(SimpleScript.of(79205581L,
                EffectDefinition.builder("activate", EffectType.CARD_ACTIVATION).build(),
                EffectDefinition.builder("raid", EffectType.QUICK)
                        .condition(ctx -> faceUp(ctx.source()) && ctx.state().phase() == Phase.BATTLE)
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_field", ctx -> ctx.state().allCards().stream()
                                .filter(c -> c != ctx.source() && c.controller() == ctx.controller() && c.zone().isOnField()).toList(), 1,
                                (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                        .resolve(EffectContext::endBattlePhase).build()));

        // Transforming Sphere
        r.register(SimpleScript.of(66094973L,
                EffectDefinition.builder("absorb", EffectType.IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER).makesDiscard()
                        .condition(ctx -> equipped(ctx) == null && !ctx.state().player(ctx.controller()).hand().isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                                && c.position() == BattlePosition.FACE_UP_DEFENSE))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            List<CardInstance> hand = ctx.state().player(ctx.controller()).hand();
                            if (!ctx.isStillValidTarget(t) || !faceUp(ctx.source()) || hand.isEmpty() || equipped(ctx) != null) return;
                            ctx.discard(ctx.select("ygocraft.select.discard_cost", hand, 1, 1).getFirst());
                            ctx.equipMonster(t, ctx.source());
                        }).build(),
                EffectDefinition.builder("form", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> equipped(ctx) == null ? 0 : equipped(ctx).data.monster().atk(), ctx -> 0).build(),
                EffectDefinition.builder("rest", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END
                                && faceUp(ctx.source()) && ctx.source().attacksThisTurn() > 0)
                        .resolve(ctx -> { if (faceUp(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE); })
                        .build(),
                EffectDefinition.builder("release", EffectType.TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && faceUp(ctx.source())
                                && equipped(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance m = equipped(ctx);
                            if (m != null && ctx.state().player(ctx.opponent()).freeMonsterZone() >= 0)
                                ctx.specialSummon(m, ctx.opponent(), BattlePosition.FACE_UP_DEFENSE);
                        }).build()));
    }

    private static boolean faceUp(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }

    /** Monstre équipé à Transforming Sphere par son effet (en Zone Magie/Piège), ou null. */
    private static CardInstance equipped(EffectContext ctx) {
        for (CardInstance c : ctx.state().player(ctx.controller()).spellTraps())
            if (c.data.isMonster() && c.equippedToUid() != null && c.equippedToUid() == ctx.source().uid) return c;
        return null;
    }
}
