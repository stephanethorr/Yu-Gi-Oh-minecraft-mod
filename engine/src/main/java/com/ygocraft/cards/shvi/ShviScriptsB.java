package com.ygocraft.cards.shvi;

import com.ygocraft.cards.crms.CrmsScriptsA;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.Fusions;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

/** Shining Victories, lot B : Vitesseroid, Clair de Lune, Musique. */
final class ShviScriptsB {
    private ShviScriptsB() {}

    private static final String LUNA = "Lunalight";

    static void register(CardScriptRegistry r) {
        speedroids(r);
        lunalights(r);
        dancers(r);
        others(r);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(SimpleScript.of(id, Stream.of(effects).map(EffectDefinition.Builder::build).toArray(EffectDefinition[]::new)));
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f);
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean up(CardInstance c) { return c != null && c.zone().isOnField() && c.isFaceUp(); }

    private static boolean upMonster(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean room(EffectContext ctx) { return me(ctx).freeMonsterZone() >= 0; }

    private static boolean arch(CardInstance c, String x) { return Filters.isArchetype(c, x); }

    private static boolean monsterOf(CardInstance c, String x) { return c.data.isMonster() && arch(c, x); }

    private static boolean mine(EffectContext ctx, CardInstance c, ZoneType z) { return c.zone() == z && c.owner == ctx.controller(); }

    private static boolean self(EffectContext ctx, int uid) { return uid == ctx.source().uid; }

    private static List<CardInstance> where(List<CardInstance> l, Predicate<CardInstance> p) { return l.stream().filter(p).toList(); }

    private static void summonOne(EffectContext ctx, List<CardInstance> options) {
        if (options.isEmpty() || !room(ctx)) return;
        CardInstance c = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
        ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
    }

    private static void returnTarget(EffectContext ctx) {
        if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
    }

    private static EffectDefinition.Builder banishSelf(String key) {
        return on(key, IGNITION).hardOncePerTurn().specialSummons().condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                .cost(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source())));
    }

    // =========================================================================== Vitesseroid

    private static void speedroids(CardScriptRegistry r) {
        // Speedroid Den-Den Daiko Duke
        add(r, 59640711L, banishSelf("grave_daiko").condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && !tuners(ctx).isEmpty())
                .resolve(ctx -> summonOne(ctx, tuners(ctx))));

        // Speedroid Pachingo-Kart
        add(r, 85034450L, on("pachingo", IGNITION).oncePerTurn().destroysTargets()
                .condition(ctx -> upMonster(ctx.source()))
                .cost(Cost.choose("ygocraft.select.discard", ctx -> where(me(ctx).hand(),
                        c -> c.data.isMonster() && c.data.monster().race() == com.ygocraft.engine.card.MonsterRace.MACHINE), 1,
                        (ctx, l) -> ctx.discard(l.getFirst())))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); })
                .threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.TARGETED_MONSTER));

        // Hi-Speedroid Puzzle — « synchro » : Invoqué Synchro sur le Terrain.
        add(r, 86943389L,
                on("puzzle_track", CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    CardInstance s = ctx.source();
                    if (e instanceof DuelEvent.Summoned m && self(ctx, m.uid()) && m.type() == SummonType.SYNCHRO)
                        ctx.setCardCounter(s, "synchro", 1);
                })),
                on("puzzle_double", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.START
                                && spinning(ctx) != null)
                        .resolve(ctx -> {
                            if (upMonster(ctx.source()))
                                ctx.setFinalAtkUntilDamageStepEnds(ctx.source(), 2 * ctx.effectiveAtk(ctx.source()));
                        }),
                on("grave_puzzle", TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.source().zone() == ZoneType.GRAVEYARD && ctx.previousCardCounter(ctx.source(), "synchro") == 1
                                && ctx.sentToGraveyardThisTurn(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && monsterOf(c, "Speedroid")
                                && !Filters.hasName(c, "Hi-Speedroid Puzzle") && ctx.addable(c)))
                        .resolve(ShviScriptsB::returnTarget));

        // Re-dyce-cle
        add(r, 85704698L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .condition(ShviScriptsB::room)
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && monsterOf(c, "Speedroid")
                                && ctx.isTuner(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !room(ctx)) return;
                            if (!ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                            ctx.negateEffects(t);
                            int die = ctx.rollDie();
                            if (upMonster(t)) ctx.setLevelThisTurn(t, die);
                        }),
                on("grave_dyce", QUICK).specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !windSynchros(ctx).isEmpty())
                        .cost(Cost.of(ctx -> ctx.canBanishFromGraveyard(), ctx -> ctx.banish(ctx.source())))
                        .resolve(ctx -> {
                            List<CardInstance> options = windSynchros(ctx);
                            if (options.isEmpty()) return;
                            CardInstance s = ctx.select("ygocraft.select.synchro_monster", options, 1, 1).getFirst();
                            List<List<CardInstance>> sets = new ArrayList<>(speedroidSets(ctx, s));
                            List<CardInstance> mats = new ArrayList<>();
                            while (true) {
                                List<CardInstance> next = sets.stream().filter(set -> set.containsAll(mats)).flatMap(List::stream)
                                        .filter(c -> !mats.contains(c)).distinct().toList();
                                boolean complete = sets.stream().anyMatch(set -> set.size() == mats.size() && set.containsAll(mats));
                                if (next.isEmpty()) break;
                                List<CardInstance> pick = ctx.select("ygocraft.select.synchro_material", next, complete ? 0 : 1, 1);
                                if (pick.isEmpty()) break;
                                mats.add(pick.getFirst());
                            }
                            ctx.synchroSummon(s, mats, ctx.choosePosition(s));
                        }));
    }

    private static List<CardInstance> tuners(EffectContext ctx) {
        return Stream.concat(me(ctx).hand().stream(), me(ctx).graveyard().stream())
                .filter(c -> monsterOf(c, "Speedroid") && ctx.isTuner(c) && !Filters.hasName(c, "Speedroid Den-Den Daiko Duke")
                        && ctx.canBeSpecialSummoned(c)).toList();
    }

    /** Le monstre Invoqué Spécialement que la source affronte, sinon null. */
    private static CardInstance spinning(EffectContext ctx) {
        CardInstance s = ctx.source(), a = ctx.attacker(), t = ctx.attackTarget();
        CardInstance foe = a == s ? t : t == s ? a : null;
        return upMonster(s) && foe != null && ctx.wasSpecialSummoned(foe) ? foe : null;
    }

    private static List<List<CardInstance>> speedroidSets(EffectContext ctx, CardInstance s) {
        return ctx.synchroMaterialSets(s).stream().filter(set -> set.stream().allMatch(c -> c.zone() == ZoneType.MONSTER_ZONE
                && c.controller() == ctx.controller()) && set.stream().anyMatch(c -> arch(c, "Speedroid") && ctx.isTuner(c))).toList();
    }

    private static List<CardInstance> windSynchros(EffectContext ctx) {
        return where(me(ctx).extraDeck(), s -> s.data.monster().frame() == com.ygocraft.engine.card.MonsterFrame.SYNCHRO
                && s.data.monster().attribute() == com.ygocraft.engine.card.Attribute.WIND && !speedroidSets(ctx, s).isEmpty());
    }

    // =========================================================================== Clair de Lune

    private static void lunalights(CardScriptRegistry r) {
        // Lunalight Blue Cat
        add(r, 11439455L,
                on("blue_cat", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && self(ctx, s.uid()) && s.type().isSpecial())
                        .target(Targeting.exactly(1, (ctx, c) -> upMonster(c) && c.controller() == ctx.controller() && arch(c, LUNA)
                                && !Filters.hasName(c, "Lunalight Blue Cat")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && upMonster(t)) ctx.setFinalAtkThisTurn(t, 2 * ctx.originalAtk(t));
                        }),
                on("blue_cat_deck", TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when(CrmsScriptsA::destroyedOnField)
                        .condition(ctx -> room(ctx) && !fromDeck(ctx).isEmpty())
                        .resolve(ctx -> { summonOne(ctx, fromDeck(ctx)); ctx.shuffleDeck(ctx.controller()); }));

        // Lunalight Purple Butterfly
        add(r, 48427163L,
                boost("butterfly_hand").fromHand().condition(ctx -> ctx.source().zone() == ZoneType.HAND),
                boost("butterfly_field").condition(ctx -> upMonster(ctx.source())),
                banishSelf("grave_butterfly").condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx) && !fromHand(ctx).isEmpty())
                        .resolve(ctx -> summonOne(ctx, fromHand(ctx))));

        // Lunalight White Rabbit
        add(r, 84812868L,
                on("rabbit_revive", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && self(ctx, s.uid()) && s.type() == SummonType.NORMAL)
                        .condition(ShviScriptsB::room)
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && monsterOf(c, LUNA)
                                && !Filters.hasName(c, "Lunalight White Rabbit") && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                        }),
                on("rabbit_bounce", IGNITION).oncePerTurn()
                        .condition(ctx -> upMonster(ctx.source()) && otherLunalights(ctx) > 0)
                        .target(new Targeting(1, 6, (ctx, c) -> c.controller() == ctx.opponent()
                                && (c.zone() == ZoneType.SPELL_TRAP_ZONE || c.zone() == ZoneType.FIELD_ZONE),
                                (ctx, chosen) -> chosen.size() <= otherLunalights(ctx)))
                        .resolve(ctx -> {
                            List<CardInstance> l = where(ctx.targets(), c -> c != null && ctx.isStillValidTarget(c));
                            l.forEach(ctx::returnToHand);
                        }));

        // Lunalight Black Sheep
        add(r, 11317977L,
                sheep("sheep_recover").condition(ctx -> !graveLunalights(ctx).isEmpty())
                        .resolve(ctx -> addOne(ctx, graveLunalights(ctx))),
                sheep("sheep_poly").condition(ctx -> !polys(ctx).isEmpty())
                        .resolve(ctx -> {
                            if (polys(ctx).isEmpty()) return;
                            addOne(ctx, polys(ctx));
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("grave_sheep", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && self(ctx, m.uid()) && m.to() == ZoneType.GRAVEYARD
                                && ctx.fusionMaterialsInGraveyard().contains(ctx.source()))
                        .condition(ctx -> !sheepMaterial(ctx).isEmpty())
                        .resolve(ctx -> addOne(ctx, sheepMaterial(ctx))));

        // Lunalight Wolf
        add(r, 47705572L,
                rule("pend_lock_unnegatable", RestrictionKind.CONTROLLER_CANNOT_PENDULUM_SUMMON_MATCHING, (ctx, c) -> !arch(c, LUNA)),
                on("pend_wolf_fusion", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> inPendulumZone(ctx) && !Fusions.options(ctx, ShviScriptsB::lunaFusion, wolfPool(ctx)).isEmpty())
                        .resolve(ctx -> {
                            if (!inPendulumZone(ctx)) return;
                            List<CardInstance> options = Fusions.options(ctx, ShviScriptsB::lunaFusion, wolfPool(ctx));
                            if (options.isEmpty()) return;
                            CardInstance f = ctx.select("ygocraft.select.fusion_monster", options, 1, 1).getFirst();
                            List<CardInstance> mats = Fusions.materials(ctx, f, wolfPool(ctx));
                            BattlePosition pos = ctx.choosePosition(f);
                            if (ctx.fusionSummonBanishingFromFieldOrGraveyard(f, mats)) ctx.summonedInPosition(f, pos);
                        }),
                rule("pierce", RestrictionKind.PIERCING, (ctx, c) -> upMonster(ctx.source()) && c.controller() == ctx.controller() && arch(c, LUNA)));

        // Lunalight Tiger
        add(r, 83190280L,
                on("pend_tiger", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> inPendulumZone(ctx) && room(ctx))
                        .target(Targeting.exactly(1, ShviScriptsB::revivable))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!inPendulumZone(ctx) || !ctx.isStillValidTarget(t) || !room(ctx)) return;
                            if (!ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                            ctx.negateEffects(t);
                            ctx.forbidAttackUntilTurn(t, Integer.MAX_VALUE);
                            ctx.destroyAtEndPhaseOfTurn(t, ctx.state().turnNumber());
                        }),
                on("tiger_revive", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().specialSummons()
                        // Pendule : détruite, elle part face recto dans l'Extra Deck (« on the field » comprend la Zone Pendule)
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && self(ctx, d.uid())
                                && ctx.zoneWhenItLeftTheField(ctx.source()) != null && ctx.zoneWhenItLeftTheField(ctx.source()).isOnField())
                        .condition(ShviScriptsB::room)
                        .target(Targeting.exactly(1, ShviScriptsB::revivable))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && room(ctx)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));
    }

    private static boolean revivable(EffectContext ctx, CardInstance c) {
        return mine(ctx, c, ZoneType.GRAVEYARD) && monsterOf(c, LUNA) && ctx.canBeSpecialSummoned(c);
    }

    private static boolean inPendulumZone(EffectContext ctx) { return me(ctx).pendulumScales().contains(ctx.source()) && ctx.source().isFaceUp(); }

    private static boolean lunaFusion(CardInstance f) { return arch(f, LUNA); }

    private static List<CardInstance> wolfPool(EffectContext ctx) {
        List<CardInstance> l = new ArrayList<>(me(ctx).monsters());
        if (ctx.canBanishFromGraveyard()) l.addAll(where(me(ctx).graveyard(), c -> c.data.isMonster()));
        return l;
    }

    private static List<CardInstance> fromDeck(EffectContext ctx) {
        return where(me(ctx).deck(), c -> monsterOf(c, LUNA) && ctx.canBeSpecialSummoned(c));
    }

    private static List<CardInstance> fromHand(EffectContext ctx) {
        return where(me(ctx).hand(), c -> monsterOf(c, LUNA) && ctx.canBeSpecialSummoned(c));
    }

    private static EffectDefinition.Builder boost(String key) {
        return on(key, IGNITION)
                .cost(Cost.sending(Cost.of(ctx -> true, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .target(Targeting.exactly(1, (ctx, c) -> upMonster(c) && c != ctx.source() && c.controller() == ctx.controller() && arch(c, LUNA)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && upMonster(t))
                        ctx.modifyStatsUntil(t, 1000, 0, EffectContext.Until.END_OF_TURN);
                });
    }

    private static int otherLunalights(EffectContext ctx) {
        List<CardInstance> l = new ArrayList<>(me(ctx).monsters());
        l.addAll(me(ctx).spellTraps());
        me(ctx).pendulumScales().stream().filter(c -> !l.contains(c)).forEach(l::add);
        return (int) l.stream().filter(c -> c != ctx.source() && c.isFaceUp() && arch(c, LUNA)).count();
    }

    private static EffectDefinition.Builder sheep(String key) {
        return on(key, IGNITION).fromHand().condition(ctx -> ctx.source().zone() == ZoneType.HAND)
                .cost(Cost.of(ctx -> true, ctx -> ctx.discard(ctx.source())));
    }

    private static List<CardInstance> graveLunalights(EffectContext ctx) {
        return where(me(ctx).graveyard(), c -> monsterOf(c, LUNA) && !Filters.hasName(c, "Lunalight Black Sheep") && ctx.addable(c));
    }

    private static List<CardInstance> polys(EffectContext ctx) {
        return where(me(ctx).deck(), c -> Filters.hasName(c, "Polymerization") && ctx.addable(c));
    }

    private static List<CardInstance> sheepMaterial(EffectContext ctx) {
        return Stream.concat(where(me(ctx).extraDeck(), c -> c.isFaceUp() && c.data.isMonster() && c.data.monster().isPendulum()).stream(),
                        me(ctx).graveyard().stream())
                .filter(c -> monsterOf(c, LUNA) && !Filters.hasName(c, "Lunalight Black Sheep") && ctx.addable(c)).toList();
    }

    private static void addOne(EffectContext ctx, List<CardInstance> options) {
        if (!options.isEmpty()) ctx.returnToHand(ctx.select("ygocraft.select.add_to_hand", options, 1, 1).getFirst());
    }

    // =========================================================================== Fusions

    private static void dancers(CardScriptRegistry r) {
        // Bloom Prima the Melodious Choir
        add(r, 24672164L,
                on("prima_atk", CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> upMonster(ctx.source()) ? 300 * ctx.cardCounter(ctx.source(), EffectContext.UNTIL_FACE_DOWN) : 0, ctx -> 0),
                rule("prima_twice", RestrictionKind.SECOND_ATTACK, Filters.self()),
                on("prima_track", CONTINUOUS).onEvent(EventListener.evenIfNegated((ctx, e) -> {
                    // annulée : le bonus est perdu pour de bon (EDOPro : RESET_DISABLE)
                    if (ctx.effectsNegated(ctx.source())) ctx.setCardCounter(ctx.source(), EffectContext.UNTIL_FACE_DOWN, 0);
                    if (e instanceof DuelEvent.Summoned m && self(ctx, m.uid()) && m.type() == SummonType.FUSION)
                    {
                        ctx.setCardCounter(ctx.source(), "fused", 1);
                        ctx.setCardCounter(ctx.source(), EffectContext.UNTIL_FACE_DOWN, ctx.fusionMaterialCount(ctx.source()));
                    }
                })),
                on("prima_recover", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && self(ctx, m.uid()) && m.to() == ZoneType.GRAVEYARD
                                && ctx.previousCardCounter(ctx.source(), "fused") == 1)
                        .target(Targeting.exactly(1, (ctx, c) -> mine(ctx, c, ZoneType.GRAVEYARD) && monsterOf(c, "Melodious") && ctx.addable(c)))
                        .resolve(ShviScriptsB::returnTarget));

        // Lunalight Cat Dancer
        add(r, 51777272L,
                rule("cat_shield", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, Filters.self()),
                frenzy("cat_dance").cost(Cost.choose("ygocraft.select.tribute_cost", ctx -> where(me(ctx).monsters(),
                        c -> c != ctx.source() && arch(c, LUNA) && c.isFaceUp() && ctx.canBeTributed(c)), 1,
                        (ctx, l) -> ctx.tribute(l.getFirst()))),
                on("cat_burn", TRIGGER).inflictsDamage(com.ygocraft.engine.effect.EffectParts.DamageThreat.OPPONENT)
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && self(ctx, a.attackerUid()))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 100)));

        // Lunalight Panther Dancer
        add(r, 97165977L,
                rule("panther_shield", RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT, Filters.self()),
                frenzy("panther_dance"),
                on("panther_grow", TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && upMonster(ctx.source())
                                && ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                .anyMatch(c -> c.uid == d.uid() && ctx.controllerWhenItLeftTheField(c) == ctx.opponent()))
                        .resolve(ctx -> {
                            if (upMonster(ctx.source()))
                                ctx.modifyStatsUntil(ctx.source(), 200, 0, EffectContext.Until.END_OF_BATTLE_PHASE);
                        }));

        // Lunalight Leo Dancer
        add(r, 24550676L,
                rule("fusion_only", RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, (ctx, by) -> false),
                rule("leo_veil", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, Filters.self()),
                rule("leo_shield", RestrictionKind.CANNOT_BE_DESTROYED_BY_OPPONENT_EFFECT, Filters.self()),
                rule("leo_twice", RestrictionKind.SECOND_ATTACK, Filters.self()),
                on("leo_roar", TRIGGER).optional().oncePerTurn().allowedInDamageStep().threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.timing() == DamageStepTiming.END
                                && upMonster(ctx.source()) && ctx.attacker() == ctx.source() && ctx.attackTarget() != null)
                        .condition(ctx -> !specials(ctx).isEmpty())
                        .resolve(ctx -> ctx.destroyAll(specials(ctx))));
    }

    private static List<CardInstance> specials(EffectContext ctx) {
        return where(ctx.state().player(ctx.opponent()).monsters(), ctx::wasSpecialSummoned);
    }

    /** « Once per turn, during your Main Phase 1 » : bouclier unique des monstres adverses et attaques sur tous, deux fois. */
    private static EffectDefinition.Builder frenzy(String key) {
        return on(key, IGNITION).oncePerTurn()
                .condition(ctx -> upMonster(ctx.source()) && ctx.state().phase() == Phase.MAIN1 && ctx.state().turnNumber() > 1
                        && !ctx.isRuleActive(RestrictionKind.NO_BATTLE_PHASE))
                .resolve(ctx -> {
                    int foe = ctx.opponent();
                    ctx.restrictThisTurn(RestrictionKind.ONCE_PER_TURN_BATTLE_INDESTRUCTIBLE,
                            (x, c) -> c.controller() == foe && c.zone() == ZoneType.MONSTER_ZONE);
                    CardInstance s = ctx.source();
                    if (!upMonster(s)) return;
                    int uid = s.uid, life = s.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.ATTACKS_ALL_MONSTERS_TWICE, (x, c) -> c.uid == uid && c.incarnation() == life);
                });
    }

    // =========================================================================== Magies, Pièges, autres

    private static void others(CardScriptRegistry r) {
        // Fortissimo
        add(r, 11493868L,
                on("activate", CARD_ACTIVATION),
                on("fortissimo_up", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> upMonster(c) && c.controller() == ctx.controller() && arch(c, "Melodious")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t) && upMonster(t))
                                ctx.modifyStatsUntil(t, 800, 0, EffectContext.Until.NEXT_OWN_STANDBY);
                        }),
                on("fortissimo_fuse", IGNITION).specialSummons()
                        .condition(ctx -> up(ctx.source()) && !Fusions.options(ctx, f -> arch(f, "Melodious"), me(ctx).monsters()).isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> true, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(ctx -> {
                            List<CardInstance> options = Fusions.options(ctx, f -> arch(f, "Melodious"), me(ctx).monsters());
                            if (options.isEmpty()) return;
                            CardInstance f = ctx.select("ygocraft.select.fusion_monster", options, 1, 1).getFirst();
                            List<CardInstance> mats = Fusions.materials(ctx, f, List.copyOf(me(ctx).monsters()));
                            BattlePosition pos = ctx.choosePosition(f);
                            if (ctx.fusionSummonFromField(f, mats)) ctx.summonedInPosition(f, pos);
                        }));

        // Lunalight Reincarnation Dance
        add(r, 11193246L, on("activate", CARD_ACTIVATION).hardOncePerTurn().allowedInDamageStep()
                .condition(ctx -> !deckLunalights(ctx).isEmpty() && ctx.recentEvents().stream().anyMatch(e -> {
                    if (!(e instanceof DuelEvent.CardDestroyed d)) return false;
                    CardInstance c = ctx.state().card(d.uid());
                    return c != null && ctx.zoneWhenItLeftTheField(c) == ZoneType.MONSTER_ZONE
                            && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
                }))
                .resolve(ctx -> {
                    List<CardInstance> found = deckLunalights(ctx);
                    if (found.isEmpty()) return;
                    ctx.select("ygocraft.select.add_to_hand", found, 1, Math.min(2, found.size())).forEach(ctx::returnToHand);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Geargianchor
        add(r, 92693205L,
                on("anchor_hide", IGNITION).oncePerTurn()
                        .condition(ctx -> upMonster(ctx.source()) && !ctx.source().isToken())
                        .resolve(ctx -> { if (upMonster(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE); }),
                on("anchor_burst", EffectType.FLIP).optional().destroysTargets().threatensMonsters()
                        .condition(ctx -> otherGeargias(ctx) > 0)
                        .resolve(ctx -> {
                            int n = otherGeargias(ctx);
                            List<CardInstance> all = new ArrayList<>(ctx.state().player(0).monsters());
                            all.addAll(ctx.state().player(1).monsters());
                            if (n == 0 || all.isEmpty()) return;
                            ctx.destroyAll(ctx.select("ygocraft.select.destroy", all, 1, Math.min(n, all.size())));
                        }));

        // Cuben — chaque dé interdit un Niveau de plus tant qu'elle reste face recto (masque de bits).
        add(r, 17530001L,
                on("cuben_roll", IGNITION).oncePerTurn()
                        .condition(ctx -> upMonster(ctx.source()))
                        .resolve(ctx -> {
                            CardInstance s = ctx.source();
                            if (!upMonster(s)) return;
                            int die = ctx.rollDie();
                            ctx.setCardCounter(s, EffectContext.UNTIL_FACE_DOWN, ctx.cardCounter(s, EffectContext.UNTIL_FACE_DOWN) | 1 << die);
                        }),
                rule("cuben_lock", RestrictionKind.NOBODY_CAN_SUMMON_MATCHING, (ctx, c) -> {
                    int mask = upMonster(ctx.source()) ? ctx.cardCounter(ctx.source(), EffectContext.UNTIL_FACE_DOWN) : 0;
                    int level = mask == 0 || !c.data.isMonster() ? 0 : ctx.level(c);
                    return level >= 1 && level <= 6 && (mask & 1 << level) != 0;
                }));

        // Relinkuriboh
        add(r, 50185950L,
                on("relink_draw", TRIGGER).drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Tributed t && self(ctx, t.uid()))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)),
                rule("grave_relink_guard", RestrictionKind.BANISH_FROM_GRAVE_TO_GUARD_IN_BATTLE, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE
                        && c.controller() == ctx.controller()));
    }

    private static List<CardInstance> deckLunalights(EffectContext ctx) {
        return where(me(ctx).deck(), c -> monsterOf(c, LUNA) && ctx.addable(c));
    }

    private static int otherGeargias(EffectContext ctx) {
        return (int) me(ctx).monsters().stream().filter(c -> c != ctx.source() && c.isFaceUp() && arch(c, "Geargia")).count();
    }
}
