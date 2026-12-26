package com.ygocraft.cards.numh;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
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

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Number Hunters, lot E. */
final class NumhScriptsE {
    private NumhScriptsE() {}

    static void register(CardScriptRegistry r) {
        chronomaly(r);
        numbers(r);

        // Number Wall
        r.register(SimpleScript.of(847915L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> up(c) && number(c)))
                        .build(),
                on("wall_effects", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, (ctx, c) -> up(c) && number(c)).build(),
                on("wall_battle", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> {
                            if (!up(c) || !number(c)) return false;
                            CardInstance a = ctx.attacker(), t = ctx.attackTarget();
                            CardInstance foe = c == a ? t : c == t ? a : null;
                            return foe == null || !number(foe);
                        }).build(),
                on("crumble", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d)) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            return c != null && c.data.isMonster() && number(c) && ctx.wasFaceUpWhenItLeftTheField(c)
                                    && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                        })
                        .resolve(ctx -> { if (ctx.source().zone().isOnField()) ctx.destroy(ctx.source()); }).build()));
    }

    private static void chronomaly(CardScriptRegistry r) {
        // Chronomaly Aztec Mask Golem
        r.register(SimpleScript.of(94766498L,
                on("wake", EffectType.CONTINUOUS).handSpecialSummon(ctx -> ctx.state().turnPlayer() == ctx.controller()
                        && ctx.activationsThisTurn().stream().anyMatch(a -> a.card() && !a.negated() && a.player() == ctx.controller()
                        && a.data().isSpell() && a.data().name().contains("Chronomaly"))).build(),
                on("unique", EffectType.CONTINUOUS).restriction(RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false).build()));

        // Chronomaly Cabrera Trebuchet
        r.register(SimpleScript.of(20154092L, on("sling", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(c -> c != ctx.source() && chrono(c) && c.isFaceUp() && ctx.canBeTributed(c)).toList(), 1,
                        (ctx, chosen) -> ctx.tribute(chosen.getFirst())))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.setFinalAtkThisTurn(t, 0);
                }).build()));

        // Chronomaly Mud Golem
        r.register(SimpleScript.of(67559101L, on("drill", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.PIERCING, (ctx, c) -> c.controller() == ctx.controller() && chrono(c)).build()));

        // Chronomaly Sol Monolith
        r.register(SimpleScript.of(93543806L, on("sun", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && ctx.cardsSummonedThisTurn().stream().noneMatch(c ->
                        c.controller() == ctx.controller() && ctx.wasSpecialSummoned(c) && !chrono(c)))
                .cost(new Cost() {
                    public boolean canPay(EffectContext ctx) { return true; }
                    public void pay(EffectContext ctx) {
                        int me = ctx.controller();
                        ctx.restrictThisTurn(RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                                (c2, c) -> c.controller() == me && c.data.isMonster() && !chrono(c));
                    }
                })
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && chrono(c)
                        && !c.data.monster().isXyz() && !c.data.monster().isLink() && ctx.level(c) != 6))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.lowerLevelOnField(t, ctx.level(t) - 6);
                }).build()));
    }

    private static void numbers(CardScriptRegistry r) {
        // Number 54: Lion Heart
        r.register(SimpleScript.of(54366836L,
                on("pride", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> c == ctx.source() && c.position().isAttack()).build(),
                on("roar", EffectType.TRIGGER).allowedInDamageStep().inflictsDamage((ctx, p) -> p == ctx.opponent())
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.player() == ctx.controller() && d.amount() > 0
                                && (d.sourceUid() == ctx.source().uid || d.victimUid() == ctx.source().uid))
                        .resolve(ctx -> ctx.triggerEvents().stream()
                                .filter(e -> e instanceof DuelEvent.BattleDamage d && d.player() == ctx.controller())
                                .map(e -> (DuelEvent.BattleDamage) e).findFirst()
                                .ifPresent(d -> ctx.inflictDamage(ctx.opponent(), d.amount()))).build(),
                on("mirror", EffectType.QUICK).allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION
                                && battlesFoe(ctx) && ctx.cardCounter(ctx.source(), "mirror") != battleStamp(ctx))
                        .cost(Cost.detachAnd(1, ctx -> true, ctx -> ctx.setCardCounter(ctx.source(), "mirror", battleStamp(ctx))))
                        .resolve(ctx -> ctx.reflectBattleDamageThisBattle(ctx.controller())).build()));

        // Number 44: Sky Pegasus
        r.register(SimpleScript.of(80764541L, on("gale", EffectType.IGNITION).oncePerTurn()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysTargets()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int foe = ctx.opponent();
                    if (ctx.state().player(foe).lifePoints() >= 1000 && ctx.chooseOption(foe, "ygocraft.select.pay_to_negate",
                            List.of("ygocraft.option.pay_1000", "ygocraft.option.no")) == 0) {
                        ctx.payLifePointsOf(foe, 1000);
                        return;
                    }
                    ctx.destroy(t);
                }).build()));

        // Number 49: Fortune Tune
        r.register(SimpleScript.of(16259549L,
                on("fortune", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.timing() == null
                                && ctx.state().turnPlayer() == ctx.controller() && up(ctx.source()))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.gainLifePoints(ctx.controller(), 500); }).build(),
                on("veil", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED, Filters.self()).build(),
                on("charm", EffectType.CONTINUOUS).restriction(RestrictionKind.MAY_DETACH_INSTEAD, Filters.self()).build(),
                on("encore", EffectType.TRIGGER).hardOncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c != ctx.source() && c.data.isMonster() && c.data.monster().hasLevel() && c.data.monster().level() == 3))
                        .resolve(ctx -> {
                            List<CardInstance> both = Stream.of(ctx.target(0), ctx.target(1)).filter(ctx::isStillValidTarget).toList();
                            if (both.size() < 2) return;
                            both.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                            if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.shuffleIntoDeckOf(ctx.source(), ctx.source().owner);
                        }).build()));

        // Number 57: Tri-Head Dust Dragon
        r.register(SimpleScript.of(53244294L,
                on("devour", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t) && t.isFaceUp())
                                ctx.modifyStats(ctx.source(), ctx.effectiveAtk(t), 0);
                        }).build(),
                on("dust", EffectType.IGNITION)
                        .condition(ctx -> up(ctx.source()) && cards(ctx, ctx.opponent()) > cards(ctx, ctx.controller())
                                && !freeZones(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            List<Integer> free = freeZones(ctx);
                            if (!up(ctx.source()) || free.isEmpty()) return;
                            int me = ctx.controller();
                            int pick = ctx.chooseOption(me, "ygocraft.select.block_any_zone", free.stream().map(z ->
                                    "ygocraft.option." + (z >= 10 ? "spell_zone." : "zone.") + ((z >= 10 ? z - 10 : z) / 5 == me ? "mine." : "theirs.")
                                            + (z % 5 + 1)).toList());
                            ctx.blockMonsterZones(ctx.source(), List.of(free.get(pick)));
                        }).build()));

        // Number 63: Shamoji Soldier
        r.register(SimpleScript.of(89642993L,
                shamoji("shamoji#serving").resolve(ctx -> {
                    int foe = ctx.opponent(), since = ctx.state().turnNumber();
                    ctx.watchEvents(since + 4, (c2, e) -> {
                        if (!(e instanceof DuelEvent.PhaseChanged p) || p.phase() != Phase.STANDBY || p.timing() != null
                                || c2.state().turnNumber() == since || c2.state().turnPlayer() != foe) return false;
                        c2.draw(c2.controller(), 1);
                        c2.draw(foe, 1);
                        return true;
                    });
                }).build(),
                shamoji("shamoji#seconds").resolve(ctx -> {
                    ctx.gainLifePoints(ctx.controller(), 1000);
                    ctx.gainLifePoints(ctx.opponent(), 1000);
                }).build()));

        // Number 74: Master of Blades
        r.register(SimpleScript.of(16037007L, on("parry", EffectType.QUICK).allowedInDamageStep()
                .threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null
                        && ctx.respondingTo().targetUids().contains(ctx.source().uid))
                .cost(Cost.detach(1))
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link == null || !ctx.negateActivationOnly(link)) return;
                    CardInstance c = link.source();
                    if (ctx.state().card(c.uid) != c || c.zone() == ZoneType.GRAVEYARD || !ctx.destroyAnywhere(c)) return;
                    ctx.andThen(next -> {                              // la question vient après la destruction
                        List<CardInstance> field = fieldCards(next);
                        if (field.isEmpty()) return;
                        var chosen = next.select("ygocraft.select.destroy_optional", field, 0, 1);
                        if (!chosen.isEmpty()) next.destroy(chosen.getFirst());
                    });
                }).build()));

        // Number 85: Crazy Box
        r.register(SimpleScript.of(42421606L,
                on("sealed", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK, Filters.self()).build(),
                on("spin", EffectType.IGNITION).oncePerTurn().drawsCards().makesDiscard()
                        .threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            int die = ctx.rollDie();
                            ctx.andThen(next -> crazyBox(next, die));          // les questions viennent après le dé
                        }).build()));

        // Number 87: Queen of the Night
        r.register(SimpleScript.of(89516305L,
                queen("lock").target(Targeting.exactly(1, (ctx, c) -> c.zone() != ZoneType.MONSTER_ZONE && c.zone().isOnField()
                                && !c.isFaceUp() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t) && !t.isFaceUp())
                                ctx.setCardCounter(ctx.source(), "lock" + t.uid, t.incarnation() + 1);
                        }).build(),
                queen("sleep").target(Targeting.exactly(1, (ctx, c) -> up(c) && ctx.race(c) == com.ygocraft.engine.card.MonsterRace.PLANT
                                && !c.data.monster().isLink() && !c.isToken()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
                        }).build(),
                queen("regal").allowedInDamageStep().condition(ctx -> up(ctx.source()) && !ctx.usedThisTurn("queen") && ctx.damageNotYetCalculated()).target(Targeting.exactly(1, (ctx, c) -> up(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStats(t, 300, 0);
                        }).build(),
                on("moonlight", EffectType.CONTINUOUS).restriction(RestrictionKind.CARD_CANNOT_BE_ACTIVATED,
                        (ctx, c) -> !c.isFaceUp() && ctx.cardCounter(ctx.source(), "lock" + c.uid) == c.incarnation() + 1).build()));
    }

    // ------------------------------------------------------------------ aides

    /** « activate 1 of these effects » : un seul des deux, une fois par tour pour ce nom. */
    private static EffectDefinition.Builder shamoji(String key) {
        return on(key, EffectType.IGNITION).hardOncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.detach(1));
    }

    /** Un des trois effets de la Reine, une seule fois par tour en tout. */
    private static EffectDefinition.Builder queen(String key) {
        return on(key, EffectType.QUICK)
                .condition(ctx -> up(ctx.source()) && !ctx.usedThisTurn("queen"))
                .cost(Cost.detachAnd(1, ctx -> !ctx.usedThisTurn("queen"), ctx -> ctx.markUsedThisTurn("queen")));
    }

    private static void crazyBox(EffectContext ctx, int die) {
        int me = ctx.controller(), foe = ctx.opponent();
        switch (die) {
            case 1 -> ctx.halveLifePoints(me);
            case 2 -> ctx.draw(me, 1);
            case 3 -> {
                List<CardInstance> hand = List.copyOf(ctx.state().player(foe).hand());
                if (!hand.isEmpty()) ctx.discard(ctx.select(foe, "ygocraft.select.discard_own", hand, 1, 1).getFirst());
            }
            case 4 -> {
                List<CardInstance> faceUp = fieldCards(ctx).stream().filter(CardInstance::isFaceUp).toList();
                if (faceUp.isEmpty()) return;
                CardInstance t = ctx.select("ygocraft.select.negate_card", faceUp, 1, 1).getFirst();
                int uid = t.uid, life = t.incarnation();
                ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (c2, c) -> c.uid == uid && c.incarnation() == life);
            }
            case 5 -> {
                List<CardInstance> field = fieldCards(ctx);
                if (!field.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy", field, 1, 1).getFirst());
            }
            default -> { if (ctx.source().zone().isOnField()) ctx.destroy(ctx.source()); }
        }
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean chrono(CardInstance c) { return Filters.isArchetype(c, "Chronomaly"); }

    private static boolean number(CardInstance c) { return c.data.name().startsWith("Number "); }

    private static List<CardInstance> fieldCards(EffectContext ctx) {
        return Stream.of(0, 1).flatMap(p -> {
            var player = ctx.state().player(p);
            return Stream.concat(player.monsters().stream(), player.spellTraps().stream());
        }).distinct().toList();
    }

    private static int cards(EffectContext ctx, int p) {
        return (int) fieldCards(ctx).stream().filter(c -> c.controller() == p).count();
    }

    private static List<Integer> freeZones(EffectContext ctx) {
        List<Integer> out = new ArrayList<>(ctx.freeMonsterZoneCodes());
        out.addAll(ctx.unusedSpellTrapZoneCodes());
        return out;
    }

    /** Une fois par calcul des dommages (référence EDOPro) : ce combat-ci. */
    private static int battleStamp(EffectContext ctx) {
        CardInstance a = ctx.attacker();
        return a == null ? 0 : ctx.state().turnNumber() * 10000 + a.uid * 10 + a.attacksThisTurn();
    }

    private static boolean battlesFoe(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget(), me = ctx.source();
        CardInstance foe = a == me ? t : t == me ? a : null;
        return foe != null && foe.controller() != ctx.controller();
    }
}
