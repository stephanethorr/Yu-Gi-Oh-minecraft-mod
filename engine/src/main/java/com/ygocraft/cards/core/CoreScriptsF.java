package com.ygocraft.cards.core;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.card.MonsterRace;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Clash of Rebellions, lot F : Performapal, Performage, Aroma. */
final class CoreScriptsF {
    private CoreScriptsF() {}

    private static final String PAL = "Performapal", MAGE = "Performage", AROMA = "Aroma";
    /** Compteur Mageartiste (affiché). */
    static final String PERFORMAGE_COUNTER = "shown_performage";

    static void register(CardScriptRegistry r) {
        performapals(r);
        performages(r);
        aromas(r);
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) { return on(key, CONTINUOUS).restriction(kind, f); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    /** Carte face recto en Zone Magie/Piège, Terrain ou Pendule. */
    private static boolean onSpellSide(CardInstance c) { return c.zone() != ZoneType.MONSTER_ZONE && c.zone().isOnField() && c.isFaceUp(); }

    private static boolean is(CardInstance c, String archetype) { return Filters.isArchetype(c, archetype); }

    private static boolean mine(EffectContext ctx, CardInstance c) { return c.controller() == ctx.controller(); }

    private static boolean lpHigher(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).lifePoints() > ctx.state().player(ctx.opponent()).lifePoints();
    }

    private static List<CardInstance> monsters(EffectContext ctx, int player) {
        return ctx.state().player(player).monsters();
    }

    private static int monsterCount(EffectContext ctx) { return monsters(ctx, 0).size() + monsters(ctx, 1).size(); }

    private static boolean room(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }

    /** Une activation en cours infligerait des dommages à {@code player}. */
    private static boolean damaging(EffectContext ctx, int player) {
        return ctx.respondingTo() != null && ctx.wouldInflictDamage(ctx.respondingTo(), player);
    }

    private static boolean gainedLp(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.LifePointsChanged l && l.player() == ctx.controller() && l.newLp() > l.oldLp();
    }

    /** Monstres attaquant et attaqué (contrôleurs différents) : le mien, sinon null. */
    private static CardInstance myBattler(EffectContext ctx) {
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        if (a == null || d == null || a.controller() == d.controller()) return null;
        return a.controller() == ctx.controller() ? a : d;
    }

