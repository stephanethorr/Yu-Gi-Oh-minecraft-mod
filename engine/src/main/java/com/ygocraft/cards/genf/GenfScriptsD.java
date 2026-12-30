package com.ygocraft.cards.genf;

import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;

/** Generation Force, lot D. */
final class GenfScriptsD {
    private GenfScriptsD() {}

    private static final String ATTACKED = "genf_attacked", FUSED = "genf_fused", COUNTER = "counters";

    static void register(CardScriptRegistry r) {
        // Elemental HERO Flash
        r.register(SimpleScript.of(69572169L, on("flash", EffectType.TRIGGER).optional()
                .when((ctx, e) -> destroyedByBattleToGrave(ctx, e))
                .cost(Cost.chooseSet("ygocraft.select.banish", GenfScriptsD::otherHeroes, 3,
                        ctx -> otherHeroes(ctx).stream().map(c -> c.data.name()).distinct().count() >= 3,
                        (ctx, s) -> s.stream().map(c -> c.data.name()).distinct().count() == 3,
                        (ctx, s) -> { ctx.banish(ctx.source()); s.forEach(ctx::banish); }))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && c.data.isSpell() && c.data.spellType() == SpellType.NORMAL))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build()));

        // Vision HERO Trinity
        r.register(SimpleScript.of(46759931L,
                on("double", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FUSION) {
                        ctx.setCardCounter(ctx.source(), FUSED, 1);
                        ctx.setFinalAtkThisTurn(ctx.source(), 2 * ctx.originalAtk(ctx.source()));
                    }
                }).build(),
                rule("triple", RestrictionKind.THIRD_ATTACK, (ctx, c) -> c == ctx.source() && ctx.cardCounter(c, FUSED) == 1),
                rule("no_direct", RestrictionKind.CANNOT_ATTACK_DIRECTLY, Filters.self())));

        // Phantom Magician
        r.register(SimpleScript.of(24103628L, on("call", EffectType.TRIGGER).optional().specialSummons()
                .when((ctx, e) -> destroyedByBattleToGrave(ctx, e))
                .condition(ctx -> !weakHeroes(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = weakHeroes(ctx);
                    if (options.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Elemental HERO Nova Master
        r.register(SimpleScript.of(1945387L, on("draw", EffectType.TRIGGER).drawsCards()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.byBattle() && up(ctx.source())
                        && ctx.destroyedByBattleThisTurn(ctx.source()).stream().anyMatch(c -> c.uid == d.uid() && ctx.controllerWhenItLeftTheField(c) == ctx.opponent()))
                .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));

        // Masked HERO Goka / Vapor : seulement par Mask Change
        r.register(SimpleScript.of(58147549L, maskedOnly(),
                on("blaze", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 100 * (int) me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "HERO")).count(), ctx -> 0).build()));
        r.register(SimpleScript.of(10920352L, maskedOnly(), rule("mist", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, Filters.self())));

        // Vision HERO Adoration
        r.register(SimpleScript.of(45170821L, on("drain", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.oneEach((ctx, c) -> up(c) && c.controller() == ctx.opponent(),
                        (ctx, c) -> up(c) && c.controller() == ctx.controller() && c != ctx.source() && Filters.isArchetype(c, "HERO")))
                .resolve(ctx -> {
                    CardInstance foe = null, mine = null;
                    for (CardInstance t : ctx.targets()) {
                        if (!ctx.isStillValidTarget(t) || !up(t)) return;
                        if (t.controller() == ctx.opponent()) foe = t; else mine = t;
                    }
                    if (foe == null || mine == null) return;
                    int atk = ctx.effectiveAtk(mine);
                    ctx.modifyStatsUntil(foe, -atk, -atk, EffectContext.Until.END_OF_TURN);
                }).build()));

        // Mask Change
        r.register(SimpleScript.of(21143940L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.controller() == ctx.controller()
                        && Filters.isArchetype(c, "HERO") && !masked(ctx, attributeForMask(ctx, c)).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || t.zone() != ZoneType.MONSTER_ZONE) return;
                    Attribute a = attributeForMask(ctx, t);
                    int uid = t.uid;
                    ctx.sendToGraveyard(t);
                    CardInstance after = ctx.state().card(uid);
                    if (after != null && after.zone() == ZoneType.MONSTER_ZONE) return;    // pas parti par cet effet
                    ctx.then();
                    ctx.andThen(next -> {
                        List<CardInstance> options = masked(next, a);
                        if (options.isEmpty()) return;
                        CardInstance m = next.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                        next.specialSummonProperly(m, next.controller(), next.choosePosition(m));
                    });
                }).build()));

        // A Hero Lives
        r.register(SimpleScript.of(8949584L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> me(ctx).monsters().stream().noneMatch(CardInstance::isFaceUp) && !deckHeroes(ctx).isEmpty())
                .cost(Cost.of(ctx -> true, ctx -> ctx.payLifePoints(me(ctx).lifePoints() / 2)))
                .resolve(ctx -> {
                    List<CardInstance> options = deckHeroes(ctx);
                    if (options.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Blue-Blooded Oni
        r.register(SimpleScript.of(7953868L,
                on("shy", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE || s.type() == SummonType.FLIP))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_UP_DEFENSE); }).build(),
                on("raise", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.detach", ctx -> me(ctx).monsters().stream().flatMap(m -> m.overlayUnits().stream()).toList(), 1,
                                (ctx, one) -> one.forEach(ctx::detachMaterial)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                                && c.data.monster().hasLevel() && c.data.monster().level() == 4 && c.data.monster().race() == MonsterRace.ZOMBIE
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build()));

        // Airorca
        r.register(SimpleScript.of(84747429L, on("hunt", EffectType.IGNITION).oncePerTurn().destroysTargets()
                .destroysSpellTraps(ctx -> true).threatensMonsters()
                .condition(ctx -> up(ctx.source()))
                .cost(Cost.choose("ygocraft.select.banish", ctx -> me(ctx).hand().stream().filter(c -> c.data.isMonster() && sea(ctx, c)).toList(), 1,
                        (ctx, one) -> one.forEach(ctx::banish)))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !t.isFaceUp()) return;
                    ctx.destroy(t);
                    ctx.then();
                    if (up(ctx.source())) ctx.banishUntilNextStandby(ctx.source(), ctx.controller());
                }).build()));

        // Piercing Moray
        r.register(SimpleScript.of(69846323L,
                on("feed", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.tribute", ctx -> me(ctx).monsters().stream().filter(c -> sea(ctx, c)).toList(), 1,
                                (ctx, one) -> one.forEach(ctx::tribute)))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.modifyStats(ctx.source(), 600, 0); }).build(),
                rule("pierce", RestrictionKind.PIERCING, Filters.self())));

        // Raigeki Bottle
        r.register(SimpleScript.of(11741041L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("charge", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a && ctx.state().card(a.attackerUid()) != null
                            && ctx.state().card(a.attackerUid()).controller() == ctx.controller())
                        ctx.setCardCounter(ctx.source(), COUNTER, ctx.cardCounter(ctx.source(), COUNTER) + 1);
                }).build(),
                on("unleash", EffectType.QUICK).threatensMonsters()
                        .condition(ctx -> ctx.source().zone().isOnField() && ctx.source().isFaceUp() && ctx.cardCounter(ctx.source(), COUNTER) >= 4
                                && !foe(ctx).monsters().isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> true, ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(ctx -> ctx.destroyAll(List.copyOf(foe(ctx).monsters()))).build()));

        // Past Image
        r.register(SimpleScript.of(50292967L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && ctx.race(c) == MonsterRace.PSYCHIC))
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    // la prochaine Standby Phase est celle de l'autre joueur, sauf si on est avant la nôtre (Draw Phase)
                    int turn = ctx.state().turnPlayer();
                    ctx.banishUntilNextStandby(t, ctx.state().phase() == Phase.DRAW ? turn : 1 - turn);
                }).build()));

        // Skystarray
        r.register(SimpleScript.of(47349310L,
                rule("fly", RestrictionKind.CAN_ATTACK_DIRECTLY, Filters.self()),
                attackNote(true),
                endOfBattle("leave", true, ctx -> ctx.banishUntilNextStandby(ctx.source(), ctx.controller()))));

        // Big Jaws
        r.register(SimpleScript.of(51254277L, attackNote(false), endOfBattle("vanish", false, ctx -> ctx.banish(ctx.source()))));

        // Underworld Egg Clutch
        r.register(SimpleScript.of(51324455L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE
                        && m.to() == ZoneType.BANISHED && ctx.state().card(m.uid()) != null && sea(ctx, ctx.state().card(m.uid()))
                        && ctx.wasFaceUpWhenItLeftTheField(ctx.state().card(m.uid()))
                        && ctx.controllerWhenItLeftTheField(ctx.state().card(m.uid())) == ctx.controller())
                        && !deckSea(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = deckSea(ctx);
                    if (options.isEmpty()) return;
                    CardInstance c = ctx.selectRevealed("ygocraft.select.add_to_hand", options, 1, 1).getFirst();
                    ctx.returnToHand(c);
                    ctx.shuffleDeck(ctx.controller());
                }).build()));

        // Future Glow
        r.register(SimpleScript.of(64107820L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .cost(Cost.choose("ygocraft.select.banish", ctx -> me(ctx).graveyard().stream()
                                .filter(c -> c.data.isMonster() && c.data.monster().race() == MonsterRace.PSYCHIC && ctx.canBanishFromGraveyard()).toList(), 1,
                                (ctx, one) -> {
                                    ctx.setCardCounter(ctx.source(), COUNTER, ctx.level(one.getFirst()));
                                    ctx.banish(one.getFirst());
                                })).build(),
                on("glow", EffectType.CONTINUOUS).scalingAura((ctx, c) -> up(c) && c.controller() == ctx.controller() && ctx.race(c) == MonsterRace.PSYCHIC,
                        ctx -> 200 * ctx.cardCounter(ctx.source(), COUNTER), ctx -> 0).build()));

        // Star Changer : une entrée par effet
        r.register(SimpleScript.of(63485233L, starChange("up", 1), starChange("down", -1)));

        // Treaty on Uniform Nomenclature
        r.register(SimpleScript.of(13685271L, on("activate", EffectType.CARD_ACTIVATION).destroysSpellTraps(ctx -> true)
                .condition(ctx -> treaty(ctx) > 0 && !foeSpellTraps(ctx).isEmpty())
                .resolve(ctx -> {
                    int n = treaty(ctx);
                    List<CardInstance> st = foeSpellTraps(ctx);
                    if (n == 3) ctx.destroyAll(st);
                    else if (n == 2 && !st.isEmpty()) ctx.destroy(ctx.select("ygocraft.select.destroy", st, 1, 1).getFirst());
                }).build()));

        // United Front
        r.register(SimpleScript.of(86474024L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return link != null && link.effect().type() == EffectType.CARD_ACTIVATION && link.source().data.isTrap() && sameLevelPair(ctx);
                })
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo())).build()));

        // Curse of the Circle
        r.register(SimpleScript.of(12863633L, on("activate", EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    ctx.forbidTribute(t, false);
                    ctx.forbidSynchroMaterial(t);
                }).build()));

        // Asleep at the Switch
        r.register(SimpleScript.of(99657399L, on("activate", EffectType.CARD_ACTIVATION).destroysTargets().threatensMonsters()
                .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.LifePointsChanged l
                        && l.player() == ctx.opponent() && l.newLp() > l.oldLp()))
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByOpponent())))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build()));

        // Thunder Short
        r.register(SimpleScript.of(20264508L, on("activate", EffectType.CARD_ACTIVATION).inflictsDamage((ctx, p) -> p == ctx.opponent())
                .condition(ctx -> !foe(ctx).monsters().isEmpty())
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 400 * foe(ctx).monsters().size())).build()));

        // Pain Painter (le nom « Plaguespreader Zombie » est lu par Filters.nameOf)
        r.register(SimpleScript.of(21620076L, on("paint", EffectType.IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()))
                .target(Targeting.upTo(2, (ctx, c) -> up(c) && c.controller() == ctx.controller() && c != ctx.source()
                        && c.data.monster().hasLevel() && ctx.race(c) == MonsterRace.ZOMBIE))
                .resolve(ctx -> {
                    for (CardInstance t : ctx.targets()) {
                        if (!ctx.isStillValidTarget(t) || !up(t)) continue;
                        ctx.setLevelThisTurn(t, 2);
                        ctx.setCardCounter(t, DuelEngine.ZOMBIE_SYNCHRO_ONLY, ctx.state().turnNumber());
                    }
                }).build()));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, com.ygocraft.engine.effect.EffectParts.CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f).build();
    }

    private static EffectDefinition maskedOnly() { return rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean sea(EffectContext ctx, CardInstance c) {
        if (!c.data.isMonster()) return false;
        MonsterRace r = c.zone() == ZoneType.MONSTER_ZONE ? ctx.race(c) : c.data.monster().race();
        return r == MonsterRace.FISH || r == MonsterRace.SEA_SERPENT || r == MonsterRace.AQUA;
    }

    private static boolean destroyedByBattleToGrave(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardDestroyed d && d.byBattle() && d.uid() == ctx.source().uid && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static List<CardInstance> otherHeroes(EffectContext ctx) {
        return me(ctx).graveyard().stream().filter(c -> c != ctx.source() && c.data.isMonster() && Filters.isArchetype(c, "Elemental HERO")).toList();
    }

    private static List<CardInstance> weakHeroes(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "HERO") && c.data.monster().atk() <= 1000
                && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
    }

    private static List<CardInstance> deckHeroes(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Elemental HERO")
                && c.data.monster().hasLevel() && c.data.monster().level() <= 4 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> deckSea(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> sea(ctx, c) && c.data.monster().hasLevel() && c.data.monster().level() <= 4).toList();
    }

    private static Attribute attributeForMask(EffectContext ctx, CardInstance c) { return c.isFaceUp() ? ctx.attribute(c) : c.data.monster().attribute(); }

    private static List<CardInstance> masked(EffectContext ctx, Attribute a) {
        return me(ctx).extraDeck().stream().filter(c -> Filters.isArchetype(c, "Masked HERO") && c.data.monster().attribute() == a).toList();
    }

    private static EffectDefinition attackNote(boolean directOnly) {
        return on("note", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
            if (e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid && (!directOnly || a.targetUid() < 0))
                ctx.setCardCounter(ctx.source(), ATTACKED, ctx.state().turnNumber());
            // attaque redirigée vers un monstre (Replay) : plus une attaque directe
            if (directOnly && e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.victimUid() >= 0)
                ctx.setCardCounter(ctx.source(), ATTACKED, 0);
        }).build();
    }

    private static EffectDefinition endOfBattle(String key, boolean directOnly, java.util.function.Consumer<EffectContext> action) {
        return on(key, EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.BATTLE && p.step() == BattleStep.END
                        && up(ctx.source()) && ctx.cardCounter(ctx.source(), ATTACKED) == ctx.state().turnNumber())
                .resolve(ctx -> { if (up(ctx.source())) action.accept(ctx); }).build();
    }

    private static EffectDefinition starChange(String key, int delta) {
        return on(key, EffectType.CARD_ACTIVATION)
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.data.monster().hasLevel() && (delta > 0 || ctx.level(c) > 1)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t) || delta < 0 && ctx.level(t) <= 1) return;
                    int fixed = ctx.cardCounter(t, DuelEngine.LEVEL_FIXED_KEY);
                    int base = fixed > 0 ? fixed : t.data.monster().level();
                    ctx.setCardCounter(t, DuelEngine.LEVEL_FIXED_KEY, Math.max(1, base + delta));
                }).build();
    }

    /** 3 : exactement 3 monstres face recto de même nom (tout) ; sinon 2 : exactement 2 (une carte) ; sinon 0. */
    private static int treaty(EffectContext ctx) {
        List<String> names = me(ctx).monsters().stream().filter(c -> c.isFaceUp() && !c.isToken()).map(Filters::nameOf).toList();
        int best = 0;
        for (String n : names) {
            int k = java.util.Collections.frequency(names, n);
            if (k == 3) return 3;
            if (k == 2) best = 2;
        }
        return best;
    }

    private static List<CardInstance> foeSpellTraps(EffectContext ctx) {
        return List.copyOf(foe(ctx).spellTraps());
    }

    private static boolean sameLevelPair(EffectContext ctx) {
        List<Integer> levels = new ArrayList<>();
        for (CardInstance c : me(ctx).monsters()) {
            int l = c.isFaceUp() ? ctx.level(c) : 0;
            if (l > 0 && levels.contains(l)) return true;
            levels.add(l);
        }
        return false;
    }
}
