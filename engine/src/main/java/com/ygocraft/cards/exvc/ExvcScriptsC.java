package com.ygocraft.cards.exvc;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.Arrays;
import java.util.List;

import static com.ygocraft.cards.special.SpecialScripts10C.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Extreme Victory, lot C : Resonator, Blackwing, Six Samouraïs, Bêtes Gladiateurs, divers. */
final class ExvcScriptsC {
    private ExvcScriptsC() {}

    private static final String BY_GLAD = "by_gladiator";

    private static boolean monsterNamed(CardInstance c, String archetype) {
        return c.data.isMonster() && Filters.isArchetype(c, archetype);
    }

    private static boolean resonator(CardInstance c) { return monsterNamed(c, "Resonator"); }
    private static boolean blackwing(CardInstance c) { return monsterNamed(c, "Blackwing"); }
    private static boolean samurai(CardInstance c) { return monsterNamed(c, "Six Samurai"); }
    private static boolean gladiator(CardInstance c) { return Filters.isArchetype(c, "Gladiator Beast"); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind) {
        return on(key, CONTINUOUS).restriction(kind, (ctx, c) -> c == ctx.source());
    }

    private static EffectDefinition.Builder act() { return on("activate", CARD_ACTIVATION); }

    private static boolean redDragonArchfiend(EffectContext ctx) {
        return me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && Filters.hasName(c, "Red Dragon Archfiend"));
    }

    private static List<CardInstance> foeSpellTraps(EffectContext ctx) {
        return ctx.state().allCards().stream()
                .filter(c -> c.controller() == ctx.opponent() && Filters.spellTrapOnField().test(ctx, c)).toList();
    }

    private static List<String> raceKeys() {
        return Arrays.stream(MonsterRace.values()).map(x -> "ygocraft.race." + x.name().toLowerCase(java.util.Locale.ROOT)).toList();
    }

    private static boolean declared(EffectContext ctx, CardInstance c) {
        return monsterUp(ctx.source()) && ctx.declaredType(ctx.source()) != null && c.data.isMonster()
                && ctx.race(c) == ctx.declaredType(ctx.source());
    }

    private static boolean duringDamageCalculation(EffectContext ctx) {
        return ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION;   // fenêtre « during damage calculation »
    }

    /** « Resonant Destruction » : le Synchro Invoqué dont un Matériel est un « Resonator ». */
    private static boolean resonatorSynchro(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.Summoned s) || s.type() != SummonType.SYNCHRO) return false;
        CardInstance m = ctx.state().card(s.uid());
        return m != null && ctx.synchroMaterialsInGraveyard(m).stream().anyMatch(ExvcScriptsC::resonator);
    }

    private static List<CardInstance> dojo(EffectContext ctx, int counters) {
        return deck(ctx, (x, c) -> c.data.isMonster() && !c.isNormalMonster()
                && (Filters.isArchetype(c, "Six Samurai") || Filters.isArchetype(c, "Shien"))
                && c.data.monster().levelAtMost(counters) && x.canBeSpecialSummoned(c));
    }

    private static boolean hillenTarget(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c != ctx.source() && blackwing(c)
                && c.data.monster().levelAtMost(3) && ctx.canBeSpecialSummoned(c);
    }

    private static boolean lostBlackwing(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardDestroyed d) || d.byBattle()) return false;
        CardInstance c = ctx.state().card(d.uid());
        return c != null && c.zone() == ZoneType.GRAVEYARD && blackwing(c) && ctx.wasFaceUpWhenItLeftTheField(c)
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
    }

    static void register(CardScriptRegistry r) {
        resonators(r);
        blackwings(r);
        samurais(r);
        gladiators(r);
        others(r);
    }

    private static void resonators(CardScriptRegistry r) {
        // Force Resonator
        add(r, 40583194L, on("force", IGNITION)
                .condition(ctx -> monsterUp(ctx.source()))
                .cost(Cost.sending(Cost.of(ctx -> monsterUp(ctx.source()), ctx -> ctx.sendToGraveyard(ctx.source()))))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou()).and(Filters.notSelf())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.lockMonsterTargetingWhileAttacking(t);
                }));

        // Clock Resonator
        add(r, 77087109L, on("clock", CONTINUOUS).restriction(RestrictionKind.ONCE_PER_TURN_INDESTRUCTIBLE,
                (ctx, c) -> c == ctx.source() && c.isFaceUp() && !c.position().isAttack()));

        // Resonator Call
        add(r, 23008320L, act().condition(ctx -> !deck(ctx, (x, c) -> resonator(c)).isEmpty())
                .resolve(ctx -> search(ctx, (x, c) -> resonator(c))));

        // Resonant Destruction
        add(r, 59593925L, act().resolve(ctx -> {
                    boolean mine = ctx.state().turnPlayer() == ctx.controller();
                    int delay = !mine ? 3 : ctx.state().phase() == Phase.END ? 4 : 2;
                    ctx.destroyAtEndPhaseOfTurn(ctx.source(), ctx.state().turnNumber() + delay);
                }),
                on("shatter", TRIGGER).destroysTargets().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> ctx.source().zone().isOnField() && ctx.source().isFaceUp() && resonatorSynchro(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            if (ctx.source().zone().isOnField() && ctx.source().isFaceUp() && ctx.isStillValidTarget(ctx.target(0)))
                                ctx.destroy(ctx.target(0));
                        }));

        // Red Carpet
        CardFilter carpet = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && resonator(c)
                && ctx.canBeSpecialSummoned(c);
        add(r, 41197012L, act().specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && ctx.state().monstersOnField().stream()
                        .anyMatch(c -> c.isFaceUp() && c.data.monster().frame() == MonsterFrame.SYNCHRO && ctx.race(c) == MonsterRace.DRAGON))
                .target(Targeting.upTo(2, carpet).withSetRule((ctx, s) -> s.size() <= freeZones(ctx)))
                .resolve(ctx -> {
                    List<CardInstance> back = ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c) && ctx.canBeSpecialSummoned(c))
                            .limit(freeZones(ctx)).toList();
                    var positions = back.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < back.size(); i++) ctx.specialSummon(back.get(i), ctx.controller(), positions.get(i));
                }));

        // Scarlet Security
        add(r, 50215517L, act().destroysSpellTraps(ctx -> true)
                .condition(ctx -> redDragonArchfiend(ctx) && !foeSpellTraps(ctx).isEmpty())
                .resolve(ctx -> ctx.destroyAll(foeSpellTraps(ctx))));

        // Red Dragon Vase
        add(r, 87614611L, act().drawsCards()
                .condition(ctx -> redDragonArchfiend(ctx) && !ctx.hasSummonedThisTurn(ctx.controller()))
                .cost(Cost.of(ctx -> true, ctx -> ctx.restrictUntilEndOfTurn(RestrictionKind.CONTROLLER_CANNOT_SUMMON,
                        CardFilter.ANY, ctx.state().turnNumber() + 1)))
                .resolve(ctx -> ctx.draw(ctx.controller(), 2)));
    }

    private static int freeZones(EffectContext ctx) {
        return (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
    }

    private static void blackwings(CardScriptRegistry r) {
        // Blackwing - Hillen the Tengu-wind
        add(r, 3072808L, on("hillen", TRIGGER).optional().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && e instanceof DuelEvent.BattleDamage d
                        && d.player() == ctx.controller() && d.amount() >= 2000 && d.victimUid() < 0
                        && ctx.state().card(d.sourceUid()) != null && ctx.state().card(d.sourceUid()).controller() == ctx.opponent())
                .condition(ctx -> !ctx.usedOncePerDuel("hillen") && freeZones(ctx) >= 2 && ctx.canBeSpecialSummoned(ctx.source()))
                .target(Targeting.exactly(1, ExvcScriptsC::hillenTarget))
                .cost(Cost.of(ctx -> !ctx.usedOncePerDuel("hillen"), ctx -> ctx.markUsedOncePerDuel("hillen")))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.source().zone() != ZoneType.GRAVEYARD || !ctx.isStillValidTarget(t) || freeZones(ctx) < 2
                            || !ctx.canBeSpecialSummoned(t) || !ctx.canBeSpecialSummoned(ctx.source())) return;
                    var first = ctx.choosePosition(t);
                    var second = ctx.choosePosition(ctx.source());
                    if (ctx.specialSummon(t, ctx.controller(), first)) ctx.negateEffects(t);
                    if (ctx.specialSummon(ctx.source(), ctx.controller(), second)) ctx.negateEffects(ctx.source());
                }));

        // Blackwing - Kogarashi the Wanderer
        add(r, 49460512L, on("kogarashi", TRIGGER).optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && ctx.state().battleStep() != BattleStep.DAMAGE
                                && lostBlackwing(ctx, e))
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }),
                rule("silence", RestrictionKind.SYNCHRO_SILENCES));

        // Blackwing - Jin the Rain Shadow
        add(r, 38562933L, on("rain", TRIGGER).allowedInDamageStep().threatensMonsters()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START && beatable(ctx) != null)
                .resolve(ctx -> {
                    CardInstance foe = beatable(ctx);
                    if (foe != null) ctx.destroy(foe);
                }));

        // Blackwing - Kochi the Daybreak
        add(r, 41902352L, on("kochi", CONTINUOUS).onEvent((ctx, e) -> {
            if (summonedSelf(ctx, e, SummonType.SPECIAL, SummonType.SYNCHRO, SummonType.FUSION, SummonType.RITUAL, SummonType.XYZ))
                ctx.forbidSynchroMaterial(ctx.source());
        }));

        // Blackwing - Jetstream the Blue Sky
        add(r, 87390067L, on("jetstream", QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> duringDamageCalculation(ctx) && guarded(ctx) != null)
                .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .resolve(ctx -> {
                    CardInstance m = guarded(ctx);
                    if (m != null) ctx.surviveThisBattle(m);
                }));

        // Blackwing - Zephyros the Elite
        add(r, 14785765L, on("grave_zephyros", IGNITION).specialSummons().inflictsDamage(DamageThreat.CONTROLLER)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.usedOncePerDuel("zephyros")
                        && ctx.canBeSpecialSummoned(ctx.source()))
                .cost(Cost.choose("ygocraft.select.return_to_hand", ExvcScriptsC::returnable, 1, (ctx, chosen) -> {
                    ctx.markUsedOncePerDuel("zephyros");
                    ctx.returnToHand(chosen.getFirst());
                }))
                .resolve(ctx -> {
                    if (ctx.source().zone() != ZoneType.GRAVEYARD || me(ctx).freeMonsterZone() < 0) return;
                    if (ctx.specialSummon(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source())))
                        ctx.inflictDamage(ctx.controller(), 400);
                }));

        // Black Feather Beacon
        CardFilter small = (ctx, c) -> blackwing(c) && c.data.monster().levelAtMost(4);
        add(r, 40279770L, act().specialSummons().allowedInDamageStep()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !summonable(ctx, me(ctx).hand(), small).isEmpty()
                        && ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.EffectDamage d
                        && d.player() == ctx.controller() && d.amount() > 0))
                .resolve(ctx -> summonOne(ctx, summonable(ctx, me(ctx).hand(), small))));

        // Black Return
        add(r, 72278479L, act()
                .condition(ctx -> {
                    var summoned = ctx.recentEvents().stream().filter(e -> e instanceof DuelEvent.Summoned s
                            && s.type() != SummonType.NORMAL && s.type() != SummonType.TRIBUTE && s.type() != SummonType.FLIP).toList();
                    if (summoned.size() != 1) return false;
                    CardInstance m = ctx.state().card(((DuelEvent.Summoned) summoned.getFirst()).uid());
                    return m != null && monsterUp(m) && blackwing(m);
                })
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    ctx.gainLifePoints(ctx.controller(), Math.max(0, ctx.effectiveAtk(t)));
                    ctx.returnToHand(t);
                }));
    }

    /** Monstre face recto affronté dont la DEF ne dépasse pas l'ATK de cette carte. */
    private static CardInstance beatable(EffectContext ctx) {
        CardInstance foe = battling(ctx);
        return foe != null && ctx.effectiveDef(foe) <= ctx.effectiveAtk(ctx.source()) ? foe : null;
    }

    /** Mon « Blackwing » qui combat en ce moment, sinon null. */
    private static CardInstance guarded(EffectContext ctx) {
        CardInstance a = ctx.attacker(), t = ctx.attackTarget();
        for (CardInstance c : new CardInstance[]{a, t})
            if (c != null && c.controller() == ctx.controller() && monsterUp(c) && blackwing(c)) return c;
        return null;
    }

    /** Cartes face recto à renvoyer pour Zephyros : un monstre si toutes les Zones Monstre sont prises. */
    private static List<CardInstance> returnable(EffectContext ctx) {
        boolean full = me(ctx).freeMonsterZone() < 0;
        return ctx.state().allCards().stream().filter(c -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.controller()
                && (!full || c.zone() == ZoneType.MONSTER_ZONE)).toList();
    }

    private static void samurais(CardScriptRegistry r) {
        // Elder of the Six Samurai
        add(r, 61737116L, on("procedure", CONTINUOUS).handSpecialSummon(ctx -> me(ctx).monsters().isEmpty()
                && !ctx.state().player(ctx.opponent()).monsters().isEmpty()));

        // Shien's Advisor
        add(r, 98126725L, on("declare", TRIGGER)
                        .when((ctx, e) -> normalSummonedSelf(ctx, e))
                        .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && samurai(c)))
                        .cost(Cost.declaring("ygocraft.select.declare_type", ctx -> raceKeys()))
                        .resolve(ctx -> {
                            if (monsterUp(ctx.source())) ctx.declareType(MonsterRace.values()[ctx.costValue()]);
                        }),
                on("no_attack", CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK, ExvcScriptsC::declared),
                on("no_summon", CONTINUOUS).restriction(RestrictionKind.SPECIAL_SUMMON_BLOCKED, ExvcScriptsC::declared));

        // Shien's Dojo
        add(r, 47436247L, act(),
                on("bushido", CONTINUOUS).onEvent(EventListener.batch((ctx, events) -> {
                    boolean summoned = events.stream().anyMatch(e -> e instanceof DuelEvent.Summoned s && s.type() != SummonType.FLIP
                            && ctx.state().card(s.uid()) != null && samurai(ctx.state().card(s.uid())));
                    if (summoned) ctx.setCardCounter(ctx.source(), BUSHIDO, ctx.cardCounter(ctx.source(), BUSHIDO) + 1);
                })),
                on("dojo", IGNITION).specialSummons()
                        .condition(ctx -> ctx.source().zone().isOnField() && ctx.source().isFaceUp() && me(ctx).freeMonsterZone() >= 0
                                && !dojo(ctx, ctx.cardCounter(ctx.source(), BUSHIDO)).isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone().isOnField(), ctx -> {
                            ctx.setCostValue(ctx.cardCounter(ctx.source(), BUSHIDO));
                            ctx.sendToGraveyard(ctx.source());
                        })))
                        .resolve(ctx -> {
                            summonOne(ctx, dojo(ctx, ctx.costValue()));
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Six Style - Dual Wield
        add(r, 75525309L, act()
                .condition(ctx -> me(ctx).monsters().size() == 1 && samurai(me(ctx).monsters().getFirst())
                        && me(ctx).monsters().getFirst().isFaceUp() && me(ctx).monsters().getFirst().position().isAttack())
                .target(Targeting.exactly(2, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .resolve(ctx -> ctx.targets().stream().filter(ctx::isStillValidTarget).toList().forEach(ctx::returnToHand)));
    }

    private static final String BUSHIDO = com.ygocraft.cards.crv.CrvScriptsE.COUNTER;

    private static void gladiators(CardScriptRegistry r) {
        // Gladiator Beast Tygerius
        CardFilter beast = (ctx, c) -> monsterNamed(c, "Gladiator Beast");
        add(r, 50893987L, on("search", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && monsterUp(ctx.source())
                        && ctx.cardCounter(ctx.source(), BY_GLAD) == 1)
                .condition(ctx -> !deck(ctx, beast).isEmpty())
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> me(ctx).hand().stream().filter(ExvcScriptsC::gladiator).toList(), 1,
                        (ctx, chosen) -> ctx.discard(chosen.getFirst())))
                .resolve(ctx -> search(ctx, beast)));

        // Gladiator Beast Essedarii
        add(r, 73285669L,
                on("procedure", CONTINUOUS).summonProcedure((ctx, mats) -> mats.size() == 2
                        && mats.stream().allMatch(c -> monsterNamed(c, "Gladiator Beast"))),
                rule("to_deck", RestrictionKind.CONTACT_MATERIALS_TO_DECK),
                rule("only_extra", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY));

        // Gladiator Taming
        CardFilter foe = Filters.faceUpMonster().and(Filters.controlledByOpponent());
        add(r, 9780364L,
                on("taming_turn", CARD_ACTIVATION).condition(ExvcScriptsC::gladiatorUp)
                        .target(Targeting.exactly(1, foe))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.changePosition(t, t.position().isAttack() ? com.ygocraft.engine.state.BattlePosition.FACE_UP_DEFENSE
                                    : com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK);
                        }),
                on("taming_take", CARD_ACTIVATION).condition(ExvcScriptsC::gladiatorUp)
                        .target(Targeting.exactly(1, foe.and((ctx, c) -> gladiator(c) && ctx.controlCanChange())))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp() && gladiator(t))
                                ctx.takeControl(t, EffectContext.Until.END_OF_TURN);
                        }));
    }

    private static boolean gladiatorUp(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().anyMatch(c -> c.isFaceUp() && gladiator(c));
    }

    private static void others(CardScriptRegistry r) {
        // Blue Rose Dragon
        add(r, 98884569L, on("bloom", TRIGGER).optional().canMissTiming().specialSummons().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.triggerEvents().stream().anyMatch(o ->
                        o instanceof DuelEvent.CardMoved m && m.uid() == d.uid() && m.from() == ZoneType.MONSTER_ZONE))
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isMonster() && (Filters.hasName(c, "Black Rose Dragon") || ctx.race(c) == MonsterRace.PLANT)
                        && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(t))
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }));

        // Axe Dragonute
        add(r, 84914462L, rule("rest", RestrictionKind.DEFENSE_AFTER_ATTACKING));

        // Localized Tornado
        add(r, 64681263L, act()
                .condition(ctx -> !me(ctx).hand().isEmpty() || !me(ctx).graveyard().isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> all = java.util.stream.Stream.concat(me(ctx).hand().stream(), me(ctx).graveyard().stream()).toList();
                    all.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner));
                    ctx.shuffleDeck(ctx.controller());
                }));
    }
}
