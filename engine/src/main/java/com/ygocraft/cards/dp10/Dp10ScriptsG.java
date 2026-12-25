package com.ygocraft.cards.dp10;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Duelist Pack: Yusei 3, lot G. */
final class Dp10ScriptsG {
    private Dp10ScriptsG() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean synchro(CardInstance c) { return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.SYNCHRO; }

    static void register(CardScriptRegistry r) {
        // Bri Synchron — used as Synchro Material: the Synchro gains 600 ATK and its effects are negated this turn.
        card(r, 52840598L, on("bri", TRIGGER)
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO || ctx.source().zone() != ZoneType.GRAVEYARD) return false;
                    CardInstance m = ctx.state().card(s.uid());
                    if (m == null || !ctx.synchroMaterialsInGraveyard(m).contains(ctx.source())) return false;
                    return true;
                })
                .resolve(ctx -> {
                    for (var e : ctx.triggerEvents()) {
                        if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO) continue;
                        CardInstance m = ctx.state().card(s.uid());
                        if (m == null || !up(m)) continue;
                        int uid = m.uid, incarnation = m.incarnation();
                        ctx.modifyStatsUntil(m, 600, 0, EffectContext.Until.END_OF_TURN);
                        ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c.uid == uid && c.incarnation() == incarnation);
                    }
                }));

        // Synchro Gift
        CardFilter mine = (ctx, c) -> up(c) && c.controller() == ctx.controller();
        card(r, 52128900L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .target(Targeting.oneEach(mine.and((ctx, c) -> synchro(c)), mine.and((ctx, c) -> !synchro(c))))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    CardInstance s = synchro(a) ? a : b, other = s == a ? b : a;
                    if (!ctx.isStillValidTarget(s) || !up(s) || !ctx.isStillValidTarget(other) || !up(other)) return;
                    int atk = ctx.originalAtk(s);
                    ctx.setFinalAtkThisTurn(s, 0);
                    ctx.modifyStatsUntil(other, atk, 0, EffectContext.Until.END_OF_TURN);
                }));

        // Synchro Material
        card(r, 14507213L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().turnPlayer() != ctx.controller() || ctx.state().phase() == Phase.MAIN1)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.state().turnPlayer() == ctx.controller()) ctx.noBattlePhaseThisTurn();
                    if (ctx.isStillValidTarget(t) && up(t)) ctx.lendSynchroMaterial(t);
                }));

        // Boost Warrior
        card(r, 80457744L,
                on("procedure", CONTINUOUS).handSpecialSummon((ctx, mats) -> mats.isEmpty()
                        && ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> c.isFaceUp() && c.data.monster().isTuner())),
                on("defense", CONTINUOUS).restriction(RestrictionKind.PROCEDURE_IN_DEFENSE, Filters.self()),
                on("boost", CONTINUOUS).scalingAura((ctx, c) -> up(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.WARRIOR,
                        ctx -> 300, ctx -> 0));
    }
}
