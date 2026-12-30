package com.ygocraft.cards.lval;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.summon.SummonType;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Legacy of the Valiant, lot F (+ cartes Gold Series du lot). */
final class LvalScriptsF {
    private LvalScriptsF() {}

    private static final String SEAL = "atlandis_equip";

    static void register(CardScriptRegistry r) {
        // ZW - Asura Strike
        add(r, 40941889L,
                on("equip_hand", EffectType.IGNITION).fromHand()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && alone(ctx)
                                && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, LvalScriptsF::utopia))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            CardInstance me = ctx.source();
                            if (me.zone() != ZoneType.HAND) return;
                            if (ctx.isStillValidTarget(t) && utopia(ctx, t) && alone(ctx)
                                    && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0) ctx.equipFromHand(me, t, 1000, 0);
                            else ctx.sendToGraveyard(me);
                        }).build(),
                on("equip", EffectType.IGNITION)
                        .condition(ctx -> up(ctx.source()) && alone(ctx) && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && utopia(ctx, c)))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source(), t = ctx.target(0);
                            if (!up(me)) return;
                            if (!ctx.isStillValidTarget(t) || !utopia(ctx, t) || !ctx.equipMonster(me, t)) {
                                ctx.sendToGraveyard(me);
                                return;
                            }
                            ctx.adjustEquipBonus(ctx.state().card(me.uid), 1000, 0);
                        }).build(),
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                rule("all", RestrictionKind.ATTACKS_ALL_MONSTERS, (ctx, c) -> c == ctx.equippedMonster(ctx.source())));

        // Number C101: Silent Honor DARK
        add(r, 12744567L,
                on("take_xyz", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                                && ctx.wasSpecialSummoned(c) && !c.isToken()))
                        .resolve(ctx -> absorb(ctx)),
                on("xyz_reborn", EffectType.TRIGGER).optional().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                                && ctx.materialsWhenItLeftTheField(ctx.source()) > 0)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && arkInGrave(ctx)
                                && ctx.state().player(ctx.controller()).roomForMonster(-1) && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            if (me.zone() != ZoneType.GRAVEYARD || !arkInGrave(ctx)
                                    || !ctx.specialSummon(me, ctx.controller(), ctx.choosePosition(me))) return;
                            CardInstance back = ctx.state().card(me.uid);
                            if (back == null) return;
                            int life = back.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (x, c) -> c.uid == me.uid && c.incarnation() == life);
                            ctx.gainLifePoints(ctx.controller(), ctx.originalAtk(back));
                        }));

        // Number 101: Silent Honor ARK
        add(r, 48739166L,
                on("take_xyz", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(2))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && c.position().isAttack()
                                && ctx.wasSpecialSummoned(c) && !c.isToken()))
                        .resolve(ctx -> absorb(ctx)),
                rule("shield", RestrictionKind.MAY_DETACH_INSTEAD, Filters.self()));

        // Number 39: Utopia Roots
        add(r, 84124261L,
                on("halt_attack", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared && up(ctx.source()))
                        .condition(ctx -> up(ctx.source()) && ctx.attacker() != null)
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            CardInstance foe = ctx.attacker();
                            if (foe == null) return;
                            boolean xyz = foe.data.monster().isXyz();
                            int rank = xyz ? foe.rank() : 0;
                            if (ctx.negateAttack() && xyz && up(ctx.source())) ctx.modifyStats(ctx.source(), 500 * rank, 0);
                        }));

        // Number C69: Heraldry Crest of Horror
        add(r, 11522979L,
                on("wipe_field", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && up(ctx.source())
                                && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent())
                        .condition(ctx -> !opponentCards(ctx).isEmpty())
                        .threatensMonsters((ctx, below) -> !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                        .destroysSpellTraps(ctx -> !ctx.state().player(ctx.opponent()).spellTraps().isEmpty())
                        .resolve(ctx -> ctx.destroyAll(opponentCards(ctx))),
                on("mimic", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && holds(ctx, "Number 69: Heraldry Crest"))
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && c.data.monster().isXyz()))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source(), t = ctx.target(0);
                            if (!up(me) || !ctx.isStillValidTarget(t) || !up(t)) return;
                            int gain = ctx.originalAtk(t);
                            if (gain <= 0) return;
                            ctx.modifyStatsUntil(me, gain, 0, EffectContext.Until.END_OF_TURN);
                            ctx.copyUntilEndPhase(me, t);
                            ctx.gainEffectsThisTurn(me, 11522979L);             // la copie remplace ses effets : il les garde
                        }));

        // Number C92: Heart-eartH Chaos Dragon
        add(r, 47017574L,
                rule("sturdy", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                on("drain_damage", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && up(ctx.source()) && d.player() == ctx.opponent()
                                && d.amount() > 0 && d.sourceUid() >= 0 && ctx.state().card(d.sourceUid()) != null
                                && ctx.state().card(d.sourceUid()).controller() == ctx.controller())
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            int gain = ctx.triggerEvents().stream().mapToInt(e -> e instanceof DuelEvent.BattleDamage d
                                    && d.player() == ctx.opponent() ? d.amount() : 0).sum();
                            if (gain > 0) ctx.gainLifePoints(ctx.controller(), gain);
                        }),
                on("sure_silence", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && holds(ctx, "Number 92: Heart-eartH Dragon") && !faceUpOpponentCards(ctx).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            var seen = faceUpOpponentCards(ctx).stream().collect(Collectors.toMap(c -> c.uid, CardInstance::incarnation));
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                                    (x, c) -> Integer.valueOf(c.incarnation()).equals(seen.get(c.uid)));
                        }));

        // Rank-Down-Magic Numeron Fall
        add(r, 71345905L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .target(Targeting.exactly(1, (ctx, c) -> utopia(ctx, c) && c.data.monster().isXyz() && !downgrades(ctx, c).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !utopia(ctx, t)) return;
                    List<CardInstance> found = downgrades(ctx, t);
                    if (found.isEmpty()) return;
                    CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (!ctx.rankUpSummon(x, t, ctx.choosePosition(x))) return;
                    int uid = x.uid, life = ctx.state().card(uid).incarnation();
                    ctx.watchEvents(Integer.MAX_VALUE, (c2, e) -> {
                        CardInstance m = c2.state().card(uid);
                        if (m == null || m.incarnation() != life || !up(m)) return true;
                        if (e instanceof DuelEvent.AttackDeclared || e instanceof DuelEvent.AttackRedirected) {
                            CardInstance a = c2.attacker(), d = c2.attackTarget();
                            CardInstance foe = a == m ? d : d == m ? a : null;
                            if (foe != null && foe.controller() != m.controller() && !c2.effectsNegated(m)) c2.negateEffectsThisBattlePhase(foe);
                        }
                        return false;
                    });
                }).build());

        // Onomatopaira
        add(r, 6595475L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> !onomato(ctx, null).isEmpty())
                .cost(Cost.sending(Cost.choose("ygocraft.select.hand_to_send",
                        ctx -> ctx.state().player(ctx.controller()).hand().stream().filter(c -> c != ctx.source()).toList(), 1,
                        (ctx, l) -> ctx.sendToGraveyard(l.getFirst()))))
                .resolve(ctx -> {
                    List<CardInstance> found = onomato(ctx, null);
                    if (found.isEmpty()) return;
                    CardInstance first = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
                    List<CardInstance> rest = onomato(ctx, first);
                    List<CardInstance> more = rest.isEmpty() ? List.of() : ctx.select("ygocraft.select.search_deck", rest, 0, 1);
                    ctx.returnToHand(first);
                    more.forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }).build());

        // Release, Reverse, Burst
        add(r, 38777931L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> !setSpellTraps(ctx).isEmpty())
                .destroysSpellTraps(ctx -> !setSpellTraps(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(c -> c.data.name().contains("Utopia") && ctx.canBeTributed(c)).toList(), 1,
                        (ctx, l) -> ctx.tribute(l.getFirst())))
                .resolve(ctx -> ctx.destroyAll(setSpellTraps(ctx))).build());

        // Purge Ray
        add(r, 64161630L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .cost(Cost.choose("ygocraft.select.tribute", ctx -> ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(c -> c.data.monster().isXyz() && c.rank() > 1 && ctx.canBeTributed(c)
                                && !purged(ctx, ctx.race(c), c.rank()).isEmpty()).toList(), 1, (ctx, l) -> {
                            CardInstance t = l.getFirst();
                            ctx.setCostValue(t.rank() * 100 + ctx.race(t).ordinal());
                            ctx.tribute(t);
                        }))
                .resolve(ctx -> {
                    int rank = ctx.costValue() / 100;
                    var race = com.ygocraft.engine.card.MonsterRace.values()[ctx.costValue() % 100];
                    ctx.atEndPhase(hook -> hook.applyOutsideChain(end -> {
                        List<CardInstance> found = purged(end, race, rank);
                        if (found.isEmpty()) return;
                        CardInstance x = end.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                        end.specialSummonFromExtra(x, end.choosePosition(x));
                    }));
                }).build());

        // Dododo Buster
        add(r, 57996334L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> ctx.state().player(ctx.controller()).monsters().isEmpty()
                        && !ctx.state().player(ctx.opponent()).monsters().isEmpty()),
                on("shrink", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.lowerLevelOnField(ctx.source(), 2);
                }),
                on("revive", EffectType.TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE)
                        .condition(ctx -> ctx.state().player(ctx.controller()).roomForMonster(-1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller()
                                && c.data.isMonster() && c.data.name().contains("Dododo")
                                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && ctx.state().player(ctx.controller()).roomForMonster(-1))
                                ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }));

        // Utopia Buster
        add(r, 30341772L, on("activate", EffectType.CARD_ACTIVATION).inflictsDamage(DamageThreat.OPPONENT).threatensMonsters()
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> utopia(ctx, c))
                        && !weakest(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> low = weakest(ctx);
                    if (low.isEmpty()) return;
                    CardInstance t = low.size() == 1 ? low.getFirst() : ctx.select("ygocraft.select.destroy", low, 1, 1).getFirst();
                    int atk = ctx.effectiveAtk(t);
                    if (ctx.destroy(t)) ctx.inflictDamage(ctx.opponent(), atk);
                }).build());

        // Number C9: Chaos Dyson Sphere
        add(r, 32559361L,
                on("dyson_swallow", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && foeInBattle(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance foe = foeInBattle(ctx);
                            if (foe != null) ctx.attachMaterial(foe, ctx.source());
                        }),
                on("dyson_burst", EffectType.IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> up(ctx.source()) && !ctx.source().overlayUnits().isEmpty())
                        .resolve(ctx -> {
                            if (up(ctx.source())) ctx.inflictDamage(ctx.opponent(), 300 * ctx.overlayCount(ctx.source()));
                        }),
                on("dyson_nova", EffectType.IGNITION).oncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> up(ctx.source()) && holds(ctx, "Number 9: Dyson Sphere"))
                        .cost(Cost.chooseUpTo("ygocraft.select.detach", ctx -> List.copyOf(ctx.source().overlayUnits()), 99,
                                (ctx, chosen) -> {
                                    ctx.setCostValue(chosen.size());
                                    chosen.forEach(ctx::detachMaterial);
                                }))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 800 * ctx.costValue())));

        // Number 13: Embodiment of Crime / Number 31: Embodiment of Punishment
        embodiment(r, 69058960L, "Number 31: Embodiment of Punishment");
        embodiment(r, 95442074L, "Number 13: Embodiment of Crime");

        // Number 82: Heartlandraco
        add(r, 31437713L,
                rule("veil", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c == ctx.source()
                        && ctx.state().player(ctx.controller()).spellTraps().stream()
                                .anyMatch(s -> s.isFaceUp() && ctx.isSpellCard(s))),
                on("go_direct", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().turnPlayer() == ctx.controller()
                                && ctx.state().phase() == Phase.MAIN1 && ctx.canStillEnterBattlePhase()
                                && !ctx.hasDirectAttack(ctx.source()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            int me = ctx.source().uid, life = ctx.source().incarnation();
                            ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (x, c) -> c.uid == me && c.incarnation() == life);
                            ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (x, c) -> c.uid != me || c.incarnation() != life);
                        }));

        // Rank-Up-Magic Argent Chaos Force
        add(r, 94220427L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()
                                && c.data.monster().isXyz() && c.rank() >= 5 && !upgrades(ctx, c).isEmpty()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t) || t.controller() != ctx.controller() || t.rank() < 5) return;
                            List<CardInstance> found = upgrades(ctx, t);
                            if (found.isEmpty()) return;
                            CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.rankUpSummon(x, t, ctx.choosePosition(x));
                            ctx.setCardCounter(x, "argent", ctx.source().uid + 1);   // « tant qu'au Cimetière » : pas sa propre Invocation
                        }),
                on("argent_back", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> {
                            if (ctx.source().zone() != ZoneType.GRAVEYARD || !(e instanceof DuelEvent.Summoned s) || !s.type().isSpecial()) return false;
                            CardInstance m = ctx.state().card(s.uid());
                            return m != null && ctx.cardCounter(m, "argent") != ctx.source().uid + 1 && up(m) && m.controller() == ctx.controller() && m.data.monster().isXyz() && m.rank() >= 5;
                        })
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.usedOncePerDuel("argent_chaos"))
                        .cost(Cost.of(ctx -> !ctx.usedOncePerDuel("argent_chaos"), ctx -> ctx.markUsedOncePerDuel("argent_chaos")))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source());
                        }));

        // Gagaga Academy Emergency Network
        add(r, 21715135L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().isEmpty()
                        && !ctx.state().player(ctx.opponent()).monsters().isEmpty() && !gagaga(ctx).isEmpty()
                        && ctx.state().player(ctx.controller()).roomForMonster(-1)
                        && !ctx.nonXyzSpecialSummonedThisTurn(ctx.controller()))
                .cost(Cost.of(ctx -> !ctx.nonXyzSpecialSummonedThisTurn(ctx.controller()),
                        ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_SPECIAL_SUMMONS_ONLY_XYZ, (x, c) -> false)))
                .resolve(ctx -> {
                    var me = ctx.state().player(ctx.controller());
                    List<CardInstance> found = gagaga(ctx);
                    if (found.isEmpty() || !me.roomForMonster(-1)) return;
                    CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(x, ctx.controller(), ctx.choosePosition(x));
                    ctx.shuffleDeck(ctx.controller());
                }).build());

        // Number C6: Chronomaly Chaos Atlandis
        add(r, 6387204L,
                on("atlandis_seal", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent() && !c.isToken()))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source(), t = ctx.target(0);
                            ctx.preventAllDamageTo(ctx.opponent(), ctx.state().turnNumber());
                            if (!up(me) || !ctx.isStillValidTarget(t) || t.zone() != ZoneType.MONSTER_ZONE || !ctx.equipMonster(t, me)) return;
                            CardInstance eq = ctx.state().card(t.uid);
                            ctx.adjustEquipBonus(eq, 1000, 0);
                            ctx.setCardCounter(eq, SEAL, 1);
                        }),
                on("atlandis_doom", EffectType.IGNITION)
                        .condition(ctx -> up(ctx.source()) && holds(ctx, "Number 6: Chronomaly Atlandis")
                                && ctx.state().player(ctx.opponent()).lifePoints() != 100)
                        .cost(Cost.sending(Cost.detachAnd(3, ctx -> !sealed(ctx).isEmpty(), ctx -> {
                            sealed(ctx).forEach(ctx::sendToGraveyard);
                        }), ctx -> sealed(ctx)))
                        .resolve(ctx -> {
                            ctx.setLifePoints(ctx.opponent(), 100);
                            ctx.preventAllDamageTo(ctx.opponent(), ctx.state().turnNumber());
                        }));
    }

    // ------------------------------------------------------------------ aides

    private static void embodiment(CardScriptRegistry r, long id, String partner) {
        add(r, id,
                on("punish_lure", EffectType.QUICK).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            CardInstance me = ctx.source();
                            List<CardInstance> foes = List.copyOf(ctx.state().player(ctx.opponent()).monsters());
                            foes.forEach(c -> ctx.changePosition(c, BattlePosition.FACE_UP_ATTACK));
                            var seen = ctx.state().player(ctx.opponent()).monsters().stream()
                                    .collect(Collectors.toMap(c -> c.uid, CardInstance::incarnation));
                            CardFilter them = (x, c) -> Integer.valueOf(c.incarnation()).equals(seen.get(c.uid));
                            ctx.restrictThisTurn(RestrictionKind.MUST_ATTACK, them);
                            if (!up(me)) return;
                            int uid = me.uid, life = me.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.LURE, (x, c) -> c.uid == uid && c.incarnation() == life);
                            ctx.restrictThisTurn(RestrictionKind.LURED, them);
                        }),
                rule("armor", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> paired(ctx, c, partner)),
                rule("armor_effect", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, (ctx, c) -> paired(ctx, c, partner)),
                rule("mirror", RestrictionKind.REFLECT_BATTLE_DAMAGE, (ctx, c) -> c == ctx.source() && ctx.attackTarget() == c
                        && controls(ctx, partner)));
    }

    private static boolean controls(EffectContext ctx, String name) {
        return ctx.state().player(ctx.controller()).monsters().stream().anyMatch(m -> m.isFaceUp() && m.data.name().equals(name));
    }

    private static boolean paired(EffectContext ctx, CardInstance c, String partner) {
        return c == ctx.source() && !c.overlayUnits().isEmpty() && controls(ctx, partner);
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean utopia(EffectContext ctx, CardInstance c) {
        return up(c) && c.controller() == ctx.controller() && c.data.name().contains("Utopia");
    }

    /** « You can only control 1 "ZW - Asura Strike" ». */
    private static boolean alone(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return Stream.concat(p.monsters().stream(), p.spellTraps().stream())
                .noneMatch(c -> c != ctx.source() && c.isFaceUp() && c.data.id() == 40941889L);
    }

    private static boolean holds(EffectContext ctx, String name) {
        return ctx.source().overlayUnits().stream().anyMatch(u -> u.data.name().equals(name));
    }

    private static void absorb(EffectContext ctx) {
        CardInstance me = ctx.source(), t = ctx.target(0);
        if (up(me) && ctx.isStillValidTarget(t) && t.zone() == ZoneType.MONSTER_ZONE && !t.isToken()) ctx.attachMaterial(t, me);
    }

    private static boolean arkInGrave(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().anyMatch(c -> c.data.name().equals("Number 101: Silent Honor ARK"));
    }

    private static List<CardInstance> opponentCards(EffectContext ctx) {
        var p = ctx.state().player(ctx.opponent());   // spellTraps() contient le Terrain et les Pièges-Monstres
        return Stream.concat(p.monsters().stream(), p.spellTraps().stream()).distinct().toList();
    }

    private static List<CardInstance> faceUpOpponentCards(EffectContext ctx) {
        return opponentCards(ctx).stream().filter(CardInstance::isFaceUp).toList();
    }

    private static List<CardInstance> setSpellTraps(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).spellTraps().stream().filter(c -> !c.isFaceUp()).toList();
    }


    /** « "Utopia" monster with a lower Rank … by using it as the Xyz Material ». */
    private static List<CardInstance> downgrades(EffectContext ctx, CardInstance base) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(x -> x.data.isMonster() && x.data.monster().isXyz() && x.data.name().contains("Utopia") && x.rank() < base.rank()
                        && ctx.rankUpSummonable(x, base))
                .toList();
    }

    private static List<CardInstance> upgrades(EffectContext ctx, CardInstance base) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(x -> x.data.isMonster() && x.data.monster().isXyz() && x.rank() == base.rank() + 1
                        && (x.data.name().matches("Number C\\d.*") || x.data.name().startsWith("CXyz"))
                        && ctx.rankUpSummonable(x, base))
                .toList();
    }

    private static final List<String> ONOMATO = List.of("Zubaba", "Gagaga", "Gogogo", "Dododo");

    /** Les monstres du Deck encore prenables ({@code taken} : la catégorie déjà prise est exclue). */
    private static List<CardInstance> onomato(EffectContext ctx, CardInstance taken) {
        Set<String> used = taken == null ? Set.of() : ONOMATO.stream().filter(taken.data.name()::contains).collect(Collectors.toSet());
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c != taken && c.data.isMonster()
                        && ONOMATO.stream().anyMatch(a -> c.data.name().contains(a) && !used.contains(a)))
                .toList();
    }

    private static List<CardInstance> purged(EffectContext ctx, com.ygocraft.engine.card.MonsterRace race, int rank) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(x -> x.data.isMonster() && x.data.monster().isXyz() && x.data.name().startsWith("Number")
                        && x.rank() == rank - 1 && x.data.monster().race() == race && ctx.canBeSpecialSummonedFromExtra(x))
                .toList();
    }

    private static List<CardInstance> weakest(EffectContext ctx) {
        List<CardInstance> up = ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList();
        int min = up.stream().mapToInt(ctx::effectiveAtk).min().orElse(0);
        return up.stream().filter(c -> ctx.effectiveAtk(c) == min).toList();
    }

    private static List<CardInstance> gagaga(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> c.data.isMonster() && c.data.name().contains("Gagaga") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static CardInstance foeInBattle(EffectContext ctx) {
        CardInstance a = ctx.attacker(), d = ctx.attackTarget(), me = ctx.source();
        CardInstance foe = a == me ? d : d == me ? a : null;
        return up(me) && foe != null && foe.controller() == ctx.opponent() && !foe.isToken() ? foe : null;
    }

    /** Monstres « Number » équipés par l'effet de Chaos Atlandis. */
    private static List<CardInstance> sealed(EffectContext ctx) {
        CardInstance me = ctx.source();
        return new ArrayList<>(ctx.state().player(ctx.controller()).spellTraps().stream()
                .filter(c -> c.data.isMonster() && c.data.name().startsWith("Number") && ctx.equippedMonster(c) == me
                        && ctx.cardCounter(c, SEAL) == 1).toList());
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f).build();
    }

    private static void add(CardScriptRegistry r, long id, Object... effects) {
        r.register(SimpleScript.of(id, Stream.of(effects)
                .map(e -> e instanceof EffectDefinition d ? d : ((EffectDefinition.Builder) e).build())
                .toArray(EffectDefinition[]::new)));
    }
}
