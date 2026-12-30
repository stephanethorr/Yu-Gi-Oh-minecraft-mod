package com.ygocraft.cards.sece;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.cards.thsf.ThsfScriptsA.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Secrets of Eternity, lot A (et Parallel Twister de PGL2). */
final class SeceScriptsA {
    private SeceScriptsA() {}

    static void register(CardScriptRegistry r) {
        nekrozCards(r);
        others(r);
    }

    private static void nekrozCards(CardScriptRegistry r) {
        // Dance Princess of the Nekroz
        add(r, 52738610L,
                on("silence", CONTINUOUS).restriction(RestrictionKind.OPPONENT_CANNOT_RESPOND_TO_THIS_ACTIVATION,
                        (ctx, c) -> nekroz(c) && c.data.isSpell() && c.data.text().contains("Ritual Summon")),
                on("veil", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT,
                        (ctx, c) -> up(ctx.source()) && c.controller() == ctx.controller() && up(c) && nekrozRitual(c)),
                on("nk_princess", TRIGGER).optional().allowedInDamageStep().hardOncePerTurn()
                        .when((ctx, e) -> tributed(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller()
                                && c.isFaceUp() && nekrozMonster(c) && c.data.id() != 52738610L))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }));
        // Nekroz of Gungnir
        add(r, 74122412L,
                on("ritual_only", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, (ctx, by) -> false),
                on("nk_ward", QUICK).fromHand().hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND)
                        .cost(Cost.of(ctx -> true, ctx -> ctx.discard(ctx.source())))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && nekrozMonster(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            int uid = t.uid, life = t.incarnation();
                            for (RestrictionKind k : List.of(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT))
                                ctx.restrictThisTurn(k, (x, c) -> c.uid == uid && c.incarnation() == life);
                        }),
                on("nk_pierce", QUICK).hardOncePerTurn().destroysTargets().destroysSpellTraps(ctx -> true).threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.discard", ctx -> me(ctx).hand().stream().filter(c -> nekroz(c)).toList(), 1,
                                (ctx, one) -> one.forEach(ctx::discard)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));
        // Nekroz Cycle
        add(r, 97211663L, ritualSpell(true, false), graveSearch());
    }

    private static void others(CardScriptRegistry r) {
        // Jigabyte
        add(r, 40894584L,
                on("unique", CONTINUOUS).restriction(RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> me(ctx).monsters().stream()
                        .anyMatch(c -> up(c) && ctx.race(c) == MonsterRace.SPELLCASTER)),
                on("jig_split", TRIGGER).optional().canMissTiming().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !twins(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (me(ctx).freeMonsterZone() < 0 || twins(ctx).isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", twins(ctx), 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }));
        // Toy Knight
        add(r, 1826676L,
                on("nodeck", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED_FROM_DECK, (ctx, c) -> false),
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> foe(ctx).monsters().size() > me(ctx).monsters().size()),
                on("toy_march", TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != SummonType.FLIP && s.type() != SummonType.SET)
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !knights(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (me(ctx).freeMonsterZone() < 0 || knights(ctx).isEmpty()) return;
                            CardInstance c = knights(ctx).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }));
        // Level Lifter
        add(r, 37198732L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> leveled(c)))
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_cost",
                        ctx -> me(ctx).hand().stream().filter(c -> c.data.isMonster() && c.data.monster().hasLevel()).toList(), 1,
                        (ctx, one) -> {
                            ctx.setCardCounter(ctx.source(), "lifter", one.getFirst().data.monster().level());
                            one.forEach(ctx::sendToGraveyard);
                        })))
                .target(Targeting.upTo(2, (ctx, c) -> c.controller() == ctx.controller() && leveled(c)))
                .resolve(ctx -> {
                    int level = ctx.cardCounter(ctx.source(), "lifter");
                    ctx.targets().stream().filter(c -> c != null && ctx.isStillValidTarget(c) && leveled(c))
                            .forEach(c -> ctx.setLevelThisTurn(c, level));
                }));
        // Echo Oscillation
        add(r, 15582767L,
                on("activate", CARD_ACTIVATION),
                on("echo_resonate", QUICK).hardOncePerTurn().destroysTargets().drawsCards()
                        .condition(ctx -> ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.source().isFaceUp() && !me(ctx).deck().isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> me(ctx).pendulumScales().contains(c)))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE || !ctx.source().isFaceUp()) return;
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.destroy(t)) {
                                ctx.then();
                                ctx.draw(ctx.controller(), 1);
                            }
                        }));
        // Parallel Twister
        add(r, 83102080L, on("activate", CARD_ACTIVATION).destroysTargets().destroysSpellTraps(ctx -> true).threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.TARGETED_MONSTER)
                .condition(ctx -> Stream.concat(me(ctx).monsters().stream(), me(ctx).spellTraps().stream()).anyMatch(c -> fuel(ctx, c))
                        && ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c != ctx.source()).count() >= 2)
                .cost(Cost.sending(Cost.choose("ygocraft.select.send_cost",
                        ctx -> me(ctx).spellTraps().stream().filter(c -> fuel(ctx, c)).toList(), 1,
                        (ctx, one) -> one.forEach(ctx::sendToGraveyard))))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c != ctx.source()).chosenAfterCost())
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));
    }

    private static boolean fuel(EffectContext ctx, CardInstance c) {
        return c != ctx.source() && c.zone().isOnField() && (c.data.isSpell() || c.data.isTrap());
    }

    private static boolean leveled(CardInstance c) { return up(c) && c.data.isMonster() && c.data.monster().hasLevel(); }

    private static List<CardInstance> twins(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && c.data.id() != 40894584L && c.data.monster().atk() == 1500
                && c.data.monster().def() == 200 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> knights(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.id() == 1826676L && ctx.canBeSpecialSummoned(c)).toList();
    }
}
