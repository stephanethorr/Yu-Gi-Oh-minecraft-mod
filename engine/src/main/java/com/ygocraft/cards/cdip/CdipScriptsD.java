package com.ygocraft.cards.cdip;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.ygocraft.cards.cdip.CdipScripts.*;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

import static com.ygocraft.engine.effect.EffectContext.A_COUNTER;

/** CDIP, lot D : colonnes et déplacements, compteurs, Fusion / Rituel express, Pièges. */
final class CdipScriptsD {
    private CdipScriptsD() {}

    private static boolean canMove(EffectContext ctx) { return up(ctx.source()) && !ctx.adjacentFreeZones(ctx.source()).isEmpty(); }

    private static List<CardInstance> inColumn(EffectContext ctx, int column) {
        return ctx.state().allCards().stream().filter(c -> column >= 0 && column(c) == column).toList();
    }

    private static List<CardInstance> foeInColumn(EffectContext ctx) {
        return inColumn(ctx, column(ctx.source())).stream().filter(c -> c.controller() == ctx.opponent()).toList();
    }

    private static List<CardInstance> movable(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> !ctx.adjacentFreeZones(c).isEmpty()).toList();
    }

    private static long foeSpellTraps(EffectContext ctx) {
        return foe(ctx).spellTraps().stream().filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE).count();
    }

    private static List<CardInstance> handRituals(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.RITUAL
                && ctx.canBeSpecialSummonedProperly(c)).toList();
    }

    private static List<CardInstance> instantFusions(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.FUSION
                && c.data.monster().levelAtMost(5) && ctx.canBeSpecialSummonedProperly(c)).toList();
    }

    /** « it cannot attack, also destroy it during the End Phase » */
    private static void express(EffectContext ctx, CardInstance picked) {
        CardInstance m = picked;
        if (!ctx.specialSummonProperly(m, ctx.controller(), ctx.choosePosition(m))) return;
        m = ctx.state().card(m.uid);
        ctx.forbidAttackUntilTurn(m, ctx.state().turnNumber());
        ctx.destroyAtEndPhaseOfTurn(m, ctx.state().turnNumber());
    }

    /** Nom sans « LVn », et le Niveau LV ; null si ce n'est pas un monstre « LV ». */
    private static String lvName(CardInstance c) {
        int i = c.data.name().lastIndexOf(" LV");
        return c.data.isMonster() && i > 0 ? c.data.name().substring(0, i) : null;
    }

    private static List<CardInstance> lower(EffectContext ctx, CardInstance top) {
        String base = lvName(top);
        if (base == null) return List.of();
        int n = Integer.parseInt(top.data.name().substring(base.length() + 3));
        return ctx.state().player(top.owner).graveyard().stream().filter(c -> base.equals(lvName(c))
                && Integer.parseInt(c.data.name().substring(base.length() + 3)) < n && ctx.canBeSpecialSummonedProperly(c)).toList();
    }

    private static boolean normalMonster(CardInstance c) { return c.data.isMonster() && c.data.monster().frame() == MonsterFrame.NORMAL; }

    private static List<CardInstance> exiles(EffectContext ctx) {
        return ctx.recentEvents().stream().filter(e -> e instanceof DuelEvent.CardMoved m && m.to() == ZoneType.BANISHED)
                .map(e -> ctx.state().card(((DuelEvent.CardMoved) e).uid()))
                .filter(c -> c != null && c.owner == ctx.controller() && c.data.isMonster() && ctx.banishedByOpponent(c)
                        && ctx.canBeSpecialSummoned(c)).distinct().toList();
    }

    /** Votre monstre que l'adversaire vient de vous prendre, sinon null. */
    private static CardInstance stolen(EffectContext ctx) {
        for (DuelEvent e : ctx.recentEvents())
            if (e instanceof DuelEvent.ControlChanged c && c.from() == ctx.controller() && c.to() == ctx.opponent()) {
                CardInstance m = ctx.state().card(c.uid());
                if (m != null && m.zone() == ZoneType.MONSTER_ZONE && m.controller() == ctx.opponent()) return m;
            }
        return null;
    }

    private static boolean foeSpecialSummonsOne(EffectContext ctx) {
        List<CardInstance> m = ctx.beingSummoned();
        return ctx.respondingTo() == null && m.size() == 1 && m.getFirst().controller() == ctx.opponent()
                && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.uid() == m.getFirst().uid && s.type().isSpecial());
    }

    static void register(CardScriptRegistry r) {
        // ------------------------------------------------------------------ colonnes et déplacements
        add(r, SimpleScript.of(3784434L, EffectDefinition.builder("move", IGNITION).oncePerTurn().condition(CdipScriptsD::canMove)
                        .resolve(ctx -> { if (up(ctx.source())) ctx.moveToAdjacentZone(ctx.source()); }).build(),
                EffectDefinition.builder("face", CONTINUOUS).scalingAura(Filters.self(), ctx -> {
                    CardInstance t = ctx.attackTarget();
                    return ctx.state().damageTiming() != null && ctx.attacker() == ctx.source() && t != null && column(t) == column(ctx.source()) ? 500 : 0;
                }, ctx -> 0).build()));
        add(r, SimpleScript.of(39188539L,
                EffectDefinition.builder("move", IGNITION).condition(ctx -> !ctx.usedThisTurn("storm") && canMove(ctx))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.markUsedThisTurn("storm")))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.moveToAdjacentZone(ctx.source()); }).build(),
                EffectDefinition.builder("bounce", IGNITION).condition(ctx -> !ctx.usedThisTurn("storm") && up(ctx.source()) && !foeInColumn(ctx).isEmpty())
                        .cost(Cost.of(ctx -> true, ctx -> ctx.markUsedThisTurn("storm"))).threatensMonsters()
                        .resolve(ctx -> {
                            List<CardInstance> options = foeInColumn(ctx);
                            if (up(ctx.source()) && !options.isEmpty())
                                ctx.returnToHand(ctx.select("ygocraft.select.return_to_hand", options, 1, 1).getFirst());
                        }).build()));
        add(r, SimpleScript.of(76573247L, EffectDefinition.builder("move", IGNITION).oncePerTurn().condition(CdipScriptsD::canMove)
                        .resolve(ctx -> { if (up(ctx.source())) ctx.moveToAdjacentZone(ctx.source()); }).build(),
                rule("direct", RestrictionKind.CAN_ATTACK_DIRECTLY, (ctx, c) -> c == ctx.source() && foeInColumn(ctx).isEmpty())));
        add(r, new SimpleScript(63394872L, List.of(act().build(),
                EffectDefinition.builder("senet", IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()) && !movable(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> options = movable(ctx);
                            if (up(ctx.source()) && !options.isEmpty())
                                ctx.moveToAdjacentZone(ctx.select("ygocraft.select.monster", options, 1, 1).getFirst());
                        }).build())));
        add(r, SimpleScript.of(99788587L, act().threatensMonsters().destroysSpellTraps(ctx -> true)
                .condition(ctx -> {
                    int col = column(ctx.source());
                    return col >= 0 && inColumn(ctx, col).size() == 4;
                })
                .resolve(ctx -> ctx.destroyAll(inColumn(ctx, column(ctx.source())))).build()));
        add(r, SimpleScript.of(25173686L, act().destroysSpellTraps(ctx -> true).condition(ctx -> foeSpellTraps(ctx) == 5)
                .resolve(ctx -> ctx.destroyAll(foe(ctx).spellTraps().stream().filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE).toList())).build()));

        // ------------------------------------------------------------------ compteurs
        add(r, SimpleScript.of(99532708L, rule("negate", RestrictionKind.NEGATE_A_COUNTER_MONSTERS, CardFilter.ANY)));
        add(r, SimpleScript.of(2561846L, act().target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.setCardCounter(t, A_COUNTER, ctx.cardCounter(t, A_COUNTER) + 1);
                }).build()));
        add(r, SimpleScript.of(38834303L, act().cost(Cost.payLp(500)).resolve(EffectContext::removeAllCounters).build()));

        // ------------------------------------------------------------------ Magies
        add(r, SimpleScript.of(39956951L, act().threatensMonsters().condition(ctx -> foe(ctx).monsters().size() >= 5)
                .resolve(ctx -> ctx.destroyAll(List.copyOf(foe(ctx).monsters()))).build()));
        add(r, SimpleScript.of(65450690L, act().specialSummons().hardOncePerTurn().cost(Cost.payLp(1000))
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !handRituals(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = handRituals(ctx);
                    if (!options.isEmpty() && me(ctx).freeMonsterZone() >= 0)
                        express(ctx, ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst());
                }).build()));
        add(r, SimpleScript.of(1845204L, act().specialSummons().hardOncePerTurn().cost(Cost.payLp(1000))
                .condition(ctx -> !instantFusions(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = instantFusions(ctx);
                    if (!options.isEmpty()) express(ctx, ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst());
                }).build()));
        add(r, SimpleScript.of(64238008L, act().inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream().filter(ctx::canBeTributed).toList(), 1,
                        (ctx, one) -> {
                            ctx.setCostValue(Math.max(0, one.getFirst().data.monster().atk()) / 2);
                            ctx.tribute(one.getFirst());
                            int me = ctx.controller();
                            ctx.restrictThisTurn(RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (c2, c) -> c.data.isSpell() && c.controller() == me);
                        }))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), ctx.costValue())).build()));
        add(r, SimpleScript.of(90500169L, act().specialSummons()
                .target(Targeting.exactly(1, Filters.faceUpMonster().and((ctx, c) -> !lower(ctx, c).isEmpty())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    List<CardInstance> options = lower(ctx, t);
                    if (options.isEmpty()) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    int owner = t.owner;
                    BattlePosition pos = ctx.choosePosition(m);
                    ctx.shuffleIntoDeckOf(t, owner);
                    ctx.specialSummonProperly(m, owner, pos);
                }).build()));
        add(r, new SimpleScript(36995273L, List.of(act().build(),
                rule("banish", RestrictionKind.BANISH_INSTEAD_OF_HAND, CardFilter.ANY),
                EffectDefinition.builder("upkeep", TRIGGER)
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.state().turnPlayer() == ctx.controller())
                        .resolve(ctx -> ctx.payLifePoints(500)).build())));

        // ------------------------------------------------------------------ Pièges
        // Justi-Break : Sneak Peek CDIPP, script dans SpecialScriptsW.
        add(r, SimpleScript.of(98666339L, act().specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !exiles(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.special_summon", CdipScriptsD::exiles, 1, (ctx, one) -> ctx.setCostValue(one.getFirst().uid)))
                .resolve(ctx -> {
                    CardInstance m = ctx.state().card(ctx.costValue());
                    if (m != null && m.zone() == ZoneType.BANISHED && me(ctx).freeMonsterZone() >= 0)
                        ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                }).build()));
        add(r, SimpleScript.of(63323539L, act().threatensMonsters().inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .condition(ctx -> stolen(ctx) != null)
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(stolen(ctx).uid)))
                .resolve(ctx -> {
                    CardInstance m = ctx.state().card(ctx.costValue());
                    if (m == null || m.zone() != ZoneType.MONSTER_ZONE) return;
                    int atk = m.isFaceUp() ? ctx.effectiveAtk(m) : Math.max(0, m.data.monster().atk());
                    if (ctx.destroy(m)) ctx.inflictDamage(ctx.opponent(), atk);
                }).build()));
        MonsterData gardna = new MonsterData(MonsterFrame.EFFECT, Set.of(), Attribute.EARTH, MonsterRace.MACHINE, 4, 0, 0);
        add(r, new SimpleScript(90440725L, List.of(
                act().specialSummons().condition(ctx -> ctx.state().turnPlayer() == ctx.opponent()
                                && (ctx.state().phase() == Phase.MAIN1 || ctx.state().phase() == Phase.MAIN2) && me(ctx).freeMonsterZone() >= 0)
                        .resolve(ctx -> ctx.specialSummonAsTrapMonster(gardna, ctx.choosePosition(ctx.source()))).build(),
                EffectDefinition.builder("mirror", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid && ctx.source().isTrapMonster())
                        .resolve(ctx -> {
                            CardInstance a = ctx.attacker();
                            if (a == null || !ctx.source().isTrapMonster()) return;
                            ctx.setOriginalAtk(ctx.source(), ctx.effectiveAtk(a), null);
                            ctx.setOriginalDef(ctx.source(), ctx.effectiveDef(a), null);
                        }).build(),
                EffectDefinition.builder("reset", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && ctx.state().turnPlayer() == ctx.opponent()
                                && ctx.source().isTrapMonster() && ctx.source().zone() == ZoneType.MONSTER_ZONE)
                        .resolve(ctx -> ctx.returnTrapMonsterToSet(ctx.source())).build())));
        add(r, SimpleScript.of(50323155L, act().threatensMonsters(EffectParts.MonsterThreat.NEGATED_MONSTER)
                .condition(CdipScriptsD::foeSpecialSummonsOne)
                .resolve(ctx -> ctx.beingSummoned().forEach(ctx::negateSummon)).build()));
    }
}
