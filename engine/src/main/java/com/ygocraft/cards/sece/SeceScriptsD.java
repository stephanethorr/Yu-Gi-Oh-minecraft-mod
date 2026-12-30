package com.ygocraft.cards.sece;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/** Secrets of Eternity, lot D : « Infernoid », « Yosenju », Pendulum Shift, Double Trap Hole. */
public final class SeceScriptsD {
    private SeceScriptsD() {}

    private static final String ATTACKED = "infernoid_attacked", DOUBLE = "double_trap_", AGAIN = "attondel_again";

    static boolean yosenju(CardInstance c) { return Filters.isArchetype(c, "Yosenju"); }

    private static boolean infernoid(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Infernoid"); }

    private static boolean onFieldUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, Filters.self()).build();
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) {
        r.register(new SimpleScript(id, List.of(effects)));
    }

    /** Somme des Niveaux et Rangs des Monstres à Effet que ce joueur contrôle. */
    private static int effectLevels(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> c.isFaceUp() && ctx.isEffectMonster(c))
                .mapToInt(c -> ctx.level(c) + Math.max(0, c.data.monster().rank())).sum();
    }

    /** « Cannot be Normal Summoned/Set. Must be Special Summoned … by banishing N "Infernoid" monster(s) … » + l'effet de bannissement. */
    public static List<EffectDefinition> nomi(int count, boolean oppTurnOnly, EffectDefinition... more) {
        CardFilter material = (ctx, c) -> c != ctx.source() && infernoid(c);
        List<EffectDefinition> out = new ArrayList<>();
        out.add(on("procedure", EffectType.CONTINUOUS).cannotNormalSummon().banishingProcedure(count, material).build());
        out.add(rule("from_hand", RestrictionKind.PROCEDURE_BANISHES_HAND_OR_GRAVEYARD));
        if (count > 1) out.add(rule("from_gy", RestrictionKind.PROCEDURE_ALSO_FROM_GRAVEYARD));
        out.add(rule("only_this_way", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY));
        out.add(on("levels", EffectType.CONTINUOUS).restriction(RestrictionKind.SUMMON_REQUIRES, (ctx, c) -> effectLevels(ctx) <= 8).build());
        out.addAll(List.of(more));
        out.add(banishEffect(oppTurnOnly));
        return out;
    }

    /** « You can Tribute 1 monster, then target 1 card in your opponent's GY; banish it. » */
    private static EffectDefinition banishEffect(boolean oppTurnOnly) {
        return on("inf_exile", EffectType.QUICK).oncePerTurn()
                .condition(ctx -> onFieldUp(ctx.source()) && (!oppTurnOnly || ctx.state().turnPlayer() == ctx.opponent())
                        && ctx.canBanishFromGraveyard())
                .cost(tributeOne())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard()) ctx.banish(t);
                }).build();
    }

    private static Cost tributeOne() {
        return Cost.choose("ygocraft.select.tribute_cost", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                .filter(ctx::canBeTributed).toList(), 1, (ctx, chosen) -> chosen.forEach(ctx::tribute));
    }

    /** « You can target 1 … ; … . This card cannot attack the turn you activate this effect. » */
    private static EffectDefinition strike(String key, CardFilter filter, boolean spellTraps) {
        var b = on(key, EffectType.IGNITION).oncePerTurn().destroysTargets()
                .condition(ctx -> onFieldUp(ctx.source()))
                .cost(Cost.of(ctx -> ctx.source().attacksThisTurn() == 0, ctx -> {
                    CardInstance me = ctx.source();
                    int life = me.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c == me && c.incarnation() == life);
                }))
                .target(Targeting.exactly(1, filter))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); });
        if (spellTraps) b.destroysSpellTraps(ctx -> true); else b.threatensMonsters(MonsterThreat.TARGETED_MONSTER);
        return b.build();
    }

    static void register(CardScriptRegistry r) {
        // Infernoid Antra
        r.register(new SimpleScript(26034577L, nomi(1, true,
                on("inf_bounce", EffectType.IGNITION).oncePerTurn().condition(ctx -> onFieldUp(ctx.source()))
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.zone().isOnField() && t.isFaceUp()) ctx.returnToHand(t);
                        }).build())));
        // Infernoid Harmadik / Patrulea
        r.register(new SimpleScript(52038272L, nomi(1, true,
                strike("inf_smite", (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE, false))));
        r.register(new SimpleScript(89423971L, nomi(1, true,
                strike("inf_shatter", Filters.spellTrapOnField(), true))));
        // Infernoid Piaty : dommages de combat en attaquant un monstre → 1 carte au hasard de la main adverse au Cimetière.
        r.register(new SimpleScript(25811989L, nomi(2, false,
                on("inf_pluck", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.player() == ctx.opponent()
                                && d.sourceUid() == ctx.source().uid && ctx.attacker() == ctx.source() && ctx.attackTarget() != null
                                && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                            if (!hand.isEmpty()) ctx.sendToGraveyard(hand.get(ctx.randomIndex(hand.size())));
                        }).build())));
        // Infernoid Seitsemas : a attaqué un monstre → à la fin de la Battle Phase, bannit 1 carte du Terrain (sans cibler).
        r.register(new SimpleScript(51316684L, nomi(2, false,
                on("mark", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && ctx.attacker() == ctx.source()
                            && ctx.attackTarget() != null && ctx.attackTarget().controller() == ctx.opponent())
                        ctx.setCardCounter(ctx.source(), ATTACKED, ctx.state().turnNumber());
                }).build(),
                on("inf_devour", EffectType.TRIGGER).optional().oncePerTurn().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END
                                && onFieldUp(ctx.source()) && ctx.cardCounter(ctx.source(), ATTACKED) == ctx.state().turnNumber())
                        .resolve(ctx -> {
                            List<CardInstance> all = ctx.state().allCards().stream().filter(c -> c.zone().isOnField()).toList();
                            if (!all.isEmpty()) ctx.banish(ctx.select("ygocraft.select.banish_field", all, 1, 1).getFirst());
                        }).build())));
        // Infernoid Attondel : détruit un monstre au combat (envoyé au Cimetière) → seconde attaque.
        r.register(new SimpleScript(88301393L, nomi(2, false,
                on("inf_again", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && onFieldUp(ctx.source())
                                && ctx.attacker() == ctx.source() && ctx.cardCounter(ctx.source(), AGAIN) != ctx.state().turnNumber()
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()
                                        && c.owner == ctx.opponent() && c.zone() == ZoneType.GRAVEYARD))
                        .resolve(ctx -> {
                            if (!onFieldUp(ctx.source())) return;
                            ctx.setCardCounter(ctx.source(), AGAIN, ctx.state().turnNumber());
                            ctx.attackAgainInARow(ctx.source());
                        }).build())));
        // Infernoid Onuncu
        r.register(new SimpleScript(14799437L, nomi3()));

        // Yosenju Magat
        add(r, 49249907L,
                on("yos_call", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE)
                                && ctx.state().player(ctx.controller()).freeMonsterZone() >= 0 && !magatPool(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> pool = magatPool(ctx);
                            if (pool.isEmpty() || ctx.state().player(ctx.controller()).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", pool, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                returnAtEndPhase(false));
        // Yosenju Tsujik
        add(r, 25244515L,
                on("yos_blade_hand", EffectType.QUICK).fromHand().allowedInDamageStep().hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.damageNotYetCalculated() && fighter(ctx) != null)
                        .cost(Cost.sending(Cost.of(ctx -> !ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS), ctx -> {
                            ctx.setCostValue(fighter(ctx).uid);
                            ctx.discard(ctx.source());
                        })))
                        .resolve(ctx -> {
                            CardInstance m = ctx.state().card(ctx.costValue());
                            if (m != null && onFieldUp(m) && m.controller() == ctx.controller())
                                ctx.modifyStatsUntil(m, 1000, 0, EffectContext.Until.END_OF_TURN);
                        }).build(),
                on("yos_blade_field", EffectType.IGNITION).hardOncePerTurn().condition(ctx -> onFieldUp(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> onFieldUp(c) && yosenju(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStatsUntil(t, 1000, 0, EffectContext.Until.END_OF_TURN);
                        }).build(),
                returnAtEndPhase(true));

        // Pendulum Shift : l'Échelle est déclarée à l'activation (jamais l'actuelle).
        add(r, 69982329L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> ctx.state().player(c.controller()).pendulumScales().contains(c)))
                .cost(Cost.declaringEncoded("ygocraft.select.declare_scale",
                        ctx -> scales(ctx).stream().map(n -> "ygocraft.option.number_" + n).toList(),
                        (ctx, i) -> scales(ctx).get(i)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.state().player(t.controller()).pendulumScales().contains(t))
                        ctx.setPendulumScaleThisTurn(t, ctx.costValue(), false);
                }).build());
        // Double Trap Hole : ne cible pas ; les monstres sont marqués à l'activation.
        add(r, 51976476L, on("activate", EffectType.CARD_ACTIVATION).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .condition(ctx -> !defenders(ctx).isEmpty())
                .cost(Cost.of(ctx -> true, ctx -> defenders(ctx).forEach(m -> ctx.setCardCounter(m, DOUBLE + ctx.source().uid, 1))))
                .resolve(ctx -> ctx.state().player(ctx.opponent()).monsters().stream()
                        .filter(m -> ctx.cardCounter(m, DOUBLE + ctx.source().uid) == 1 && !m.position().isAttack())
                        .toList().forEach(ctx::banish)).build());
    }

    private static List<EffectDefinition> nomi3() {
        List<EffectDefinition> out = nomi(3, false,
                on("inf_purge", EffectType.TRIGGER).optional().canMissTiming().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && !others(ctx).isEmpty())
                        .resolve(ctx -> ctx.destroyAll(others(ctx))).build(),
                on("inf_negate", EffectType.QUICK).oncePerTurn().allowedInDamageStep().destroysSpellTraps(ctx -> false)
                        .condition(ctx -> onFieldUp(ctx.source()) && spellTrap(ctx))
                        .cost(tributeOne())
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link == null || !ctx.negateActivationOnly(link)) return;
                            CardInstance c = link.source();
                            if (ctx.state().card(c.uid) == c && (c.zone().isOnField() || c.zone() == ZoneType.GRAVEYARD
                                    && link.effect().key().startsWith("grave_"))) ctx.banish(c);
                        }).build());
        out.removeIf(d -> d.key().equals("inf_exile"));      // Onuncu n'a pas l'effet de bannissement du Cimetière
        return out;
    }

    private static List<CardInstance> others(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(c -> c != ctx.source()).toList();
    }

    private static boolean spellTrap(EffectContext ctx) {
        var l = ctx.respondingTo();
        if (l == null || l.source() == ctx.source()) return false;
        CardInstance s = l.source();
        return s.data.isSpell() || s.data.isTrap() || l.effect().key().startsWith(DuelEngine.PEND)
                || l.effect().key().equals(DuelEngine.SCALE_KEY);
    }

    private static List<CardInstance> magatPool(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster() && yosenju(c)
                && !Filters.hasName(c, "Yosenju Magat") && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** « During the End Phase, if this card was Normal / Special Summoned this turn: Return it to the hand. » */
    static EffectDefinition returnAtEndPhase(boolean normal) {
        return on("yos_home", EffectType.TRIGGER).oncePerTurn()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.step() == null && p.timing() == null
                        && summonedThatWay(ctx, normal))
                .resolve(ctx -> { if (ctx.source().zone() == ZoneType.MONSTER_ZONE && ctx.source().isFaceUp()) ctx.returnToHand(ctx.source()); })
                .build();
    }

    private static boolean summonedThatWay(EffectContext ctx, boolean normal) {
        if (!onFieldUp(ctx.source())) return false;
        SummonType t = ctx.summonTypeThisTurn(ctx.source());
        boolean asNormal = t == SummonType.NORMAL || t == SummonType.TRIBUTE;
        return t != null && (normal ? asNormal : !asNormal && t != SummonType.FLIP && t != SummonType.SET);
    }

    /** Le « Yosenju » à vous qui combat un monstre adverse, sinon null. */
    private static CardInstance fighter(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        if (a == null || t == null) return null;
        CardInstance mine = a.controller() == ctx.controller() ? a : t, other = mine == a ? t : a;
        return mine.controller() == ctx.controller() && other.controller() != ctx.controller() && onFieldUp(mine) && yosenju(mine) ? mine : null;
    }

    private static List<Integer> scales(EffectContext ctx) {
        if (ctx.targets().isEmpty()) return List.of();
        int now = ctx.pendulumScale(ctx.targets().getFirst());
        return IntStream.rangeClosed(1, 10).filter(n -> n != now).boxed().toList();
    }

    /** Monstres que l'adversaire vient d'Invoquer Spécialement en position de Défense (et qui y sont encore). */
    private static List<CardInstance> defenders(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (DuelEvent e : ctx.recentEvents()) {
            if (!(e instanceof DuelEvent.Summoned s) || s.player() != ctx.opponent() || s.type() == SummonType.NORMAL
                    || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP || s.type() == SummonType.SET) continue;
            CardInstance c = ctx.state().card(s.uid());
            if (c != null && c.zone() == ZoneType.MONSTER_ZONE && !c.position().isAttack() && !out.contains(c)) out.add(c);
        }
        return out;
    }
}
