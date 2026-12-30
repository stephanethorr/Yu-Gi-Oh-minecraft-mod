package com.ygocraft.cards.wsup;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** World Superstars, lot C. */
final class WsupScriptsC {
    private WsupScriptsC() {}

    static void register(CardScriptRegistry r) {
        // Humhumming the Key Djinn
        r.register(new SimpleScript(90098780L, List.of(
                EffectDefinition.builder("key_call", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != SummonType.NORMAL && s.type() != SummonType.TRIBUTE && s.type() != SummonType.FLIP)
                        .condition(ctx -> ctx.state().player(ctx.controller()).roomForMonster(0))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && djinnXyz(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                            List<CardInstance> hand = ctx.state().player(ctx.controller()).hand();
                            CardInstance djinn = ctx.state().card(t.uid);
                            if (hand.isEmpty() || djinn == null || djinn.zone() != ZoneType.MONSTER_ZONE) return;
                            ctx.select("ygocraft.select.attach_material", hand, 0, Math.min(2, hand.size()))
                                    .forEach(c -> ctx.attachMaterial(c, djinn));
                        }).build(),
                EffectDefinition.builder("key_direct", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && djinnXyz(c)
                                && ctx.directAttackSources(c) == 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int inc = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (x, c) -> c == t && c.incarnation() == inc);
                        }).build())));

        // Humpty Grumpty
        r.register(new SimpleScript(71415349L, List.of(
                EffectDefinition.builder("set", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.faceDownAllowed() && ctx.canBeTurnedFaceDown(ctx.source()))
                        .resolve(ctx -> {
                            if (up(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE);
                        }).build(),
                EffectDefinition.builder("grumpy", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FLIP)
                        .resolve(ctx -> {
                            if (up(ctx.source())) ctx.modifyStatsUntil(ctx.source(), 800, 0, EffectContext.Until.END_OF_TURN);
                        }).build())));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean djinnXyz(CardInstance c) {
        return c.data.isMonster() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.XYZ && Filters.isArchetype(c, "Djinn");
    }
}
