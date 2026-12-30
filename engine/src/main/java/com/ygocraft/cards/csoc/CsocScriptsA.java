package com.ygocraft.cards.csoc;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.csoc.CsocScripts.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** CSOC, lot A : les « Morphtronic » (effet selon la position de combat), leurs Magies / Pièges et les Gadgets de la série. */
final class CsocScriptsA {
    private CsocScriptsA() {}

    private static final String MORPH = "Morphtronic";
    /** Compteurs Morphe (affichés « Compteurs : N »). */
    static final String COUNTER = com.ygocraft.cards.crv.CrvScriptsE.COUNTER;
    private static final String ENGINE_STANDBY = "engine_standby", STRUCK = "striker_turn";

    static void register(CardScriptRegistry r) {
        monsters(r);
        others(r);
        spellsAndTraps(r);
    }

    private static boolean attackMode(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.position() == BattlePosition.FACE_UP_ATTACK; }

    private static boolean defenseMode(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.position() == BattlePosition.FACE_UP_DEFENSE; }

    private static boolean morph(CardInstance c) { return is(c, MORPH); }

    private static List<CardInstance> ownMorphs(EffectContext ctx) { return mine(ctx, CsocScriptsA::morph); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean smallMorph(EffectContext ctx, CardInstance c) {
        return morph(c) && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c);
    }

    private static List<CardInstance> top(EffectContext ctx, int n) { return me(ctx).deck().stream().limit(n).toList(); }