    private static void search(EffectContext ctx, java.util.function.Predicate<CardInstance> wanted) {
        List<CardInstance> found = ctx.state().player(ctx.controller()).deck().stream().filter(wanted).toList();
        if (found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.search_deck", found, 1, 1).getFirst();
        ctx.returnToHand(c);
        ctx.reveal(c);
        ctx.shuffleDeck(ctx.controller());
    }

    // ------------------------------------------------------------------ Performapal

    private static void performapals(CardScriptRegistry r) {
        // Camelump
        card(r, 44481227L,
                on("pend_camelump", IGNITION).oncePerTurn()
                        .condition(ctx -> onSpellSide(ctx.source()) && ctx.state().phase() == Phase.MAIN1
                                && monsters(ctx, ctx.opponent()).stream().anyMatch(CardInstance::isFaceUp))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && mine(ctx, c)))
                        .resolve(ctx -> {
                            if (!onSpellSide(ctx.source())) return;
                            boolean lost = false;
                            for (CardInstance c : List.copyOf(monsters(ctx, ctx.opponent()))) {
                                if (!c.isFaceUp() || ctx.unaffectedByThisEffect(c)) continue;
                                ctx.modifyStatsUntil(c, 0, -800, EffectContext.Until.END_OF_TURN);
                                lost = true;
                            }
                            CardInstance t = ctx.target(0);
                            if (!lost || !ctx.isStillValidTarget(t) || !up(t)) return;
                            int uid = t.uid, life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.PIERCING, (x, c) -> c.uid == uid && c.incarnation() == life);
                        }),
                on("camelump_revenge", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid)
                        .condition(ctx -> destroyer(ctx) != null)
                        .resolve(ctx -> {
                            CardInstance by = destroyer(ctx);
                            if (by != null) ctx.modifyStats(by, -800, 0);
                        }));

        // Drummerilla
        card(r, 70479321L,
                drum("pend_drum", CoreScriptsF::onSpellSide),
                drum("drum", CoreScriptsF::up),
                rule("free", RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF, (ctx, c) -> monsterCount(ctx) == 0),
                rule("level4", RestrictionKind.LEVEL_BECOMES_FOUR_IF_FREE,
                        (ctx, c) -> c == ctx.source() && ctx.cardCounter(c, DuelEngine.NO_TRIBUTE_KEY) > 0));

        // Silver Claw
        card(r, 26270847L,
                on("pend_claw", CONTINUOUS).scalingAura((ctx, c) -> onSpellSide(ctx.source()) && up(c) && mine(ctx, c) && is(c, PAL),
                        ctx -> 300, ctx -> 0),
                on("claw", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid)
                        .resolve(ctx -> {
                            for (CardInstance c : List.copyOf(monsters(ctx, ctx.controller())))
                                if (c.isFaceUp() && is(c, PAL)) ctx.modifyStatsUntil(c, 300, 0, EffectContext.Until.END_OF_BATTLE_PHASE);
                        }));

        // Salutiger
        card(r, 44364077L,
                on("salute", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle() || !up(ctx.source())) return false;
                            return ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid()
                                    && c.zone() == ZoneType.GRAVEYARD && ctx.controllerWhenItLeftTheField(c) == ctx.opponent());
                        })
                        .condition(ctx -> ctx.state().player(ctx.controller()).deck().stream().anyMatch(CoreScriptsF::palPendulum))
                        .resolve(ctx -> search(ctx, CoreScriptsF::palPendulum)));

        // Bubble Barrier
        CardFilter shielded = (ctx, c) -> up(c) && mine(ctx, c) && (is(c, PAL) || is(c, MAGE));
        card(r, 79777187L,
                on("activate", CARD_ACTIVATION),
                rule("bubble", RestrictionKind.ONCE_PER_TURN_INDESTRUCTIBLE, shielded),
                rule("bubble_damage", RestrictionKind.NO_BATTLE_DAMAGE_IN_ITS_BATTLES, shielded));
    }

    private static boolean palPendulum(CardInstance c) {
        return c.data.isMonster() && c.data.monster().isPendulum() && is(c, PAL);
    }

    /** Le monstre qui a détruit la source au combat, encore face recto sur le Terrain. */
    private static CardInstance destroyer(EffectContext ctx) {
        CardInstance m = ctx.battleDestroyerOf(ctx.source());
        return m != null && up(m) ? m : null;
    }

    private static EffectDefinition.Builder drum(String key, java.util.function.Predicate<CardInstance> where) {
        return on(key, TRIGGER).optional().oncePerTurn().allowedInDamageStep()
                .when((ctx, e) -> where.test(ctx.source()) && e instanceof DuelEvent.AttackDeclared && myBattler(ctx) != null)
                .target(Targeting.exactly(1, (ctx, c) -> c == myBattler(ctx) && c.isFaceUp()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t)) ctx.modifyStatsUntil(t, 600, 0, EffectContext.Until.END_OF_BATTLE_PHASE);
                });
    }

    // ------------------------------------------------------------------ Performage

    private static boolean mage(CardInstance c) { return c.data.isMonster() && is(c, MAGE); }

    private static Cost discardSelf() {
        return Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND && !ctx.isRuleActive(RestrictionKind.NO_DISCARD_COSTS),
                ctx -> ctx.discard(ctx.source()));
    }

    private static Cost banishSelfFromGrave() {
        return Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanish(), ctx -> ctx.banish(ctx.source()));
    }

    private static void performages(CardScriptRegistry r) {
        // Damage Juggler
        card(r, 68819554L,
                on("juggle_negate", QUICK).fromHand().allowedInDamageStep().threatensMonsters(EffectParts.MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && damaging(ctx, ctx.controller()))
                        .cost(discardSelf())
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link == null || !ctx.negateActivationOnly(link)) return;
                            CardInstance by = link.source();
                            if (ctx.sourceStillThere(link) != null && (by.zone().isOnField() || by.zone() == ZoneType.HAND)) ctx.destroy(by);
                        }),
                on("juggle_battle", QUICK).fromHand()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().phase() == Phase.BATTLE
                                && ctx.state().battleStep() != com.ygocraft.engine.phase.BattleStep.DAMAGE)
                        .cost(discardSelf())
                        .resolve(ctx -> ctx.reduceNextBattleDamageToZero(ctx.controller())),
                on("grave_juggle", IGNITION).hardOncePerTurn()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.state().player(ctx.controller()).deck().stream().anyMatch(CoreScriptsF::otherMage))
                        .cost(banishSelfFromGrave())
                        .resolve(ctx -> search(ctx, CoreScriptsF::otherMage)));

        // Flame Eater
        card(r, 4807253L,
                on("flame_eat", QUICK).fromHand().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && damaging(ctx, ctx.controller()) && room(ctx)
                                && ctx.state().battleStep() != com.ygocraft.engine.phase.BattleStep.DAMAGE
                                && ctx.canBeSpecialSummoned(ctx.source()))
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (x, c) -> !is(c, MAGE));
                            CardInstance c = ctx.source();
                            if (c.zone() != ZoneType.HAND || !ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) return;
                            ctx.banishWhenItLeaves(c);
                            if (link != null) ctx.negateDamage(link, ctx.controller());
                        }),
                on("flame_burn", TRIGGER).allowedInDamageStep().inflictsDamage(DamageThreat.BOTH)
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != com.ygocraft.engine.summon.SummonType.FLIP)
                        .resolve(ctx -> {
                            ctx.inflictDamage(ctx.opponent(), 500);
                            ctx.inflictDamage(ctx.controller(), 500);
                        }));

        // Hat Tricker
        card(r, 31292357L,
                on("hat_reset", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated(EffectParts.EventListener.batch((ctx, events) -> {
                    if (ctx.effectsNegated(ctx.source())) ctx.dropOwnFinalStats(3300);
                }))),
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> monsterCount(ctx) >= 2),
                on("hat", QUICK)
                        .condition(ctx -> up(ctx.source()) && damaging(ctx, ctx.controller())
                                && ctx.state().battleStep() != com.ygocraft.engine.phase.BattleStep.DAMAGE
                                && ctx.cardCounter(ctx.source(), PERFORMAGE_COUNTER) < 3)
                        .resolve(ctx -> {
                            CardInstance c = ctx.source();
                            var link = ctx.respondingTo();
                            if (!up(c)) return;
                            int before = ctx.cardCounter(c, PERFORMAGE_COUNTER);
                            if (before >= 3) return;
                            ctx.setCardCounter(c, PERFORMAGE_COUNTER, before + 1);
                            if (ctx.cardCounter(c, PERFORMAGE_COUNTER) == before) return;   // pose interdite (Gate Blocker)
                            if (before + 1 == 3) {
                                ctx.setFinalAtk(c, 3300);
                                ctx.setFinalDef(c, 3300);
                            }
                            if (link != null) ctx.negateDamage(link, ctx.controller());
                        }));

        // Trick Clown
        card(r, 67696066L,
                on("clown", TRIGGER).optional().hardOncePerTurn().specialSummons().inflictsDamage(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved g && g.uid() == ctx.source().uid && g.to() == ZoneType.GRAVEYARD
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> room(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && mage(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || t.zone() != ZoneType.GRAVEYARD || !room(ctx)
                                    || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                            if (up(t)) {
                                ctx.setFinalAtk(t, 0);
                                ctx.setFinalDef(t, 0);
                            }
                            ctx.inflictDamage(ctx.controller(), 1000);
                        }));

        // Stilts Launcher
        card(r, 4081665L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> monsterCount(ctx) == 0),
                on("stilts_oath", CONTINUOUS).onEvent(EffectParts.EventListener.batch((ctx, events) -> {
                    if (ctx.summonedByOwnProcedure(ctx.source()) && events.stream()
                            .anyMatch(e -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid))
                        ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_NORMAL_SUMMON_OR_SET, (x, c) -> false);
                })),
                on("grave_stilts", QUICK).hardOncePerTurn().inflictsDamage(DamageThreat.OPPONENT)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && damaging(ctx, ctx.opponent())
                                && ctx.state().battleStep() != com.ygocraft.engine.phase.BattleStep.DAMAGE
                                && ctx.state().player(ctx.controller()).graveyard().stream().anyMatch(c -> c != ctx.source() && mage(c)))
                        .cost(banishSelfFromGrave())
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 2000)));

        // Trick Box
        card(r, 93983867L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep().specialSummons()
                        .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && lostMage(ctx, d.uid()))
                                && !boxMages(ctx).isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.opponent()
                                && ctx.controlCanChange()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !ctx.takeControl(t, EffectContext.Until.END_OF_TURN)) return;
                            List<CardInstance> found = boxMages(ctx);
                            if (found.isEmpty() || ctx.state().player(ctx.opponent()).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            if (!ctx.specialSummon(c, ctx.opponent(), ctx.choosePosition(c))) return;
                            int uid = c.uid, life = c.incarnation();
                            ctx.atEndPhase(x -> {
                                CardInstance back = x.state().card(uid);
                                if (back != null && back.zone() == ZoneType.MONSTER_ZONE && back.incarnation() == life
                                        && back.controller() != back.owner) x.giveControl(back, back.owner);
                            });
                        }));
    }

    private static boolean otherMage(CardInstance c) { return mage(c) && !Filters.hasName(c, "Performage Damage Juggler"); }

    private static List<CardInstance> boxMages(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> mage(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean lostMage(EffectContext ctx, int uid) {
        CardInstance c = ctx.state().card(uid);
        return c != null && c.zone() == ZoneType.GRAVEYARD && mage(c)
                && ctx.zoneWhenItLeftTheField(c) == ZoneType.MONSTER_ZONE && ctx.wasFaceUpWhenItLeftTheField(c)
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
    }

    // ------------------------------------------------------------------ Aroma

    private static boolean aromaMonster(CardInstance c) { return c.data.isMonster() && is(c, AROMA); }

    private static boolean plant(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.PLANT; }

    private static void aromas(CardScriptRegistry r) {
        // Jasmine
        card(r, 96789758L,
                rule("extra", RestrictionKind.EXTRA_NORMAL_SUMMON,
                        (ctx, c) -> lpHigher(ctx) && plant(ctx, c) && !Filters.hasName(c, "Aromage Jasmine")),
                on("jasmine_draw", TRIGGER).oncePerTurn().drawsCards()
                        .when((ctx, e) -> up(ctx.source()) && gainedLp(ctx, e))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)));

        // Cananga
        card(r, 22174866L,
                on("wilt", CONTINUOUS).scalingAura((ctx, c) -> lpHigher(ctx) && up(c) && c.controller() == ctx.opponent(),
                        ctx -> -500, ctx -> -500),
                on("cananga_return", TRIGGER).oncePerTurn()
                        .when((ctx, e) -> up(ctx.source()) && gainedLp(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE
                                && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.zone().isOnField()) ctx.returnToHand(t);
                        }));

        // Rosemary
        card(r, 58569561L,
                rule("hush", RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, (ctx, c) -> {
                    CardInstance a = ctx.attacker();
                    return lpHigher(ctx) && a != null && a.controller() == ctx.controller() && plant(ctx, a)
                            && c.controller() == ctx.opponent() && c.zone() != ZoneType.SPELL_TRAP_ZONE;
                }),
                on("rosemary_turn", TRIGGER).oncePerTurn()
                        .when((ctx, e) -> up(ctx.source()) && gainedLp(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !up(t)) return;
                            ctx.changePosition(t, t.position() == BattlePosition.FACE_UP_ATTACK
                                    ? BattlePosition.FACE_UP_DEFENSE : BattlePosition.FACE_UP_ATTACK);
                        }));

        // Bergamot
        card(r, 85967160L,
                rule("thorns", RestrictionKind.PIERCING, (ctx, c) -> lpHigher(ctx) && up(c) && mine(ctx, c) && plant(ctx, c)),
                on("bergamot_boost", TRIGGER).oncePerTurn()
                        .when((ctx, e) -> up(ctx.source()) && gainedLp(ctx, e))
                        .resolve(ctx -> {
                            if (!up(ctx.source())) return;
                            ctx.modifyStatsUntil(ctx.source(), 1000, 1000, ctx.state().turnPlayer() == ctx.controller()
                                    ? EffectContext.Until.END_OF_NEXT_TURN : EffectContext.Until.END_OF_TURN);
                        }));

        // Aroma Jar
        card(r, 21452275L,
                on("jar_flip", CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated(EffectParts.EventListener.batch((ctx, events) -> {
                    if (events.stream().anyMatch(e -> e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid
                            && p.from() != null && !p.from().isFaceUp() && p.position().isFaceUp()))
                        ctx.setCardCounter(ctx.source(), "jar_flipped", 1);
                }))),
                rule("jar_guard", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, (ctx, c) -> c == ctx.source() && flipped(ctx)),
                on("jar_heal", TRIGGER).oncePerTurn().recoversLp(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && up(ctx.source()) && flipped(ctx))
                        .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 500)));

        // Aroma Garden
        card(r, 5050644L,
                on("activate", CARD_ACTIVATION),
                on("garden", IGNITION).oncePerTurn().recoversLp(DamageThreat.CONTROLLER)
                        .condition(ctx -> onSpellSide(ctx.source())
                                && monsters(ctx, ctx.controller()).stream().anyMatch(c -> c.isFaceUp() && aromaMonster(c)))
                        .resolve(ctx -> {
                            if (!onSpellSide(ctx.source())) return;
                            int me = ctx.controller();
                            ctx.gainLifePoints(me, 500);
                            ctx.restrictUntilEndOfTurn(RestrictionKind.STATS_PLUS_500, (x, c) -> c.controller() == me,
                                    ctx.state().turnNumber() + (ctx.state().turnPlayer() == me ? 1 : 0));
                        }),
                on("garden_heal", TRIGGER).allowedInDamageStep().recoversLp(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> {
                            if (!onSpellSide(ctx.source()) || !(e instanceof DuelEvent.CardDestroyed d)) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            return c != null && c.zone() == ZoneType.GRAVEYARD && aromaMonster(c)
                                    && ctx.zoneWhenItLeftTheField(c) == ZoneType.MONSTER_ZONE && ctx.wasFaceUpWhenItLeftTheField(c)
                                    && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                        })
                        .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 1000)));

        // Humid Winds
        card(r, 92266279L,
                on("activate", CARD_ACTIVATION),
                on("humid_search", QUICK).hardOncePerTurn()
                        .condition(ctx -> onSpellSide(ctx.source())
                                && ctx.state().player(ctx.controller()).deck().stream().anyMatch(CoreScriptsF::aromaMonster))
                        .cost(Cost.payLp(1000))
                        .resolve(ctx -> { if (onSpellSide(ctx.source())) search(ctx, CoreScriptsF::aromaMonster); }),
                on("humid_heal", QUICK).hardOncePerTurn().recoversLp(DamageThreat.CONTROLLER)
                        .condition(ctx -> onSpellSide(ctx.source())
                                && ctx.state().player(ctx.controller()).lifePoints() < ctx.state().player(ctx.opponent()).lifePoints())
                        .resolve(ctx -> { if (onSpellSide(ctx.source())) ctx.gainLifePoints(ctx.controller(), 500); }));

        // Dried Winds
        card(r, 28265983L,
                on("activate", CARD_ACTIVATION),
                on("dried_one", TRIGGER).hardOncePerTurn().threatensMonsters(EffectParts.MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> onSpellSide(ctx.source()) && gainedLp(ctx, e))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (onSpellSide(ctx.source()) && ctx.isStillValidTarget(t) && up(t)) ctx.destroy(t);
                        }),
                on("dried_all", QUICK).hardOncePerTurn().threatensMonsters()
                        .condition(ctx -> onSpellSide(ctx.source())
                                && monsters(ctx, ctx.controller()).stream().anyMatch(c -> c.isFaceUp() && aromaMonster(c))
                                && lpGap(ctx) >= 3000 && !weakEnough(ctx, lpGap(ctx)).isEmpty())
                        .cost(Cost.of(ctx -> lpGap(ctx) >= 3000, ctx -> {
                            int gap = lpGap(ctx);
                            ctx.setCostValue(gap);
                            ctx.payLifePoints(gap);
                        }))
                        .resolve(ctx -> {
                            if (!onSpellSide(ctx.source())) return;
                            int left = ctx.costValue();
                            List<CardInstance> picked = new ArrayList<>();
                            while (true) {
                                List<CardInstance> options = new ArrayList<>(weakEnough(ctx, left));
                                options.removeAll(picked);
                                if (options.isEmpty()) break;
                                List<CardInstance> one = ctx.select("ygocraft.select.destroy_cards", options, picked.isEmpty() ? 1 : 0, 1);
                                if (one.isEmpty()) break;
                                picked.add(one.getFirst());
                                left -= ctx.effectiveAtk(one.getFirst());
                            }
                            ctx.destroyAll(picked);
                        }));
    }

    private static boolean flipped(EffectContext ctx) {
        return ctx.source().isFaceUp() && ctx.cardCounter(ctx.source(), "jar_flipped") > 0;
    }

    private static int lpGap(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).lifePoints() - ctx.state().player(ctx.opponent()).lifePoints();
    }

    private static List<CardInstance> weakEnough(EffectContext ctx, int atk) {
        return monsters(ctx, ctx.opponent()).stream().filter(c -> c.isFaceUp() && ctx.effectiveAtk(c) <= atk).toList();
    }
}
