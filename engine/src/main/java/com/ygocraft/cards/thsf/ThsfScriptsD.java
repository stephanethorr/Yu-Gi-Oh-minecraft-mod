package com.ygocraft.cards.thsf;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.stream.Stream;

/** The Secret Forces, lot D : les « Yosenju ». */
final class ThsfScriptsD {
    private ThsfScriptsD() {}

    private static final String COUNTER = DuelEngine.SHOWN_COUNTER + "counter";
    private static final String KAMA1 = "Yosenju Kama 1", KAMA2 = "Yosenju Kama 2", KAMA3 = "Yosenju Kama 3";

    private static boolean yosenju(CardInstance c) { return Filters.isArchetype(c, "Yosenju"); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean myYosenju(EffectContext ctx, CardInstance c) { return up(c) && c.controller() == ctx.controller() && yosenju(c); }

    private static boolean inPendulum(EffectContext ctx, CardInstance c) {
        return ctx.state().player(c.controller()).pendulumScales().contains(c);
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) {
        r.register(new SimpleScript(id, List.of(effects)));
    }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e, boolean normalOnly) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE
                || !normalOnly && s.type() != SummonType.FLIP && s.type() != SummonType.SET);
    }

    /** « During the End Phase, if this card was Normal / Special Summoned this turn: Return it to the hand. » */
    private static EffectDefinition returnAtEndPhase(boolean normal) {
        return on("yos_home", EffectType.TRIGGER).oncePerTurn()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PhaseChanged p) || p.phase() != Phase.END || p.step() != null || p.timing() != null
                            || !up(ctx.source())) return false;
                    SummonType t = ctx.summonTypeThisTurn(ctx.source());
                    boolean asNormal = t == SummonType.NORMAL || t == SummonType.TRIBUTE;
                    return t != null && (normal ? asNormal : !asNormal && t != SummonType.FLIP && t != SummonType.SET);
                })
                .resolve(ctx -> { if (up(ctx.source())) ctx.returnToHand(ctx.source()); }).build();
    }

    /** « If this card is Normal Summoned, you can: Immediately after this effect resolves, Normal Summon 1 "Yosenju" monster… » */
    private static EffectDefinition chain(String self) {
        return on("yos_follow", EffectType.TRIGGER).optional()
                .when((ctx, e) -> summonedSelf(ctx, e, true) && !summonable(ctx, self).isEmpty())
                .resolve(ctx -> ctx.normalSummonNow(c -> yosenju(c) && !Filters.hasName(c, self), false)).build();
    }

    private static List<CardInstance> summonable(EffectContext ctx, String self) {
        return ctx.normalSummonableNow().stream().filter(c -> yosenju(c) && !Filters.hasName(c, self)).toList();
    }

    /** « If this card is Normal Summoned: Change it to Defense Position. » (obligatoire) */
    private static EffectDefinition defendOnSummon() {
        return on("yos_brace", EffectType.TRIGGER)
                .when((ctx, e) -> summonedSelf(ctx, e, true) && ctx.source().position().isAttack())
                .resolve(ctx -> {
                    if (up(ctx.source()) && ctx.source().position().isAttack())
                        ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE);
                }).build();
    }

    static void register(CardScriptRegistry r) {
        // Mayosenju Daibak
        add(r, 93368494L,
                on("pend_mayo_rally", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && ctx.state().card(a.attackerUid()) != null
                                && myYosenju(ctx, ctx.state().card(a.attackerUid())))
                        .resolve(ctx -> {
                            CardInstance a = ctx.attacker();
                            if (inPendulum(ctx, ctx.source()) && a != null && myYosenju(ctx, a))
                                ctx.modifyStatsUntil(a, 300, 0, EffectContext.Until.END_OF_BATTLE_PHASE);
                        }).build(),
                on("pendulum_only", EffectType.CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_BY_PENDULUM, Filters.self()).build(),
                on("unstoppable", EffectType.CONTINUOUS).restriction(RestrictionKind.PENDULUM_SUMMON_CANNOT_BE_NEGATED, Filters.self()).build(),
                on("mayo_gale", EffectType.TRIGGER).optional().allowedInDamageStep().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> summonedSelf(ctx, e, false))
                        .target(new Targeting(1, 2, (ctx, c) -> c.zone().isOnField(), null))
                        .resolve(ctx -> ctx.targets().stream().filter(t -> ctx.isStillValidTarget(t) && t.zone().isOnField())
                                .toList().forEach(ctx::returnToHand)).build(),
                returnAtEndPhase(false));
        // Yosenju Misak
        add(r, 39853199L,
                on("yos_cleave", EffectType.TRIGGER).optional().allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && victim(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance v = victim(ctx);
                            if (v != null) ctx.destroy(v);
                        }).build(),
                on("yos_strike", EffectType.TRIGGER).optional().destroysTargets().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.PENDULUM)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build(),
                returnAtEndPhase(false));
        // Yosenju Kama 1
        add(r, 65247798L, chain(KAMA1),
                on("yos_gust", EffectType.IGNITION).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && !ctx.usedWhileFaceUp("yos_gust")
                                && ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> c != ctx.source() && myYosenju(ctx, c)))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.markUsedWhileFaceUp("yos_gust")))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.zone().isOnField() && t.isFaceUp()) ctx.returnToHand(t);
                        }).build(),
                returnAtEndPhase(true));
        // Yosenju Kama 2 : attaque directe, dommages divisés par 2 si c'est grâce à cet effet.
        add(r, 92246806L, chain(KAMA2),
                on("leap", EffectType.CONTINUOUS).restriction(RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()).build(),
                on("half", EffectType.CONTINUOUS).restriction(RestrictionKind.HALVE_BATTLE_DAMAGE_DEALT,
                        (ctx, c) -> c == ctx.source() && ctx.attackTarget() == null
                                && !ctx.state().player(1 - c.controller()).monsters().isEmpty() && ctx.directAttackSources(c) < 2).build(),
                returnAtEndPhase(true));
        // Yosenju Kama 3
        add(r, 28630501L, chain(KAMA3),
                on("yos_scout", EffectType.TRIGGER).optional().canMissTiming().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.BattleDamage d) || d.player() != ctx.opponent() || d.sourceUid() == ctx.source().uid
                                    || !up(ctx.source())) return false;
                            CardInstance by = ctx.state().card(d.sourceUid());
                            return by != null && by.controller() == ctx.controller() && yosenju(by) && !kamaPool(ctx).isEmpty();
                        })
                        .resolve(ctx -> search(ctx, kamaPool(ctx))).build(),
                returnAtEndPhase(true));
        // Yosenju Shinchu L
        add(r, 65025250L,
                on("pend_stand_in", EffectType.CONTINUOUS).restriction(RestrictionKind.OPTIONAL_DESTROYED_INSTEAD,
                        (ctx, c) -> myYosenju(ctx, c) && inPendulum(ctx, ctx.source())).build(),
                defendOnSummon(),
                on("veil", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT,
                        (ctx, c) -> c != ctx.source() && up(ctx.source()) && myYosenju(ctx, c)).build());
        // Yosenju Shinchu R
        add(r, 91420254L,
                on("pend_yos_surge", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.pendulumScale(ctx.source()) != 11 && inPendulum(ctx, ctx.source())
                                && ctx.state().player(ctx.controller()).pendulumScales().stream().anyMatch(c -> c != ctx.source() && yosenju(c)))
                        .resolve(ctx -> {
                            if (inPendulum(ctx, ctx.source())) ctx.setPendulumScaleThisTurn(ctx.source(), 11, true);
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (c2, c) -> !yosenju(c));
                        }).build(),
                defendOnSummon(),
                on("screen", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACK_TARGET,
                        (ctx, c) -> c != ctx.source() && up(ctx.source()) && myYosenju(ctx, c)).build());
        // Yosen Training Grounds
        add(r, 27918963L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("gather", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.batch((ctx, events) -> {
                    if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || !ctx.source().isFaceUp()) return;
                    boolean came = events.stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.type() != SummonType.FLIP
                            && s.type() != SummonType.SET && ctx.state().card(s.uid()) != null && up(ctx.state().card(s.uid()))
                            && yosenju(ctx.state().card(s.uid())));
                    if (came) ctx.setCardCounter(ctx.source(), COUNTER, ctx.cardCounter(ctx.source(), COUNTER) + 1);
                })).build(),
                grounds("grounds#blade", 1)
                        .condition(ctx -> ctx.source().isFaceUp() && !army(ctx).isEmpty())
                        .resolve(ctx -> army(ctx).forEach(c -> ctx.modifyStatsUntil(c, 300, 0, EffectContext.Until.END_OF_TURN))).build(),
                grounds("grounds#call", 3)
                        .condition(ctx -> ctx.source().isFaceUp() && !cards(ctx).isEmpty())
                        .resolve(ctx -> search(ctx, cards(ctx))).build());
        // Yosenjus' Secret Move
        add(r, 54903668L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep().destroysSpellTraps(ctx -> true)
                .threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                .condition(ctx -> {
                    var l = ctx.respondingTo();
                    if (l == null) return false;
                    boolean monster = l.source().data.isMonster() && !l.effect().key().startsWith(DuelEngine.PEND)
                            && !l.effect().key().equals(DuelEngine.SCALE_KEY);
                    var me = ctx.state().player(ctx.controller());
                    return (monster || l.effect().type() == EffectType.CARD_ACTIVATION)
                            && Stream.concat(me.monsters().stream(), me.spellTraps().stream()).anyMatch(c -> c.isFaceUp() && yosenju(c))
                            && me.monsters().stream().allMatch(c -> !c.isFaceUp() || yosenju(c));
                })
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }).build());
    }

    /** « You can remove any number of Yosen Counters » : 1 ou 3 ; une fois par tour pour les deux. */
    private static EffectDefinition.Builder grounds(String key, int n) {
        return on(key, EffectType.IGNITION).hardOncePerTurn()
                .cost(Cost.of(ctx -> ctx.cardCounter(ctx.source(), COUNTER) >= n,
                        ctx -> ctx.setCardCounter(ctx.source(), COUNTER, ctx.cardCounter(ctx.source(), COUNTER) - n)));
    }

    private static List<CardInstance> army(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(c -> myYosenju(ctx, c)).toList();
    }

    private static List<CardInstance> cards(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return Stream.concat(me.deck().stream(), me.graveyard().stream()).filter(ThsfScriptsD::yosenju).toList();
    }

    private static List<CardInstance> kamaPool(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> yosenju(c) && !Filters.hasName(c, KAMA3)).toList();
    }

    private static void search(EffectContext ctx, List<CardInstance> pool) {
        if (pool.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.add_to_hand", pool, 1, 1).getFirst();
        boolean fromDeck = c.zone() == ZoneType.DECK;
        ctx.returnToHand(c);
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
    }

    /** Monstre face recto non VENT que la source est en train de combattre, sinon null. */
    private static CardInstance victim(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget(), me = ctx.source();
        if (a == null || t == null || a != me && t != me) return null;
        CardInstance other = a == me ? t : a;
        return up(other) && !ctx.hasAttribute(other, Attribute.WIND) ? other : null;
    }
}
