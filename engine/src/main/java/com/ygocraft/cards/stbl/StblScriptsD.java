package com.ygocraft.cards.stbl;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Starstrike Blast, lot D (avec les cartes DT04, YDT1 et JMPS6) : Watt, Genex Ally, Neo Flamvell. */
final class StblScriptsD {
    private StblScriptsD() {}

    private static final String GENEX_COUNTER = "shown_genex";

    static void register(CardScriptRegistry r) {
        watt(r);
        genex(r);
        flamvell(r);
        others(r);
    }

    // ------------------------------------------------------------------ filtres

    private static boolean watt(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Watt"); }

    private static boolean genex(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Genex"); }

    private static boolean flamvell(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Flamvell"); }

    private static boolean mine(EffectContext ctx, CardInstance c) { return c.controller() == ctx.controller(); }

    private static boolean inOppGrave(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent();
    }

    private static boolean onField(CardInstance c) { return c.zone().isOnField(); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static EffectDefinition.Builder selfAtk(java.util.function.ToIntFunction<EffectContext> bonus) {
        return on("atk", CONTINUOUS).scalingAura(Filters.self(), bonus, ctx -> 0);
    }

    private static List<String> attributeOptions() {
        return Arrays.stream(Attribute.values()).map(a -> "ygocraft.attribute." + a.name().toLowerCase(Locale.ROOT)).toList();
    }

    /** « This card inflicts battle damage » : par le monstre {@code by} à l'adversaire du contrôleur. */
    private static boolean damagedFoe(EffectContext ctx, DuelEvent e, CardInstance by) {
        return e instanceof DuelEvent.BattleDamage b && by != null && b.sourceUid() == by.uid && b.player() == ctx.opponent()
                && b.amount() > 0;
    }

    /** Activation d'une Magie d'Équipement : cible 1 monstre face recto accepté, puis s'équipe. */
    private static EffectDefinition.Builder equip(CardFilter f, int atk) {
        return on("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && f.test(ctx, c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0), s = ctx.source();
                    if (s.zone().isOnField() && s.isFaceUp() && ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.equip(s, t, atk, 0);
                });
    }

    // ------------------------------------------------------------------ Watt

    private static void watt(CardScriptRegistry r) {
        // Wattkiwi
        add(r, 24996659L, rule("shield", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                (ctx, c) -> c == ctx.attacker() && mine(ctx, c) && watt(c)));

        // Watthopper
        CardFilter otherWatt = (ctx, c) -> c != ctx.source() && monsterUp(c) && mine(ctx, c) && watt(c);
        add(r, 61380658L,
                rule("no_attack", RestrictionKind.CANNOT_BE_ATTACK_TARGET, otherWatt),
                rule("no_target", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, otherWatt));

        // Wattdragonfly
        CardFilter anyWatt = (ctx, c) -> watt(c);
        add(r, 97885363L, on("summon", TRIGGER).optional().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.destroyedBy(ctx.source()) == ctx.opponent()
                        && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.controller())
                .condition(ctx -> canSummonFromDeck(ctx, anyWatt))
                .resolve(ctx -> summonFromDeck(ctx, anyWatt)));

        // Wattsquirrel : le monstre combattu perd ses effets après le calcul, même parti au Cimetière
        add(r, 23274061L,
                rule("twice", RestrictionKind.SECOND_ATTACK, Filters.self()),
                on("nullify", CONTINUOUS).onEvent(EventListener.alsoJustSentToGraveyard((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PhaseChanged p)) return;
                    if (p.timing() == DamageStepTiming.BEFORE_CALCULATION) {
                        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
                        CardInstance foe = a == ctx.source() ? t : t == ctx.source() ? a : null;
                        ctx.setCardCounter(ctx.source(), "squirrel", foe != null ? foe.uid + 1 : 0);
                    } else if (p.timing() == DamageStepTiming.AFTER_CALCULATION) {
                        int uid = Math.max(ctx.cardCounter(ctx.source(), "squirrel"), ctx.previousCardCounter(ctx.source(), "squirrel"));
                        CardInstance foe = uid == 0 ? null : ctx.state().card(uid - 1);
                        if (foe != null) ctx.negateEffectsAnywhere(foe);
                    }
                })));

        // Wattcastle
        add(r, 58924378L,
                on("activate", CARD_ACTIVATION),
                on("drain", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.PhaseChanged p) || p.timing() != DamageStepTiming.AFTER_CALCULATION) return;
                    int[] battle = ctx.lastBattle();
                    if (battle == null || battle[1] < 0) return;
                    CardInstance a = ctx.state().card(battle[0]), t = ctx.state().card(battle[1]);
                    if (a != null && t != null && watt(t) && a.zone() == ZoneType.MONSTER_ZONE) ctx.modifyStats(a, -1000, 0);
                }));

        // Wattjustment
        add(r, 84428023L,
                equip((ctx, c) -> ctx.race(c) == MonsterRace.THUNDER && ctx.level(c) >= 1 && ctx.levelAtMost(c, 3), 800),
                rule("negate", RestrictionKind.NEGATES_EFFECTS, (ctx, c) -> c == ctx.equippedMonster(ctx.source())),
                on("draw", TRIGGER).drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> damagedFoe(ctx, e, ctx.equippedMonster(ctx.source())))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Wattkeeper
        add(r, 32061744L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && watt(c)
                        && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || me(ctx).freeMonsterZone() < 0 || !ctx.canBeSpecialSummoned(t)) return;
                    if (ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t)))
                        ctx.destroyAtEndPhaseOfTurn(ctx.state().card(t.uid), ctx.state().turnNumber());
                }));
    }

    // ------------------------------------------------------------------ Genex Ally

    /** « discard 1 card to activate one of its effects » : un effet par tour pour les trois. */
    private static EffectDefinition.Builder triarm(String key, Attribute a) {
        return on(key, IGNITION)
                .condition(ctx -> monsterUp(ctx.source()) && ctx.synchroUsedAttribute(ctx.source(), a) && !ctx.usedThisTurn("triarm"))
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, chosen) -> {
                    ctx.markUsedThisTurn("triarm");
                    chosen.forEach(ctx::discard);
                }));
    }

    /** « Send 1 face-up [Attribute] "Genex" monster you control to the GY ». */
    private static Cost sendGenex(Attribute a) {
        return Cost.sending(Cost.choose("ygocraft.select.send_field", ctx -> me(ctx).monsters().stream()
                        .filter(c -> c.isFaceUp() && genex(c) && ctx.hasAttribute(c, a)).toList(), 1,
                (ctx, chosen) -> chosen.forEach(ctx::sendToGraveyard)));
    }

    private static void genex(CardScriptRegistry r) {
        // Genex Ally Duradark
        add(r, 68450517L, on("destroy", IGNITION).oncePerTurn().destroysTargets().threatensMonsters()
                .condition(ctx -> monsterUp(ctx.source()) && ctx.source().attacksThisTurn() == 0)
                .cost(Cost.of(ctx -> true, ctx -> ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber())))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()
                        && c.position() == BattlePosition.FACE_UP_ATTACK && ctx.hasAttribute(c, ctx.attribute(ctx.source()))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.destroy(t);
                }));

        // Genex Ally Axel
        CardFilter lowMachine = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && ctx.race(c) == MonsterRace.MACHINE && c.data.monster().levelAtMost(4) && ctx.canBeSpecialSummoned(c);
        add(r, 66165755L, on("revive", IGNITION).oncePerTurn().specialSummons()
                .condition(ctx -> monsterUp(ctx.source()) && me(ctx).freeMonsterZone() >= 0)
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand(), 1, (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .target(Targeting.exactly(1, lowMachine))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || me(ctx).freeMonsterZone() < 0 || !ctx.canBeSpecialSummoned(t)) return;
                    if (!ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    CardInstance back = ctx.state().card(t.uid);
                    int life = back.incarnation();
                    ctx.modifyStatsUntil(back, Math.max(0, ctx.effectiveAtk(back)), 0, EffectContext.Until.END_OF_TURN);
                    ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK_DIRECTLY, (x, c) -> c.uid == back.uid && c.incarnation() == life);
                    ctx.atEndPhase(x -> {
                        CardInstance c = x.state().card(back.uid);
                        if (c != null && c.zone() == ZoneType.MONSTER_ZONE && c.incarnation() == life) x.banish(c);
                    });
                }));

        // Genex Ally Remote
        add(r, 57238939L, on("rename", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c)
                        && (c.data.monster().isTuner() || ctx.cardCounter(c, EffectContext.TUNER_COUNTER) > 0)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.renameThisTurn(t, "Genex Controller");
                }));

        // Genex Ally Powercell
        add(r, 94622638L, on("aura", CONTINUOUS).aura(new StatAura((ctx, c) -> c != ctx.source() && monsterUp(c) && mine(ctx, c)
                && ctx.hasAttribute(c, ctx.attribute(ctx.source())), 500, 0)));

        // Genex Ally Changer
        add(r, 20127343L, on("change", IGNITION).oncePerTurn()
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.declaring("ygocraft.select.declare_attribute", ctx -> attributeOptions()))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.changeAttribute(t, Attribute.values()[ctx.costValue()], true);
                }));

        // Genex Ally Chemistrer
        add(r, 38049541L, on("change", QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND)
                .cost(Cost.declaring(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.discard(ctx.source())),
                        "ygocraft.select.declare_attribute", ctx -> attributeOptions()))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && mine(ctx, c) && genex(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.changeAttribute(t, Attribute.values()[ctx.costValue()], false);
                }));

        // Genex Ally Volcannon : le Niveau est lu avant la destruction
        add(r, 56511382L, on("burn", IGNITION).oncePerTurn().destroysTargets().threatensMonsters()
                .inflictsDamage(DamageThreat.OPPONENT)
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(sendGenex(Attribute.FIRE))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t)) return;
                    int level = ctx.level(t);
                    if (ctx.destroy(t) && level > 0) ctx.inflictDamage(ctx.opponent(), 400 * level);
                }));

        // Genex Ally Solid
        add(r, 83500096L, on("draw", IGNITION).oncePerTurn().drawsCards()
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(sendGenex(Attribute.WATER))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)));

        // Genex Ally Triarm
        add(r, 17760003L,
                triarm("wind", Attribute.WIND)
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.synchroUsedAttribute(ctx.source(), Attribute.WIND)
                                && !ctx.usedThisTurn("triarm") && !ctx.state().player(ctx.opponent()).hand().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                            if (!hand.isEmpty()) ctx.sendToGraveyard(hand.get(ctx.randomIndex(hand.size())));
                        }),
                triarm("water", Attribute.WATER).destroysTargets()
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.destroy(t);
                        }),
                triarm("dark", Attribute.DARK).destroysTargets().threatensMonsters().drawsCards()
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && ctx.hasAttribute(c, Attribute.LIGHT)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && monsterUp(t) && ctx.destroy(t)) ctx.draw(ctx.controller(), 1);
                        }));

        // Genex Ally Birdman
        CardFilter returnable = (ctx, c) -> monsterUp(c) && mine(ctx, c);
        add(r, 64034255L, on("summon", IGNITION).fromHand().specialSummons()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.choose("ygocraft.select.return_hand", ctx -> me(ctx).monsters().stream()
                                .filter(c -> returnable.test(ctx, c)).toList(), 1,
                        (ctx, chosen) -> {
                            ctx.setCostValue(ctx.hasAttribute(chosen.getFirst(), Attribute.WIND) ? 1 : 0);
                            chosen.forEach(ctx::returnToHand);
                        }))
                .resolve(ctx -> {
                    CardInstance s = ctx.source();
                    if (s.zone() != ZoneType.HAND || me(ctx).freeMonsterZone() < 0 || !ctx.canBeSpecialSummoned(s)) return;
                    if (!ctx.specialSummon(s, ctx.controller(), ctx.choosePosition(s))) return;
                    CardInstance back = ctx.state().card(s.uid);
                    ctx.banishWhenItLeaves(back);
                    if (ctx.costValue() == 1) ctx.modifyStats(back, 500, 0);
                }));

        // Genex Ally Bellflame
        add(r, 91438994L,
                on("count", CONTINUOUS).onEvent(EventListener.batch((ctx, events) -> {
                    boolean sent = false, banished = false;
                    for (DuelEvent e : events) {
                        if (!(e instanceof DuelEvent.CardMoved m)) continue;
                        CardInstance c = ctx.state().card(m.uid());
                        if (c == null || c == ctx.source()) continue;
                        if (m.from() == ZoneType.MONSTER_ZONE && m.to() == ZoneType.GRAVEYARD
                                && ctx.controllerWhenItLeftTheField(c) == ctx.controller()) sent = true;
                        if (m.from() == ZoneType.GRAVEYARD && m.to() == ZoneType.BANISHED && c.owner == ctx.opponent()) banished = true;
                    }
                    int gained = (sent ? 1 : 0) + (banished ? 2 : 0);
                    if (gained > 0) ctx.setCardCounter(ctx.source(), GENEX_COUNTER, ctx.cardCounter(ctx.source(), GENEX_COUNTER) + gained);
                })),
                selfAtk(ctx -> 100 * ctx.state().allCards().stream().filter(StblScriptsD::onField)
                        .mapToInt(c -> ctx.cardCounter(c, GENEX_COUNTER)).sum()),
                on("burn", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.previousCardCounter(ctx.source(), GENEX_COUNTER))))
                        .resolve(ctx -> {
                            if (ctx.costValue() > 0) ctx.inflictDamage(ctx.opponent(), 300 * ctx.costValue());
                        }));

        // Genex Ally Crusher
        add(r, 27827903L, on("crush", TRIGGER).optional().oncePerTurn().destroysTargets().threatensMonsters()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.player() != ctx.controller() || !monsterUp(ctx.source())
                            || (s.type() != SummonType.NORMAL && s.type() != SummonType.TRIBUTE)) return false;
                    CardInstance c = ctx.state().card(s.uid());
                    return c != null && monsterUp(c) && ctx.hasAttribute(c, ctx.attribute(ctx.source()));
                })
                .target(Targeting.exactly(1, (ctx, c) -> onField(c) && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.destroy(t);
                }));

        // Genex Ally Reliever
        add(r, 63211608L, on("summon", TRIGGER).optional().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> {
                    if (!(e instanceof DuelEvent.ActivationNegated n) || n.by() != ctx.controller()) return false;
                    CardInstance negated = ctx.state().card(n.uid());
                    return negated != null && negated.owner == ctx.opponent() && ctx.source().zone() == ZoneType.HAND;
                })
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0
                        && ctx.canBeSpecialSummoned(ctx.source()))
                .resolve(ctx -> {
                    CardInstance s = ctx.source();
                    if (s.zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(s))
                        ctx.specialSummon(s, ctx.controller(), ctx.choosePosition(s));
                }));

        // Genex Ally Triforce
        CardFilter lightInGrave = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && ctx.hasAttribute(c, Attribute.LIGHT) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_DOWN_DEFENSE);
        add(r, 52709508L,
                rule("earth", RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (ctx, c) -> !c.data.isMonster() && !mine(ctx, c)
                        && ctx.attacker() == ctx.source() && ctx.synchroUsedAttribute(ctx.source(), Attribute.EARTH)),
                on("fire", TRIGGER).inflictsDamage(DamageThreat.OPPONENT).allowedInDamageStep()
                        .when((ctx, e) -> killed(ctx, e) && ctx.synchroUsedAttribute(ctx.source(), Attribute.FIRE))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                .filter(c -> c.zone() == ZoneType.GRAVEYARD).reduce((a, b) -> b)
                                .map(c -> Math.max(0, c.data.monster().atk())).orElse(0))))
                        .resolve(ctx -> {
                            if (ctx.costValue() > 0) ctx.inflictDamage(ctx.opponent(), ctx.costValue());
                        }),
                on("light", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> monsterUp(ctx.source()) && me(ctx).freeMonsterZone() >= 0
                                && ctx.synchroUsedAttribute(ctx.source(), Attribute.LIGHT))
                        .target(Targeting.exactly(1, lightInGrave))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0
                                    && ctx.canBeSpecialSummoned(t, BattlePosition.FACE_DOWN_DEFENSE))
                                ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_DOWN_DEFENSE);
                        }));
    }

    // ------------------------------------------------------------------ Neo Flamvell

    /** « Select 1 card in your opponent's Graveyard and remove it from play. » */
    private static EffectDefinition.Builder banishFromFoe(EffectDefinition.Builder b) {
        return b.target(Targeting.exactly(1, StblScriptsD::inOppGrave))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.banish(t);
                });
    }

    private static int oppGraveyard(EffectContext ctx) { return ctx.state().player(ctx.opponent()).graveyard().size(); }

    private static void flamvell(CardScriptRegistry r) {
        // Neo Flamvell Origin
        add(r, 66378485L, on("origin", CONTINUOUS).handSpecialSummon(ctx -> oppGraveyard(ctx) <= 3
                && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && flamvell(c) && !Filters.hasName(c, "Neo Flamvell Origin"))));

        // Neo Flamvell Hedgehog
        CardFilter lowFire = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && ctx.hasAttribute(c, Attribute.FIRE) && c.data.monster().def() >= 0 && c.data.monster().def() <= 200
                && !Filters.hasName(c, "Neo Flamvell Hedgehog");
        add(r, 2377034L,
                banishFromFoe(on("battle", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid)),
                on("recover", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && !d.byBattle() && d.uid() == ctx.source().uid
                                && ctx.destroyedOnFieldThisTurn(ctx.source()))
                        .target(Targeting.exactly(1, lowFire))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                        }));

        // Neo Flamvell Shaman : les Magies adverses sont comptées à l'activation
        add(r, 39761138L, banishFromFoe(on("banish", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.OPPONENT)
                .when((ctx, e) -> killed(ctx, e) && me(ctx).graveyard().stream().filter(StblScriptsD::flamvell).count() >= 3)
                .cost(Cost.of(ctx -> true, ctx -> ctx.setCostValue(
                        ctx.state().player(ctx.opponent()).graveyard().stream().noneMatch(c -> c.data.isSpell()) ? 1 : 0))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t)) ctx.banish(t);
                    if (ctx.costValue() == 1) ctx.inflictDamage(ctx.opponent(), 500);
                }));

        // Neo Flamvell Garuda
        add(r, 65156847L, banishFromFoe(on("end", TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                        && ctx.state().turnPlayer() == ctx.controller() && monsterUp(ctx.source())
                        && me(ctx).monsters().stream().anyMatch(c -> c != ctx.source() && c.isFaceUp() && flamvell(c)))));

        // Neo Flamvell Sabre
        add(r, 91554542L, selfAtk(ctx -> oppGraveyard(ctx) <= 4 ? 600 : oppGraveyard(ctx) >= 8 ? -300 : 0));

        // Ancient Flamvell Deity
        add(r, 26304459L, on("burnout", TRIGGER)
                .when((ctx, e) -> summonedSelf(ctx, e, SummonType.SYNCHRO))
                .resolve(ctx -> {
                    List<CardInstance> grave = new ArrayList<>(ctx.state().player(ctx.opponent()).graveyard());
                    int max = Math.min(ctx.state().player(ctx.opponent()).hand().size(), grave.size());
                    if (max == 0 || !ctx.canBanishFromGraveyard()) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.banish_graveyard", grave, 1, max);
                    chosen.forEach(ctx::banish);
                    int gone = (int) chosen.stream().filter(c -> ctx.state().card(c.uid).zone() == ZoneType.BANISHED).count();
                    if (gone > 0 && monsterUp(ctx.source())) ctx.modifyStats(ctx.source(), 200 * gone, 0);
                }));
    }

    // ------------------------------------------------------------------ autres

    private static void others(CardScriptRegistry r) {
        // Closed Forest
        CardFilter fieldSpell = (ctx, c) -> c.data.isSpell() && c.data.spellType() == com.ygocraft.engine.card.SpellType.FIELD;
        add(r, 78082039L,
                on("activate", CARD_ACTIVATION),
                on("boost", CONTINUOUS).scalingAura((ctx, c) -> monsterUp(c) && mine(ctx, c) && ctx.race(c) == MonsterRace.BEAST,
                        ctx -> 100 * (int) me(ctx).graveyard().stream().filter(c -> c.data.isMonster()).count(), ctx -> 0),
                rule("no_field", RestrictionKind.CARD_CANNOT_BE_ACTIVATED, fieldSpell),
                on("ashes", CONTINUOUS).onEvent(EventListener.alsoJustSentToGraveyard((ctx, e) -> {
                    if (e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid)
                        ctx.restrictThisTurn(RestrictionKind.CARD_CANNOT_BE_ACTIVATED, fieldSpell);
                })));

        // Tokkosho of Ghost Destroying
        add(r, 82361206L,
                equip((ctx, c) -> true, 0),
                on("exorcise", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> damagedFoe(ctx, e, ctx.equippedMonster(ctx.source())))
                        .target(Targeting.upTo(2, (ctx, c) -> inOppGrave(ctx, c) && c.data.isMonster()))
                        .resolve(ctx -> new java.util.ArrayList<>(ctx.targets()).stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::banish)));

        // Troposphere
        add(r, 72144675L,
                rule("tribute", RestrictionKind.TRIBUTES_MUST_MATCH, (ctx, c) -> ctx.race(c) == MonsterRace.WINGED_BEAST),
                rule("traps", RestrictionKind.UNAFFECTED_BY_TRAPS, Filters.self()));

        // Koa'ki Ring
        add(r, 46089249L, on("activate", CARD_ACTIVATION).destroysTargets().threatensMonsters().inflictsDamage(DamageThreat.BOTH)
                .cost(Cost.choose("ygocraft.select.reveal", ctx -> me(ctx).hand().stream()
                                .filter(c -> Filters.hasName(c, "Iron Core of Koa'ki Meiru")).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::reveal)))
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !monsterUp(t) || !ctx.destroy(t)) return;
                    ctx.inflictDamage(ctx.controller(), 1000);
                    ctx.inflictDamage(ctx.opponent(), 1000);
                }));
    }
}
