package com.ygocraft.cards.hsrd;

import com.ygocraft.cards.mrd.MrdScripts;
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
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static com.ygocraft.engine.effect.EffectType.*;

/** High-Speed Riders, lot B : Speedroid, Résonateurs et Red Dragon Archfiend. */
final class HsrdScriptsB {
    private HsrdScriptsB() {}

    private static final String SPEEDROID = "Speedroid";

    static void register(CardScriptRegistry r) {
        speedroids(r);
        resonators(r);
        archfiends(r);
        spellsAndTraps(r);
    }

    // ------------------------------------------------------------------ Speedroid

    private static void speedroids(CardScriptRegistry r) {
        // Speedroid Terrortop
        add(r, 81275020L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> me(ctx).monsters().isEmpty()),
                on("terrortop_search", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when(HsrdScriptsB::normalOrSpecial)
                        .condition(ctx -> !terrortopTargets(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = terrortopTargets(ctx);
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Speedroid Tri-Eyed Dice
        add(r, 27660735L, on("grave_tridice", QUICK)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() == ctx.opponent()
                        && (ctx.state().phase() == Phase.BATTLE || ctx.canStillEnterBattlePhase()))
                .cost(Cost.banishing(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))))
                .resolve(ctx -> {
                    if (ctx.attacker() != null) ctx.negateAttack();
                    else ctx.negateNextAttackThisTurn();
                }));

        // Speedroid Double Yoyo
        CardFilter yoyo = (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && speedroid(c) && ctx.levelAtMost(c, 3) && ctx.canBeSpecialSummoned(c);
        add(r, 53054833L, on("yoyo", TRIGGER).optional().specialSummons()
                .when(HsrdScriptsB::normal)
                .condition(ctx -> freeZone(ctx))
                .target(Targeting.exactly(1, yoyo))
                .resolve(ctx -> summonTarget(ctx, BattlePosition.FACE_UP_ATTACK, false)));

        // Speedroid Razorang : « ne peut pas attaquer le tour de son Invocation Normale » (mémorisé à l'Invocation)
        add(r, 80559548L,
                on("razorang_memo", CONTINUOUS).onEvent((ctx, e) -> {
                    if (normal(ctx, e)) ctx.setCardCounter(ctx.source(), "razorang_ns", ctx.state().turnNumber());
                }),
                rule("razorang_no_attack", RestrictionKind.CANNOT_ATTACK,
                        (ctx, c) -> c == ctx.source() && ctx.cardCounter(c, "razorang_ns") == ctx.state().turnNumber()),
                on("razorang", IGNITION).oncePerTurn()
                        .condition(ctx -> upAttack(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp()))
                        .resolve(ctx -> {
                            CardInstance self = ctx.source(), t = ctx.target(0);
                            if (!upAttack(self)) return;
                            ctx.changePosition(self, BattlePosition.FACE_UP_DEFENSE);
                            if (self.position() == BattlePosition.FACE_UP_DEFENSE && ctx.isStillValidTarget(t) && t.isFaceUp())
                                ctx.modifyStatsUntil(t, -800, 0, EffectContext.Until.END_OF_TURN);
                        }));

        // Speedroid Menko
        add(r, 16947147L, on("menko", TRIGGER).optional().fromHand().specialSummons()
                .when((ctx, e) -> ctx.source().zone() == ZoneType.HAND && e instanceof DuelEvent.AttackDeclared a && a.targetUid() == -1
                        && ctx.state().card(a.attackerUid()) != null && ctx.state().card(a.attackerUid()).controller() == ctx.opponent())
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && freeZone(ctx) && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_ATTACK)
                        && ctx.attacker() != null && ctx.attacker().controller() == ctx.opponent() && ctx.attackTarget() == null
                        && !foeAttackPosition(ctx).isEmpty())
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() != ZoneType.HAND || !freeZone(ctx) || !ctx.canBeSpecialSummoned(self, BattlePosition.FACE_UP_ATTACK)) return;
                    if (ctx.specialSummon(self, ctx.controller(), BattlePosition.FACE_UP_ATTACK))
                        foeAttackPosition(ctx).forEach(c -> ctx.changePosition(c, BattlePosition.FACE_UP_DEFENSE));
                }));

        // Speedroid Taketomborg
        CardFilter tuner = (ctx, c) -> speedroid(c) && c.data.isMonster() && c.data.monster().isTuner() && ctx.canBeSpecialSummoned(c);
        add(r, 53932291L,
                rule("once", RestrictionKind.SPECIAL_SUMMON_ONCE_PER_TURN_BY_NAME, (ctx, c) -> c == ctx.source()),
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> me(ctx).monsters().stream()
                        .anyMatch(c -> c.isFaceUp() && ctx.hasAttribute(c, com.ygocraft.engine.card.Attribute.WIND))),
                on("taketomborg", IGNITION).specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.MONSTER_ZONE && me(ctx).deck().stream().anyMatch(c -> tuner.test(ctx, c)))
                        .cost(Cost.tributeSelf())
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).deck().stream().filter(c -> tuner.test(ctx, c)).toList();
                            if (freeZone(ctx) && !found.isEmpty()) {
                                CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                                ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                                ctx.shuffleDeck(ctx.controller());
                            }
                            ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                                    (x, c) -> !x.hasAttribute(c, com.ygocraft.engine.card.Attribute.WIND));
                        }));

        // Speedroid Ohajikid
        add(r, 89326990L, on("ohajikid", TRIGGER).optional().specialSummons()
                .when(HsrdScriptsB::normal)
                .condition(ctx -> freeZone(ctx))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && c.data.monster().isTuner()
                        && ctx.canBeSpecialSummoned(c) && !windSynchros(ctx, c, false).isEmpty()))
                .resolve(ctx -> {
                    CardInstance self = ctx.source(), t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !freeZone(ctx) || !ctx.canBeSpecialSummoned(t)) return;
                    if (!ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    ctx.andThen(next -> {
                        if (self.zone() != ZoneType.MONSTER_ZONE || !self.isFaceUp() || self.controller() != next.controller()) return;
                        List<CardInstance> found = windSynchros(next, t, true);
                        if (found.isEmpty()) return;
                        CardInstance s = next.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                        next.synchroSummon(s, List.of(self, t), next.choosePosition(s));
                    });
                }));

        // Speedroid Red-Eyed Dice
        CardFilter diceTarget = (ctx, c) -> mine(ctx, c, ZoneType.MONSTER_ZONE) && c.isFaceUp() && speedroid(c)
                && !Filters.hasName(c, "Speedroid Red-Eyed Dice") && c.data.monster().hasLevel();
        add(r, 16725505L, on("red_eyed_dice", TRIGGER).optional().allowedInDamageStep()
                .when(HsrdScriptsB::normalOrSpecial)
                .condition(ctx -> !diceLevels(ctx, diceTarget).isEmpty())
                .cost(Cost.declaringEncoded("ygocraft.select.declare_level",
                        ctx -> diceLevels(ctx, diceTarget).stream().map(i -> "number:" + i).toList(),
                        (ctx, i) -> diceLevels(ctx, diceTarget).get(i)))
                .target(new Targeting(1, 1, (ctx, c) -> diceTarget.test(ctx, c) && ctx.level(c) != ctx.costValue(), null).chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.zone() == ZoneType.MONSTER_ZONE && t.isFaceUp()) ctx.setLevelThisTurn(t, ctx.costValue());
                }));

        // Hi-Speedroid Chanbara
        add(r, 42110604L,
                rule("once", RestrictionKind.SPECIAL_SUMMON_ONCE_PER_TURN_BY_NAME, (ctx, c) -> c == ctx.source()),
                rule("twice", RestrictionKind.SECOND_ATTACK, Filters.self()),
                on("chanbara_blade", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START
                                && (ctx.attacker() == ctx.source() || ctx.attackTarget() == ctx.source()))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStats(ctx.source(), 200, 0); }),
                on("chanbara_recover", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD)
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.BANISHED) && c.isFaceUp() && speedroid(c)))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
                        }));
    }

    private static List<CardInstance> terrortopTargets(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && speedroid(c) && !Filters.hasName(c, "Speedroid Terrortop")
                && ctx.addable(c)).toList();
    }

    private static List<CardInstance> foeAttackPosition(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> c.isFaceUp() && c.position() == BattlePosition.FACE_UP_ATTACK).toList();
    }

    private static List<Integer> diceLevels(EffectContext ctx, CardFilter f) {
        List<CardInstance> mine = me(ctx).monsters().stream().filter(c -> f.test(ctx, c)).toList();
        return IntStream.rangeClosed(1, 6).filter(i -> mine.stream().anyMatch(c -> ctx.level(c) != i)).boxed().toList();
    }

    /** Synchros VENT faisables avec {@code tuner} et cette carte seulement ({@code onField} : le Syntoniseur est arrivé). */
    private static List<CardInstance> windSynchros(EffectContext ctx, CardInstance tuner, boolean onField) {
        List<CardInstance> mats = List.of(ctx.source(), tuner);
        return me(ctx).extraDeck().stream()
                .filter(s -> ctx.hasAttribute(s, com.ygocraft.engine.card.Attribute.WIND))
                .filter(s -> onField ? ctx.synchroMaterialSets(s).stream().anyMatch(set -> set.size() == 2 && set.containsAll(mats))
                        : ctx.synchroPossibleWith(s, mats))
                .toList();
    }

    // ------------------------------------------------------------------ Résonateurs

    private static void resonators(CardScriptRegistry r) {
        // Red Resonator
        CardFilter small = (ctx, c) -> c.data.isMonster() && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c);
        add(r, 40975574L,
                on("red_summon", TRIGGER).optional().specialSummons()
                        .when(HsrdScriptsB::normal)
                        .condition(ctx -> freeZone(ctx) && me(ctx).hand().stream().anyMatch(c -> small.test(ctx, c)))
                        .resolve(ctx -> {
                            List<CardInstance> found = me(ctx).hand().stream().filter(c -> small.test(ctx, c)).toList();
                            if (!freeZone(ctx) || found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }),
                on("red_heal", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type().isSpecial())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.effectiveAtk(c) > 0))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp() && ctx.effectiveAtk(t) > 0)
                                ctx.gainLifePoints(ctx.controller(), ctx.effectiveAtk(t));
                        }));

        // Synkron Resonator
        CardFilter resonator = (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && c.data.isMonster() && Filters.isArchetype(c, "Resonator")
                && !Filters.hasName(c, "Synkron Resonator");
        add(r, 77360173L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> !ctx.usedOncePerDuel(way(ctx)) && synchroOnField(ctx)),
                on("way", CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && ctx.summonedByOwnProcedure(ctx.source()))
                        ctx.markUsedOncePerDuel(way(ctx));
                }),
                on("synkron_recover", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .target(Targeting.exactly(1, resonator))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
                        }));

        // Chain Resonator
        CardFilter chain = (ctx, c) -> c.data.isMonster() && Filters.isArchetype(c, "Resonator") && !Filters.hasName(c, "Chain Resonator")
                && ctx.canBeSpecialSummoned(c);
        add(r, 13764881L, on("chain_resonator", TRIGGER).optional().specialSummons()
                .when((ctx, e) -> normal(ctx, e) && synchroOnField(ctx))
                .condition(ctx -> freeZone(ctx) && me(ctx).deck().stream().anyMatch(c -> chain.test(ctx, c)))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> chain.test(ctx, c)).toList();
                    if (!freeZone(ctx) || found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Mirror Resonator
        add(r, 40159926L,
                mirror("grave_mres#hand", ZoneType.HAND).fromHand(),
                mirror("grave_mres#grave", ZoneType.GRAVEYARD),
                on("mirror_level", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.opponent()
                                && c.data.monster().hasLevel()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t) && t.isFaceUp())
                                ctx.setCardCounter(ctx.source(), EffectContext.SYNCHRO_LEVEL_COUNTER + ctx.state().turnNumber(), t.data.monster().level());
                        }));
    }

    /** Mirror Resonator : depuis la main ou le Cimetière (une fois par tour pour les deux). */
    private static EffectDefinition.Builder mirror(String key, ZoneType from) {
        return on(key, IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == from && freeZone(ctx) && ctx.canBeSpecialSummoned(ctx.source())
                        && ctx.state().player(ctx.opponent()).monsters().stream().anyMatch(c -> c.isFaceUp() && ctx.wasSummonedFromExtra(c))
                        && me(ctx).monsters().stream().noneMatch(ctx::wasSummonedFromExtra))
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() != from || !freeZone(ctx) || !ctx.canBeSpecialSummoned(self)) return;
                    if (ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) ctx.banishWhenItLeaves(self);
                });
    }

    private static String way(EffectContext ctx) { return "hsrd_way:" + ctx.source().data.id() + ":" + ctx.state().turnNumber(); }

    private static boolean synchroOnField(EffectContext ctx) {
        return ctx.state().monstersOnField().stream()
                .anyMatch(c -> c.isFaceUp() && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO);
    }

    // ------------------------------------------------------------------ Red Dragon Archfiend

    private static void archfiends(CardScriptRegistry r) {
        // Hot Red Dragon Archfiend Abyss
        add(r, 9753964L,
                on("abyss_negate", QUICK).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.opponent()
                                && !c.isNormalMonster() && !ctx.effectsNegated(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                            int life = t.incarnation();
                            ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, (x, c) -> c == t && c.incarnation() == life);
                        }),
                on("abyss_revive", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                        .when(HsrdScriptsB::inflictedDamage)
                        .condition(ctx -> freeZone(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && c.data.isMonster() && c.data.monster().isTuner()
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> summonTarget(ctx, BattlePosition.FACE_UP_DEFENSE, true)));

        // Hot Red Dragon Archfiend Bane
        add(r, 36857073L,
                on("bane_revive", IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream().filter(ctx::canBeTributed).toList(),
                                1, (ctx, l) -> l.forEach(ctx::tribute)))
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && c.data.isMonster()
                                && Filters.isArchetype(c, "Red Dragon Archfiend") && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> summonTarget(ctx, BattlePosition.FACE_UP_ATTACK, false)),
                on("bane_tuners", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                        .when(HsrdScriptsB::inflictedDamage)
                        .condition(ctx -> freeZones(ctx) >= 2 && !baneDeck(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> fromDeck = baneDeck(ctx);
                            if (freeZones(ctx) < 2 || fromDeck.isEmpty()) return;
                            CardInstance a = ctx.select("ygocraft.select.special_summon", fromDeck, 1, 1).getFirst();
                            CardInstance b = ctx.select("ygocraft.select.special_summon", baneGrave(ctx, a.data.monster().level()), 1, 1).getFirst();
                            ctx.specialSummonTogether(List.of(a, b), ctx.controller(),
                                    List.of(BattlePosition.FACE_UP_DEFENSE, BattlePosition.FACE_UP_DEFENSE));
                            ctx.shuffleDeck(ctx.controller());
                        }));
    }

    private static boolean inflictedDamage(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent();
    }

    private static boolean defenseTuner(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && c.data.monster().isTuner() && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE);
    }

    private static List<CardInstance> baneGrave(EffectContext ctx, int level) {
        return me(ctx).graveyard().stream().filter(c -> defenseTuner(ctx, c) && c.data.monster().level() == level).toList();
    }

    private static List<CardInstance> baneDeck(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> defenseTuner(ctx, c) && !baneGrave(ctx, c.data.monster().level()).isEmpty()).toList();
    }

    // ------------------------------------------------------------------ Magies et Pièges

    private static void spellsAndTraps(CardScriptRegistry r) {
        // Speed Recovery
        add(r, 88204302L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> freeZone(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && speedroid(c) && c.data.isMonster()
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> summonTarget(ctx, BattlePosition.FACE_UP_ATTACK, false)),
                on("grave_recovery", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !ctx.sentToGraveyardThisTurn(ctx.source()))
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && speedroid(c) && c.data.isMonster()))
                        .resolve(ctx -> {
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
                        }));

        // Shock Surprise : bannir 1 ou 2 « Speedroid » (coût), cibler autant de cartes
        CardFilter onField = (ctx, c) -> c.zone().isOnField() && c != ctx.source();
        Targeting surprise = new Targeting(1, 2, onField, (ctx, s) -> ctx.costValue() == 0 || s.size() == ctx.costValue()).chosenAfterCost();
        add(r, 15609017L, on("activate", CARD_ACTIVATION).destroysSpellTraps(ctx -> true).threatensMonsters(MonsterThreat.ANY_MONSTER)
                .cost(Cost.chooseUpTo("ygocraft.select.banish_cost",
                        ctx -> ctx.banishableGraveyardMonsters((x, c) -> speedroid(c)),
                        ctx -> Math.min(2, surprise.candidates(ctx).size()),
                        (ctx, chosen) -> {
                            chosen.forEach(ctx::banish);
                            ctx.setCostValue(chosen.size());
                        }))
                .target(surprise)
                .resolve(ctx -> ctx.destroyAll(ctx.targets().stream().filter(ctx::isStillValidTarget).toList())));

        // Dice Roll Battle
        CardFilter roll = (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && speedroid(c) && c.data.isMonster() && !rollHand(ctx, c).isEmpty();
        add(r, 88482761L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(MrdScripts::opponentJustAttacked)
                        .target(Targeting.exactly(1, roll))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            List<CardInstance> tuners = rollHand(ctx, t);
                            if (tuners.isEmpty()) return;
                            CardInstance h = ctx.select("ygocraft.select.banish", tuners, 1, 1).getFirst();
                            List<CardInstance> synchros = rollSynchros(ctx, t.data.monster().level() + h.data.monster().level());
                            if (synchros.isEmpty()) return;
                            CardInstance s = ctx.select("ygocraft.select.special_summon", synchros, 1, 1).getFirst();
                            BattlePosition pos = ctx.choosePosition(s);
                            ctx.banish(t);
                            ctx.banish(h);
                            if (t.zone() == ZoneType.BANISHED && h.zone() == ZoneType.BANISHED) ctx.specialSummonFromExtra(s, pos);
                        }),
                on("grave_dicebattle", QUICK)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().turnPlayer() == ctx.opponent()
                                && ctx.state().phase() == Phase.BATTLE && ctx.state().battleStep() == BattleStep.BATTLE
                                && ctx.state().damageTiming() == null)
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.oneEach((ctx, c) -> attackSynchro(c) && c.controller() == ctx.controller(),
                                (ctx, c) -> attackSynchro(c) && c.controller() == ctx.opponent()))
                        .resolve(ctx -> {
                            CardInstance own = null, foe = null;
                            for (CardInstance c : ctx.targets()) {
                                if (!ctx.isStillValidTarget(c) || !attackSynchro(c)) return;
                                if (c.controller() == ctx.controller()) own = c; else foe = c;
                            }
                            if (own != null && foe != null) ctx.calculateBattle(foe, own);
                        }));

        // Red Cocoon
        add(r, 2542230L,
                on("activate", CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.MONSTER_ZONE) && c.isFaceUp()
                                && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO
                                && ctx.race(c) == com.ygocraft.engine.card.MonsterRace.DRAGON))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() == ZoneType.SPELL_TRAP_ZONE && ctx.isStillValidTarget(t) && t.isFaceUp())
                                ctx.equip(ctx.source(), t, 0, 0);
                        }),
                rule("cocoon_negate", RestrictionKind.NEGATES_EFFECTS, (ctx, c) -> c.controller() == ctx.opponent()
                        && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && cocoonBattles(ctx)),
                on("grave_cocoon", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.sentToGraveyardThisTurn(ctx.source()))
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && freeZone(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && c.data.isMonster()
                                && Filters.hasName(c, "Red Dragon Archfiend") && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> summonTarget(ctx, BattlePosition.FACE_UP_ATTACK, false)));
    }

    /** Le monstre équipé combat un monstre adverse (jusqu'à la fin de la Damage Step). */
    private static boolean cocoonBattles(EffectContext ctx) {
        CardInstance m = ctx.equippedMonster(ctx.source()), a = ctx.attacker(), t = ctx.attackTarget();
        return m != null && a != null && t != null && (a == m && t.controller() == ctx.opponent() || t == m && a.controller() == ctx.opponent());
    }

    private static boolean attackSynchro(CardInstance c) {
        return upAttack(c) && c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO;
    }

    private static List<CardInstance> rollSynchros(EffectContext ctx, int level) {
        return me(ctx).extraDeck().stream().filter(c -> c.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO
                && c.data.monster().level() == level && ctx.canBeSpecialSummonedFromExtra(c)).toList();
    }

    private static List<CardInstance> rollHand(EffectContext ctx, CardInstance grave) {
        return me(ctx).hand().stream().filter(h -> h.data.isMonster() && speedroid(h) && h.data.monster().isTuner()
                && !rollSynchros(ctx, grave.data.monster().level() + h.data.monster().level()).isEmpty()).toList();
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... defs) {
        List<EffectDefinition> built = new ArrayList<>();
        for (var d : defs) built.add(d.build());
        r.register(new SimpleScript(id, built));
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean speedroid(CardInstance c) { return Filters.isArchetype(c, SPEEDROID); }

    private static boolean freeZone(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static int freeZones(EffectContext ctx) {
        return (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean upAttack(CardInstance c) { return up(c) && c.position() == BattlePosition.FACE_UP_ATTACK; }

    /** « Your » : la carte de ce joueur dans cette zone (contrôlée sur le Terrain, possédée ailleurs). */
    private static boolean mine(EffectContext ctx, CardInstance c, ZoneType zone) {
        return c.zone() == zone && (zone == ZoneType.MONSTER_ZONE ? c.controller() : c.owner) == ctx.controller();
    }

    private static boolean normal(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE);
    }

    private static boolean normalOrSpecial(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && (normal(ctx, e) || s.type().isSpecial());
    }

    /** « Special Summon it » : la cible du Cimetière, en Position choisie ou imposée. */
    private static void summonTarget(EffectContext ctx, BattlePosition pos, boolean forced) {
        CardInstance t = ctx.target(0);
        if (t.zone() != ZoneType.GRAVEYARD || !ctx.isStillValidTarget(t) || !freeZone(ctx) || !ctx.canBeSpecialSummoned(t)) return;
        ctx.specialSummon(t, ctx.controller(), forced ? pos : ctx.choosePosition(t));
    }
}
