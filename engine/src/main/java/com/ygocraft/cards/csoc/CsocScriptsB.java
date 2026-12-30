package com.ygocraft.cards.csoc;

import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.cards.csoc.CsocScripts.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Crossroads of Chaos : Chaînes de Fer et Psychiques. */
final class CsocScriptsB {
    private CsocScriptsB() {}

    private static final String CHAIN = "Iron Chain";

    private static boolean psychic(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.PSYCHIC; }

    private static EffectDefinition.Builder activation() { return on("activate", CARD_ACTIVATION); }

    static void register(CardScriptRegistry r) {
        // Iron Chain Repairman
        add(r, 53274132L,
                on("burn", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> up(ctx.source()) && killed(ctx, e, ctx.source()) != null && killed(ctx, e, ctx.source()).zone() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 300)),
                on("repair", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.source().attacksThisTurn() == 0
                                && me(ctx).freeMonsterZone() >= 0 && !repairable(ctx).isEmpty())
                        .cost(Cost.of(ctx -> true, ctx -> ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber())))
                        .resolve(ctx -> {
                            List<CardInstance> found = repairable(ctx);
                            if (found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }));

        // Iron Chain Snake
        add(r, 80769747L,
                on("coil", IGNITION).condition(ctx -> monsterUp(ctx.source()) && me(ctx).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> oppMonster(ctx, c) && c.isFaceUp()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!monsterUp(ctx.source()) || !ctx.isStillValidTarget(t) || !ctx.equipSelfTo(t)) return;
                            ctx.adjustEquipBonus(ctx.source(), -800, -800);
                            ctx.setCardCounter(t, "iron_snake" + ctx.source().uid, 1);
                        }),
                on("mill", TRIGGER).when((ctx, e) -> snakeVictim(ctx, e) != null)
                        .resolve(ctx -> {
                            for (DuelEvent e : ctx.triggerEvents()) {
                                CardInstance dead = e instanceof DuelEvent.CardDestroyed d && d.byBattle() ? ctx.state().card(d.uid()) : null;
                                if (dead == null || ctx.previousCardCounter(dead, "iron_snake" + ctx.source().uid) != 1) continue;
                                ctx.sendTopOfDeckToGraveyard(ctx.controllerWhenItLeftTheField(dead), dead.data.monster().level());
                                return;
                            }
                        }));

        // Iron Chain Blaster
        add(r, 26157485L, on("blast", IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.choose("ygocraft.select.send_cost", ctx -> me(ctx).monsters().stream().filter(c -> is(c, CHAIN)).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)))
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 800)));

        // Iron Chain Coil
        add(r, 53152590L, on("charge", IGNITION).oncePerTurn().condition(ctx -> monsterUp(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> ownMonster(ctx, c) && is(c, CHAIN)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (monsterUp(ctx.source()) && ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.boostWhileSourceFaceUp(t, 300, 300);
                }));

        // Iron Chain Dragon
        add(r, 19974580L,
                on("purge", IGNITION).condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.of(ctx -> !chainsInGraveyard(ctx).isEmpty(), ctx -> {
                            List<CardInstance> all = chainsInGraveyard(ctx);
                            all.forEach(ctx::banish);
                            ctx.setCostValue(all.size());
                        }))
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source()))
                                ctx.modifyStatsUntil(ctx.source(), 200 * ctx.costValue(), 0, EffectContext.Until.END_OF_TURN);
                        }),
                on("mill", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.player() == ctx.opponent() && d.sourceUid() == ctx.source().uid)
                        .resolve(ctx -> ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 3)));

        // Poison Chain
        add(r, 33302407L, activation(),
                on("poison", TRIGGER).optional()
                        .when((ctx, e) -> up(ctx.source()) && myPhase(ctx, e, Phase.END) && !ctx.hasAttackedThisTurn(ctx.controller())
                                && !mine(ctx, c -> is(c, CHAIN)).isEmpty())
                        .resolve(ctx -> {
                            if (up(ctx.source())) ctx.sendTopOfDeckToGraveyard(ctx.opponent(), mine(ctx, c -> is(c, CHAIN)).size());
                        }));

        // Paralyzing Chain
        add(r, 79707116L, activation(),
                on("shock", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.SentByEffect s && s.from() == ZoneType.DECK
                                && ctx.state().card(s.uid()) != null && ctx.state().card(s.uid()).owner == ctx.opponent())
                        .resolve(ctx -> { if (up(ctx.source())) ctx.inflictDamage(ctx.opponent(), 300); }));

        // Power Injector
        add(r, 89547299L, on("inject", IGNITION).oncePerTurn().condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.payLp(600))
                .resolve(ctx -> fieldMonsters(ctx).stream().filter(c -> c.isFaceUp() && psychic(ctx, c))
                        .forEach(c -> ctx.modifyStatsUntil(c, 500, 0, EffectContext.Until.END_OF_TURN))));

        // Storm Caller
        add(r, 15935204L,
                rule("storm", RestrictionKind.BATTLE_VICTIMS_MAY_GO_TO_DECK_TOP,
                        (ctx, c) -> c != ctx.source() && ownMonster(ctx, c) && psychic(ctx, c)),
                on("backlash", TRIGGER).inflictsDamage(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.destroyedOnFieldThisTurn(ctx.source()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.controllerWhenItLeftTheField(ctx.source()), ctx.source().data.monster().atk())));

        // Psychic Jumper
        add(r, 52430902L, on("jump", IGNITION).oncePerTurn().condition(ctx -> monsterUp(ctx.source()) && ctx.controlCanChange())
                .cost(Cost.payLp(1000))
                .target(Targeting.oneEach((ctx, c) -> oppMonster(ctx, c) && c.isFaceUp(),
                        (ctx, c) -> ownMonster(ctx, c) && psychic(ctx, c) && !Filters.hasName(c, "Psychic Jumper")))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    if (!ctx.isStillValidTarget(a) || !ctx.isStillValidTarget(b) || !ctx.swapControl(a, b)) return;
                    ctx.lockPositionThisTurn(a);
                    ctx.lockPositionThisTurn(b);
                }));

        // Psychic Lifetrancer
        add(r, 45379225L, on("transfer", IGNITION).oncePerTurn().recoversLp(DamageThreat.CONTROLLER)
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.choose("ygocraft.select.banish_graveyard", ctx -> ctx.banishableGraveyardMonsters((c2, c) -> psychic(c2, c)), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::banish)))
                .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 1200)));

        // Teleport
        add(r, 6795211L, activation(),
                on("teleport", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && !foe(ctx).monsters().isEmpty() && me(ctx).monsters().isEmpty()
                                && !teleportable(ctx).isEmpty())
                        .cost(Cost.payLp(800))
                        .resolve(ctx -> {
                            List<CardInstance> found = teleportable(ctx);
                            if (!up(ctx.source()) || found.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }));

        // Psychokinesis
        add(r, 32180819L, activation().destroysTargets().destroysSpellTraps(ctx -> !ctx.targets().isEmpty()).threatensMonsters()
                .inflictsDamage(DamageThreat.CONTROLLER)
                .condition(ctx -> !mine(ctx, c -> psychic(ctx, c)).isEmpty())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c != ctx.source()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && ctx.destroy(t)) ctx.inflictDamage(ctx.controller(), 1000);
                }));

        // Psychic Trigger
        add(r, 55673611L, activation().drawsCards()
                .condition(ctx -> me(ctx).lifePoints() < foe(ctx).lifePoints())
                .target(Targeting.exactly(2, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && psychic(ctx, c) && ctx.canBanishFromGraveyard()))
                .resolve(ctx -> {
                    List<CardInstance> both = new java.util.ArrayList<>(ctx.targets());
                    if (!both.stream().allMatch(ctx::isStillValidTarget) || !ctx.canBanishFromGraveyard()) return;
                    both.forEach(ctx::banish);
                    ctx.draw(ctx.controller(), 2);
                }));

        // Overdrive Teleporter
        add(r, 1834753L,
                rule("no_special", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("overdrive", IGNITION).specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && !ctx.usedWhileFaceUp("overdrive")
                                && me(ctx).roomForMonster(2) && overdriven(ctx).size() >= 2)
                        .cost(Cost.of(ctx -> me(ctx).lifePoints() >= 2000, ctx -> {
                            ctx.payLifePoints(2000);
                            ctx.markUsedWhileFaceUp("overdrive");
                        }))
                        .resolve(ctx -> {
                            List<CardInstance> found = overdriven(ctx);
                            if (found.size() < 2 || !me(ctx).roomForMonster(2)) return;
                            List<CardInstance> two = ctx.select("ygocraft.select.special_summon", found, 2, 2);
                            List<BattlePosition> positions = two.stream().map(ctx::choosePosition).toList();
                            for (int i = 0; i < 2; i++) ctx.specialSummon(two.get(i), ctx.controller(), positions.get(i));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Doppelganger
        add(r, 66395299L, activation(),
                on("mirror", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> up(ctx.source()) && mirrored(ctx, e) > 0)
                        .resolve(ctx -> {
                            int amount = ctx.triggerEvents().stream().mapToInt(e -> mirrored(ctx, e)).sum();
                            if (up(ctx.source()) && amount > 0) ctx.inflictDamage(ctx.opponent(), amount);
                        }));
    }

    /** Dommages d'effet que me fait un monstre adverse, sinon 0. */
    private static int mirrored(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.EffectDamage d) || d.player() != ctx.controller()) return 0;
        CardInstance s = ctx.state().card(d.sourceUid());
        if (s == null || !s.data.isMonster()) return 0;
        int who = s.zone() == ZoneType.MONSTER_ZONE ? s.controller() : ctx.controllerWhenItLeftTheField(s);
        return who == ctx.opponent() ? d.amount() : 0;
    }

    /** Monstre détruit au combat alors que ce Serpent l'équipait. */
    private static CardInstance snakeVictim(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()) return null;
        CardInstance dead = ctx.state().card(d.uid()), snake = ctx.source();
        if (dead == null || dead.zone() != ZoneType.GRAVEYARD || ctx.previousCardCounter(dead, "iron_snake" + snake.uid) != 1) return null;
        // encore en place, ou parti parce que le monstre a quitté le Terrain (et non détruit avant lui)
        boolean stillOn = snake.zone() == ZoneType.SPELL_TRAP_ZONE
                || ctx.equipControllerWhenItLeftTheField(snake) >= 0 && !ctx.leftTheFieldEquipped(snake);
        return stillOn ? dead : null;
    }

    private static List<CardInstance> repairable(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> is(c, CHAIN) && c.data.monster().levelAtMost(4)
                && !Filters.hasName(c, "Iron Chain Repairman") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> chainsInGraveyard(EffectContext ctx) {
        return new ArrayList<>(ctx.banishableGraveyardMonsters((c2, c) -> is(c, CHAIN)));
    }

    private static List<CardInstance> teleportable(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> psychic(ctx, c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> overdriven(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> psychic(ctx, c) && c.data.monster().level() == 3 && ctx.canBeSpecialSummoned(c)).toList();
    }
}