    private static void monsters(CardScriptRegistry r) {
        // Morphtronic Celfon
        add(r, 93542102L,
                on("morph_call", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> attackMode(ctx.source()) && room(ctx) && !me(ctx).deck().isEmpty())
                        .resolve(ctx -> {
                            int die = ctx.rollDie();
                            ctx.andThen(next -> {                          // le choix vient après le dé
                                List<CardInstance> seen = top(next, die);
                                List<CardInstance> hits = room(next) ? seen.stream().filter(c -> smallMorph(next, c)).toList() : List.of();
                                CardInstance pick = hits.isEmpty() ? null
                                        : next.selectRevealed("ygocraft.select.special_summon", hits, 1, 1).getFirst();
                                BattlePosition pos = pick == null ? null : next.choosePosition(pick);
                                seen.forEach(next::reveal);
                                if (pick != null) next.specialSummon(pick, next.controller(), pos);
                                next.shuffleDeck(next.controller());
                            });
                        }),
                on("morph_peek", IGNITION).oncePerTurn()
                        .condition(ctx -> defenseMode(ctx.source()) && !me(ctx).deck().isEmpty())
                        .resolve(ctx -> {
                            int die = ctx.rollDie();
                            ctx.andThen(next -> next.selectRevealed("ygocraft.select.look_at", top(next, die), 0, 1));
                        }));

        // Morphtronic Magnen
        add(r, 29947751L,
                rule("magnen_attack", RestrictionKind.ONLY_ATTACKS_HIGHEST_ATK, (ctx, c) -> c == ctx.source() && attackMode(c)),
                rule("magnen_wall", RestrictionKind.MUST_BE_ATTACKED, (ctx, c) -> c == ctx.source() && defenseMode(c)));

        // Morphtronic Datatron
        add(r, 66331855L,
                on("morph_tribute", IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> attackMode(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream().filter(ctx::canBeTributed).toList(), 1,
                                (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 600)),
                on("morph_shot", IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> defenseMode(ctx.source()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 300)));

        // Morphtronic Boomboxen
        add(r, 92720564L,
                rule("boom_twice", RestrictionKind.SECOND_ATTACK, (ctx, c) -> c == ctx.source() && attackMode(c)),
                on("boom_block", TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.AttackDeclared a) || !defenseMode(ctx.source()) || a.targetUid() <= 0) return false;
                            CardInstance t = ctx.state().card(a.targetUid());
                            return t != null && t.controller() == ctx.controller() && monsterUp(t) && morph(t);
                        })
                        .resolve(EffectContext::negateAttack));

        // Morphtronic Cameran
        add(r, 28124263L,
                on("camera_call", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> diedInBattleAnywhere(ctx, e) && ctx.battleDestructionPosition(ctx.source()) == BattlePosition.FACE_UP_ATTACK)
                        .condition(ctx -> room(ctx) && !cameraCandidates(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = cameraCandidates(ctx);
                            if (!room(ctx) || found.isEmpty()) return;
                            CardInstance pick = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(pick, ctx.controller(), ctx.choosePosition(pick));
                        }),
                rule("camera_shield", RestrictionKind.CANNOT_BE_TARGETED,
                        (ctx, c) -> defenseMode(ctx.source()) && monsterUp(c) && morph(c)));

        // Morphtronic Radion
        add(r, 55119278L,
                on("radio", CONTINUOUS).scalingAura((ctx, c) -> ownMonster(ctx, c) && morph(c),
                        ctx -> attackMode(ctx.source()) ? 800 : 0, ctx -> defenseMode(ctx.source()) ? 1000 : 0));

        // Morphtronic Clocken
        add(r, 91607976L,
                on("clock_atk", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> attackMode(ctx.source()) ? 500 * ctx.cardCounter(ctx.source(), COUNTER) : 0, ctx -> 0),
                on("morph_count", IGNITION).oncePerTurn()
                        .condition(ctx -> defenseMode(ctx.source()))
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source())) ctx.setCardCounter(ctx.source(), COUNTER, ctx.cardCounter(ctx.source(), COUNTER) + 1);
                        }),
                on("morph_burst", IGNITION).inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> defenseMode(ctx.source()) && ctx.cardCounter(ctx.source(), COUNTER) > 0)
                        .cost(Cost.tributing(Cost.of(ctx -> monsterUp(ctx.source()), ctx -> {
                            ctx.setCostValue(ctx.cardCounter(ctx.source(), COUNTER));
                            ctx.tribute(ctx.source());
                        })))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000 * ctx.costValue())));
    }

    /** Détruite au combat, où qu'elle soit ensuite. */
    private static boolean diedInBattleAnywhere(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid;
    }

    private static List<CardInstance> cameraCandidates(EffectContext ctx) {
        return java.util.stream.Stream.concat(me(ctx).hand().stream(), me(ctx).graveyard().stream())
                .filter(c -> smallMorph(ctx, c) && !Filters.hasName(c, "Morphtronic Cameran")).toList();
    }

    private static void others(CardScriptRegistry r) {
        // Gadget Hauler
        add(r, 28002611L,
                on("haul", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()))
                        .cost(Cost.sending(Cost.chooseUpTo("ygocraft.select.hand_to_send", ctx -> me(ctx).hand().stream().filter(CsocScriptsA::morph).toList(),
                                60, (ctx, chosen) -> {
                                    ctx.setCostValue(chosen.size());
                                    chosen.forEach(ctx::sendToGraveyard);
                                })))
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.modifyStats(ctx.source(), 800 * ctx.costValue(), 0); }));

        // Gadget Driver
        add(r, 54497620L,
                on("drive", QUICK).fromHand()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND)
                        .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .target(Targeting.upTo(5, (ctx, c) -> ownMonster(ctx, c) && morph(c)))
                        .resolve(ctx -> ctx.targets().stream().filter(t -> ctx.isStillValidTarget(t) && t.isFaceUp()).toList()
                                .forEach(t -> ctx.changePosition(t, flipped(t)))));

        // Search Striker
        add(r, 80885324L,
                on("strike", TRIGGER).optional().allowedInDamageStep().threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START
                                && ctx.attacker() == ctx.source() && ctx.attackTarget() != null
                                && ctx.attackTarget().position() == BattlePosition.FACE_DOWN_DEFENSE)
                        .resolve(ctx -> {
                            CardInstance t = ctx.attackTarget();
                            if (t == null || t.position() != BattlePosition.FACE_DOWN_DEFENSE) return;
                            if (ctx.destroy(t)) ctx.setCardCounter(ctx.source(), STRUCK, ctx.state().turnNumber());
                        }),
                on("strike_rest", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END
                                && ctx.source().zone() == ZoneType.MONSTER_ZONE
                                && ctx.cardCounter(ctx.source(), STRUCK) == ctx.state().turnNumber())
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (!monsterUp(self)) return;
                            ctx.changePosition(self, BattlePosition.FACE_UP_DEFENSE);
                            ctx.lockPositionUntilTurn(self, ctx.state().turnNumber() + 2);
                        }));

        // Pursuit Chaser
        add(r, 27870033L,
                on("chase", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || !monsterUp(ctx.source())) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            BattlePosition pos = c == null ? null : ctx.battleDestructionPosition(c);
                            return pos != null && pos.isDefense() && c.zone() == ZoneType.GRAVEYARD;
                        })
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500)));
    }

    private static BattlePosition flipped(CardInstance c) {
        return c.position().isAttack() ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK;
    }

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Morphtronic Accelerator
        CardFilter onField = Filters.monsterOnField().or(Filters.spellTrapOnField()).and(Filters.notSelf());
        add(r, 44424095L,
                on("activate", CARD_ACTIVATION).destroysTargets().threatensMonsters().drawsCards()
                        .destroysSpellTraps(ctx -> true)
                        .cost(Cost.choose("ygocraft.select.morphtronic_return", ctx -> me(ctx).hand().stream().filter(CsocScriptsA::morph).toList(),
                                1, (ctx, chosen) -> chosen.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner))))
                        .target(Targeting.exactly(1, onField))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.destroy(t)) ctx.draw(ctx.controller(), 1);
                        }));

        // Morphtronic Cord
        CardFilter morphMonster = (ctx, c) -> monsterUp(c) && morph(c);
        add(r, 70423794L, List.of(MrdScripts.equipActivation(morphMonster, 0, 0), LobScripts.equipOnlyTo(morphMonster),
                on("cord", TRIGGER).destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return e instanceof DuelEvent.PositionChanged p && m != null && p.uid() == m.uid && p.from() != null;
                        })
                        .resolve(ctx -> {
                            List<CardInstance> all = ctx.state().allCards().stream().filter(c -> Filters.spellTrapOnField().test(ctx, c)).toList();
                            if (!all.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy_spell_trap", all, 1, 1).getFirst());
                        }).build()));

        // Morphtronic Engine — la 2e Standby Phase est comptée par un observateur.
        CardFilter level3 = (ctx, c) -> monsterUp(c) && morph(c) && ctx.level(c) == 3;
        add(r, 7817703L, List.of(MrdScripts.equipActivation(level3, 0, 0), LobScripts.equipOnlyTo(level3),
                on("boost", CONTINUOUS).scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()),
                        ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            return m == null ? 0 : ctx.originalAtk(m);
                        }, ctx -> 0).build(),
                on("standby_count", CONTINUOUS).onEvent((ctx, e) -> {
                    if (myPhase(ctx, e, Phase.STANDBY))
                        ctx.setCardCounter(ctx.source(), ENGINE_STANDBY, ctx.cardCounter(ctx.source(), ENGINE_STANDBY) + 1);
                }).build(),
                on("overheat", TRIGGER).inflictsDamage(DamageThreat.CONTROLLER).destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> myPhase(ctx, e, Phase.STANDBY) && up(ctx.source())
                                && ctx.cardCounter(ctx.source(), ENGINE_STANDBY) >= 2)
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            int damage = m == null ? 0 : ctx.originalAtk(m);
                            ctx.destroy(ctx.source());
                            if (damage > 0) ctx.inflictDamage(ctx.controller(), damage);
                        }).build()));

        // Morphtransition
        add(r, 92890308L,
                on("activate", CARD_ACTIVATION)
                        .condition(ctx -> MrdScripts.opponentJustAttacked(ctx) && ctx.attackTarget() != null
                                && ownMonster(ctx, ctx.attackTarget()) && morph(ctx.attackTarget()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.attackTarget();
                            if (t == null || !ctx.negateAttack()) return;
                            if (monsterUp(t)) ctx.changePosition(t, flipped(t));
                        }));

        // Morphtronic Monitron
        add(r, 28284902L,
                on("activate", CARD_ACTIVATION),
                on("monitor", TRIGGER).optional()
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.Summoned s && turnable(ctx.state().card(s.uid())))
                        .resolve(ctx -> {
                            List<CardInstance> summoned = ctx.triggerEvents().stream()
                                    .filter(e -> e instanceof DuelEvent.Summoned).map(e -> ctx.state().card(((DuelEvent.Summoned) e).uid()))
                                    .filter(CsocScriptsA::turnable).toList();
                            if (!up(ctx.source()) || summoned.isEmpty()) return;
                            CardInstance t = summoned.size() == 1 ? summoned.getFirst()
                                    : ctx.select("ygocraft.select.target", summoned, 1, 1).getFirst();
                            ctx.changePosition(t, BattlePosition.FACE_UP_DEFENSE);
                        }));
    }

    private static boolean turnable(CardInstance c) { return c != null && attackMode(c) && morph(c); }
}
