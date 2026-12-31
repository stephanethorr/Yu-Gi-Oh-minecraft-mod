package com.ygocraft.cards.bosh;

import com.ygocraft.cards.sovr.SovrScriptsD;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.DamageThreat;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Breakers of Shadow, lot A (decks Pendule, BOSH et BOSHSE). Clés « pend_ » = Effets Pendule (zone Pendule seulement).
 */
final class BoshScriptsA {
    private BoshScriptsA() {}

    private static final String MAGICIAN = "Magician", ODD = "Odd-Eyes", PAL = "Performapal", BLUE = "Blue-Eyes";

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean arch(CardInstance c, String x) { return Filters.isArchetype(c, x); }

    private static boolean pendulum(CardInstance c) { return c.data.isMonster() && c.data.monster().isPendulum(); }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static List<CardInstance> scales(EffectContext ctx, int p) { return ctx.state().player(p).pendulumScales(); }

    private static List<CardInstance> allScales(EffectContext ctx) {
        return Stream.concat(scales(ctx, 0).stream(), scales(ctx, 1).stream()).toList();
    }

    private static boolean otherMagician(EffectContext ctx) {
        return scales(ctx, ctx.controller()).stream().anyMatch(c -> c != ctx.source() && arch(c, MAGICIAN));
    }

    private static boolean inScale(EffectContext ctx, CardInstance c) { return scales(ctx, c.controller()).contains(c); }

    private static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> f) {
        return me(ctx).deck().stream().filter(f).filter(ctx::addable).toList();
    }

    /** Ajoute à la main des cartes du Deck, les montre et mélange. */
    private static void search(EffectContext ctx, List<CardInstance> cards) {
        cards.forEach(c -> { ctx.reveal(c); ctx.returnToHand(c); });
        ctx.shuffleDeck(ctx.controller());
    }

    private static boolean summoned(DuelEvent e, CardInstance c, SummonType... types) {
        return e instanceof DuelEvent.Summoned s && s.uid() == c.uid && (types.length == 0 || List.of(types).contains(s.type()));
    }

    static void register(CardScriptRegistry r) {
        nobledragon(r);
        oafdragon(r);
        skyIris(r);
        pendulumCall(r);
        dragons(r);
        pendulumSupport(r);
        others(r);
    }

    private static void nobledragon(CardScriptRegistry r) {
        card(r, 88935103L,
                on("pend_alone", EffectType.CONTINUOUS).restriction(RestrictionKind.DESTROYED_UNLESS, (ctx, c) -> otherMagician(ctx)),
                on("dragon_only", EffectType.CONTINUOUS).restriction(RestrictionKind.SYNCHRO_MATERIAL_ONLY_FOR,
                        (ctx, c) -> c.data.isMonster() && c.data.monster().race() == MonsterRace.DRAGON),
                on("to_bottom", EffectType.CONTINUOUS).restriction(RestrictionKind.SYNCHRO_MATERIAL_TO_BOTTOM_UNLESS, (ctx, c) -> arch(c, ODD)),
                nobledragonSummon("grave_shrink"), nobledragonSummon("hand_shrink"));
    }

    private static EffectDefinition.Builder nobledragonSummon(String key) {
        ZoneType from = key.startsWith("grave_") ? ZoneType.GRAVEYARD : ZoneType.HAND;
        var effect = on(key, EffectType.IGNITION).specialSummons()
                .condition(ctx -> ctx.source().zone() == from && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source()))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller() && arch(c, ODD)
                        && c.data.monster().hasLevel() && ctx.level(c) >= 7))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t) || ctx.level(t) < 4) return;
                    SovrScriptsD.changeLevel(ctx, t, -3);
                    CardInstance self = ctx.source();
                    if (self.zone() == from && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(self))
                        ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                });
        return from == ZoneType.HAND ? effect.fromHand() : effect;
    }

    private static void oafdragon(CardScriptRegistry r) {
        card(r, 14920218L,
                on("pend_recall", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> otherMagician(ctx) && !oafExtra(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> pool = oafExtra(ctx);
                            if (pool.isEmpty() || !inScale(ctx, ctx.source())) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", pool, 1, 1).getFirst();
                            ctx.reveal(c);
                            ctx.returnToHand(c);
                        }),
                on("fetch", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> summoned(e, ctx.source()) && e instanceof DuelEvent.Summoned s && s.type() != SummonType.SET
                                && s.type() != SummonType.FLIP)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && (arch(c, MAGICIAN) && pendulum(c) || arch(c, ODD))
                                && !Filters.hasName(c, "Oafdragon Magician") && ctx.addable(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) { ctx.reveal(t); ctx.returnToHand(t); }
                        }));
    }

    private static List<CardInstance> oafExtra(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(c -> c.isFaceUp() && pendulum(c) && (arch(c, MAGICIAN) || arch(c, ODD))
                && !Filters.hasName(c, "Oafdragon Magician") && ctx.addable(c)).toList();
    }

    private static void skyIris(CardScriptRegistry r) {
        card(r, 27813661L,
                on("activate", EffectType.CARD_ACTIVATION),
                on("veil", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT,
                        (ctx, c) -> c.controller() == ctx.controller() && inScale(ctx, c)
                                && (arch(c, MAGICIAN) || arch(c, PAL) || arch(c, ODD))),
                on("iris", EffectType.IGNITION).hardOncePerTurn().destroysTargets().destroysSpellTraps(ctx -> !ctx.targets().isEmpty())
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> !deck(ctx, c -> arch(c, ODD)).isEmpty())
                        .target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone().isOnField() && c.isFaceUp()
                                && c.controller() == ctx.controller()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.source().zone() != ZoneType.FIELD_ZONE || !ctx.isStillValidTarget(t) || !ctx.destroy(t)) return;
                            List<CardInstance> pool = deck(ctx, c -> arch(c, ODD));
                            if (!pool.isEmpty()) search(ctx, ctx.select("ygocraft.select.add_to_hand", pool, 1, 1));
                        }));
    }

    private static List<CardInstance> magicians(EffectContext ctx) {
        return deck(ctx, c -> pendulum(c) && arch(c, MAGICIAN));
    }

    private static void pendulumCall(CardScriptRegistry r) {
        card(r, 53208660L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> !ctx.activatedPendulumEffectThisTurn(MAGICIAN)
                        && magicians(ctx).stream().map(c -> c.data.name()).distinct().count() >= 2)
                .cost(com.ygocraft.cards.rds.RdsScriptsB.DISCARD_1)
                .resolve(ctx -> {
                    List<CardInstance> pool = magicians(ctx);
                    if (pool.stream().map(c -> c.data.name()).distinct().count() < 2) return;
                    CardInstance first = ctx.select("ygocraft.select.add_to_hand", pool, 1, 1).getFirst();
                    CardInstance second = ctx.select("ygocraft.select.add_to_hand",
                            pool.stream().filter(c -> !c.data.name().equals(first.data.name())).toList(), 1, 1).getFirst();
                    search(ctx, List.of(first, second));
                    ctx.restrictUntilEndOfTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                            (c2, c) -> c.controller() == c2.controller() && inScale(c2, c) && arch(c, MAGICIAN),
                            ctx.state().turnNumber() + 1);
                }));
    }

    private static void dragons(CardScriptRegistry r) {
        // Odd-Eyes Meteorburst Dragon
        card(r, 80696379L,
                on("meteor", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> summoned(e, ctx.source()) && ((DuelEvent.Summoned) e).type().isSpecial()
                                && me(ctx).freeMonsterZone() >= 0)
                        .target(Targeting.exactly(1, (ctx, c) -> inScale(ctx, c) && c.controller() == ctx.controller()
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                            if (up(ctx.source())) {
                                int uid = ctx.source().uid, life = ctx.source().incarnation();
                                ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, (c2, c) -> c.uid == uid && c.incarnation() == life);
                            }
                        }),
                on("silence", EffectType.CONTINUOUS).restriction(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED,
                        (ctx, c) -> ctx.state().phase() == Phase.BATTLE && c.controller() != ctx.controller()));

        // Odd-Eyes Absolute Dragon
        card(r, 16691074L,
                on("absolute", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared && up(ctx.source()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            if (!ctx.negateAttack() || me(ctx).freeMonsterZone() < 0) return;
                            List<CardInstance> pool = Stream.concat(me(ctx).hand().stream(), me(ctx).graveyard().stream())
                                    .filter(c -> c.data.isMonster() && arch(c, ODD) && ctx.canBeSpecialSummoned(c)).toList();
                            if (pool.isEmpty()) return;
                            List<CardInstance> chosen = ctx.select("ygocraft.select.special_summon", pool, 0, 1);
                            if (!chosen.isEmpty()) ctx.specialSummon(chosen.getFirst(), ctx.controller(), ctx.choosePosition(chosen.getFirst()));
                        }),
                on("xyz_mark", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (summoned(e, ctx.source(), SummonType.XYZ)) ctx.setCardCounter(ctx.source(), "xyz_summoned", 1);
                }),
                on("successor", EffectType.TRIGGER).optional().hardOncePerTurn().specialSummons().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                                && m.from() == ZoneType.MONSTER_ZONE && ctx.previousCardCounter(ctx.source(), "xyz_summoned") > 0)
                        .condition(ctx -> !successors(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> pool = successors(ctx);
                            if (pool.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", pool, 1, 1).getFirst();
                            ctx.specialSummonFromExtra(c, ctx.choosePosition(c));
                        }));

        // Master Pendulum, the Dracoslayer
        card(r, 75195825L,
                on("pend_slay", EffectType.IGNITION).destroysTargets().destroysSpellTraps(ctx -> !ctx.targets().isEmpty())
                        .condition(ctx -> ctx.cardCounter(ctx.source(), "slain") == 0 && inScale(ctx, ctx.source()))
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCardCounter(ctx.source(), "slain", 1)))
                        .target(Targeting.exactly(1, (ctx, c) -> allScales(ctx).contains(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (inScale(ctx, ctx.source()) && ctx.isStillValidTarget(t)) ctx.destroy(t);
                        }));

        // Odd-Eyes Gravity Dragon
        card(r, 23851033L,
                on("gravity", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .restriction(RestrictionKind.OPPONENT_CANNOT_RESPOND_TO_THIS_EFFECT, (ctx, c) -> false)
                        .when((ctx, e) -> summoned(e, ctx.source()) && ((DuelEvent.Summoned) e).type().isSpecial()
                                && !opponentSpellTraps(ctx).isEmpty())
                        .resolve(ctx -> opponentSpellTraps(ctx).forEach(ctx::returnToHand)),
                on("tax", EffectType.CONTINUOUS).restriction(RestrictionKind.OPPONENT_ACTIVATIONS_COST_500, (ctx, c) -> false));
    }

    private static List<CardInstance> successors(EffectContext ctx) {
        return me(ctx).extraDeck().stream().filter(c -> c.data.isMonster() && arch(c, ODD)
                && !Filters.hasName(c, "Odd-Eyes Absolute Dragon") && ctx.canBeSpecialSummonedFromExtra(c)).toList();
    }

    private static List<CardInstance> opponentSpellTraps(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).spellTraps().stream().distinct().toList();
    }

    private static void pendulumSupport(CardScriptRegistry r) {
        // Pendulum Storm
        card(r, 83461421L, on("activate", EffectType.CARD_ACTIVATION).destroysSpellTraps(ctx -> true)
                .condition(ctx -> !allScales(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> targets = allScales(ctx);
                    if (targets.isEmpty()) return;
                    ctx.destroyAll(targets);
                    if (targets.stream().allMatch(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE)) return;
                    List<CardInstance> foes = opponentSpellTraps(ctx).stream().filter(c -> c != ctx.source()).toList();
                    if (foes.isEmpty()) return;
                    List<CardInstance> chosen = ctx.select("ygocraft.select.destroy", foes, 0, 1);
                    if (!chosen.isEmpty()) { ctx.then(); ctx.destroy(chosen.getFirst()); }
                }));

        // Odd-Eyes Advent
        card(r, 16494704L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.tributesAllowed() && adventRituals(ctx).stream().anyMatch(m -> adventSet(ctx, m) != null))
                .resolve(ctx -> {
                    List<CardInstance> rituals = adventRituals(ctx).stream().filter(m -> adventSet(ctx, m) != null).toList();
                    if (rituals.isEmpty() || !ctx.tributesAllowed()) return;
                    CardInstance ritual = ctx.select("ygocraft.select.ritual_monster", rituals, 1, 1).getFirst();
                    List<CardInstance> pool = adventPool(ctx, ritual);
                    List<CardInstance> tributes = null;
                    for (int attempt = 0; attempt < 8 && tributes == null; attempt++) {
                        List<CardInstance> pick = ctx.select("ygocraft.select.ritual_tributes", pool, 1, pool.size());
                        if (adventValid(ctx, ritual, pick)) tributes = pick;
                    }
                    if (tributes == null) tributes = adventSet(ctx, ritual);
                    BattlePosition pos = ctx.choosePosition(ritual);
                    if (ctx.ritualSummonAll(List.of(ritual), tributes)) ctx.summonedInPosition(ritual, pos);
                }));

        // Pendulum Reborn
        card(r, 77826734L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !reborn(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> pool = reborn(ctx);
                    if (pool.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", pool, 1, 1).getFirst();
                    if (c.zone() == ZoneType.EXTRA_DECK) ctx.specialSummonFromExtra(c, ctx.choosePosition(c));
                    else ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                }));

        // Performapal Pendulum Sorcerer
        card(r, 47075569L,
                on("pend_cheer", EffectType.TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.type() == SummonType.PENDULUM && s.player() == ctx.controller()
                                && arch(ctx.state().card(s.uid()), PAL) && inScale(ctx, ctx.source()))
                        .resolve(ctx -> {
                            if (!inScale(ctx, ctx.source())) return;
                            me(ctx).monsters().stream().filter(c -> up(c) && arch(c, PAL))
                                    .forEach(c -> ctx.modifyStatsUntil(c, 1000, 0, EffectContext.Until.END_OF_TURN));
                        }),
                on("recruit", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep().destroysTargets()
                        .destroysSpellTraps(ctx -> !ctx.targets().isEmpty()).threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .when((ctx, e) -> summoned(e, ctx.source()) && ((DuelEvent.Summoned) e).type().isSpecial() && !pals(ctx).isEmpty())
                        .target(new Targeting(1, 2, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.controller())
                                .withSetRule((ctx, s) -> s.size() <= distinct(pals(ctx))))
                        .resolve(ctx -> {
                            List<CardInstance> hit = ctx.targets().stream().filter(ctx::isStillValidTarget).toList();
                            ctx.destroyAll(hit);
                            int count = (int) hit.stream().filter(c -> !c.zone().isOnField()).count();
                            List<CardInstance> pool = pals(ctx);
                            if (count == 0 || count > distinct(pool)) return;
                            List<CardInstance> chosen = new ArrayList<>();
                            for (int i = 0; i < count; i++) {
                                List<CardInstance> left = pool.stream()
                                        .filter(c -> chosen.stream().noneMatch(x -> x.data.name().equals(c.data.name()))).toList();
                                chosen.add(ctx.select("ygocraft.select.add_to_hand", left, 1, 1).getFirst());
                            }
                            search(ctx, chosen);
                        }));
    }

    private static long distinct(List<CardInstance> cards) { return cards.stream().map(c -> c.data.name()).distinct().count(); }

    private static List<CardInstance> pals(EffectContext ctx) {
        return deck(ctx, c -> c.data.isMonster() && arch(c, PAL) && !Filters.hasName(c, "Performapal Pendulum Sorcerer"));
    }

    private static List<CardInstance> reborn(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>(me(ctx).extraDeck().stream()
                .filter(c -> c.isFaceUp() && pendulum(c) && ctx.canBeSpecialSummonedFromExtra(c)).toList());
        if (me(ctx).freeMonsterZone() >= 0)
            me(ctx).graveyard().stream().filter(c -> pendulum(c) && ctx.canBeSpecialSummoned(c)).forEach(out::add);
        return out;
    }

    // ------------------------------------------------------------------ Odd-Eyes Advent

    private static List<CardInstance> adventRituals(EffectContext ctx) {
        return Stream.concat(me(ctx).hand().stream(), me(ctx).graveyard().stream())
                .filter(c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.RITUAL
                        && c.data.monster().race() == MonsterRace.DRAGON && ctx.ritualAllowed(c)).toList();
    }

    /** Terrain d'abord (libère des zones), main, puis « Odd-Eyes » de l'Extra Deck (si l'adversaire a 2+ monstres et pas vous). */
    private static List<CardInstance> adventPool(EffectContext ctx, CardInstance ritual) {
        List<CardInstance> pool = new ArrayList<>();
        for (CardInstance c : Stream.concat(me(ctx).monsters().stream(), me(ctx).hand().stream()).toList())
            if (c != ritual && pendulum(c) && c.data.monster().hasLevel() && ctx.canBeTributed(c)) pool.add(c);
        if (me(ctx).monsters().isEmpty() && ctx.state().player(ctx.opponent()).monsters().size() >= 2)
            me(ctx).extraDeck().stream().filter(c -> c.data.isMonster() && arch(c, ODD) && c.data.monster().hasLevel()).forEach(pool::add);
        return pool;
    }

    /** Niveaux au moins égaux, sans Sacrifice inutile (RITPROC_GREATER), et une zone libre une fois partis. */
    private static boolean adventValid(EffectContext ctx, CardInstance ritual, List<CardInstance> set) {
        int sum = set.stream().mapToInt(ctx::level).sum(), need = ctx.level(ritual);
        boolean room = me(ctx).freeMonsterZone() >= 0 || set.stream().anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE);
        return room && sum >= need && set.stream().allMatch(c -> sum - ctx.level(c) < need);
    }

    private static List<CardInstance> adventSet(EffectContext ctx, CardInstance ritual) {
        return solve(ctx, ritual, adventPool(ctx, ritual), 0, new ArrayList<>());
    }

    private static List<CardInstance> solve(EffectContext ctx, CardInstance ritual, List<CardInstance> pool, int from,
                                            List<CardInstance> picked) {
        if (!picked.isEmpty() && picked.stream().mapToInt(ctx::level).sum() >= ctx.level(ritual))
            return adventValid(ctx, ritual, picked) ? List.copyOf(picked) : null;
        for (int i = from; i < pool.size(); i++) {
            picked.add(pool.get(i));
            List<CardInstance> found = solve(ctx, ritual, pool, i + 1, picked);
            picked.removeLast();
            if (found != null) return found;
        }
        return null;
    }

    private static void others(CardScriptRegistry r) {
        // Traptrix Rafflesia
        card(r, 6511113L,
                on("untrapped", EffectType.CONTINUOUS).restriction(RestrictionKind.UNAFFECTED_BY_TRAPS,
                        (ctx, c) -> c == ctx.source() && ctx.overlayCount(c) > 0),
                on("sisters_hold", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT, BoshScriptsA::sister),
                on("sisters_stand", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, BoshScriptsA::sister),
                on("sisters_hide", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, BoshScriptsA::sister),
                on("rafflesia", EffectType.QUICK).oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .destroysSpellTraps(ctx -> true)
                        .cost(Cost.sending(Cost.chooseSet("ygocraft.select.rafflesia",
                                ctx -> Stream.concat(ctx.source().overlayUnits().stream(), holes(ctx).stream()).toList(), 2,
                                ctx -> !ctx.source().overlayUnits().isEmpty() && !holes(ctx).isEmpty(),
                                (ctx, chosen) -> chosen.stream().filter(c -> c.zone() == ZoneType.DECK).count() == 1,
                                (ctx, chosen) -> {
                                    for (CardInstance c : chosen)
                                        if (c.zone() == ZoneType.DECK) {
                                            ctx.setCostValue(c.uid);
                                            ctx.payCopiedMarking(c);
                                        }
                                    for (CardInstance c : chosen)
                                        if (c.zone() == ZoneType.OVERLAY) ctx.detachMaterial(c);
                                        else ctx.sendToGraveyard(c);
                                    ctx.shuffleDeck(ctx.controller());
                                }), ctx -> holes(ctx)))
                        .target(Targeting.copying(ctx -> ctx.trapTargeting(ctx.state().card(ctx.costValue()))))
                        .resolve(ctx -> ctx.copyTrap(ctx.state().card(ctx.costValue()))));

        // Cyber Dragon Infinity : « 3 Level 6 LIGHT Machine » et l'Invocation sur « Cyber Dragon Nova » sont lues par MaterialRules
        card(r, 10443957L,
                on("infinity_atk", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 200 * ctx.overlayCount(ctx.source()), ctx -> 0),
                on("absorb", EffectType.IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c != ctx.source() && c.position().isAttack() && !c.isToken()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t) && up(t) && t.position().isAttack())
                                ctx.attachMaterial(t, ctx.source());
                        }),
                on("negate", EffectType.QUICK).oncePerTurn().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.ANY_MONSTER).allowedInDamageStep()
                        .condition(ctx -> up(ctx.source()) && ctx.respondingTo() != null)
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            var link = ctx.respondingTo();
                            if (link == null) return;
                            CardInstance card = link.source();
                            int life = card.incarnation();
                            ctx.negateActivation(link);
                            if (card.zone().isOnField() && card.incarnation() == life) ctx.destroy(card);
                        }));

        // Timebreaker Magician
        card(r, 80335817L,
                on("pend_guard", EffectType.CONTINUOUS).restriction(RestrictionKind.FIRST_OPPONENT_EFFECT_DESTRUCTION_SAVED,
                        (ctx, c) -> c.controller() == ctx.controller() && pendulum(c)),
                on("double", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> summoned(e, ctx.source(), SummonType.PENDULUM) && ctx.wasPendulumSummonedAloneFromHand(ctx.source()))
                        .resolve(ctx -> { if (up(ctx.source())) ctx.setFinalAtk(ctx.source(), 2 * ctx.source().data.monster().atk()); }),
                on("timeslip", EffectType.IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && ctx.canBanish())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c != ctx.source()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!up(ctx.source()) || !ctx.isStillValidTarget(t)) return;
                            ctx.banishUntilNextStandby(t, ctx.controller());
                            ctx.banishUntilNextStandby(ctx.source(), ctx.controller());
                        }));

        // Beacon of White
        card(r, 50371210L,
                on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && blueInGrave(ctx) >= 3
                                && me(ctx).spellTraps().stream().noneMatch(c -> c != ctx.source() && c.isFaceUp()
                                && Filters.hasName(c, "Beacon of White")))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && arch(c, BLUE) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE) return;
                            if (!ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                            ctx.negateEffects(t);
                            ctx.equip(ctx.source(), t, 0, 0);
                            ctx.setCardCounter(ctx.source(), "linked", t.uid + 1);
                        }),
                on("only_one", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_ATTACK,
                        (ctx, c) -> c.controller() == ctx.controller() && ctx.equippedMonster(ctx.source()) != c),
                on("volleys", EffectType.CONTINUOUS).restriction(RestrictionKind.EQUIPPED_ATTACKS_PER_GRAVE_MATCH,
                        (ctx, c) -> c.data.isMonster() && arch(c, BLUE)),
                on("fade", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.alsoJustLeftField((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardMoved m) || m.uid() != ctx.source().uid || !m.from().isOnField() || m.to().isOnField())
                        return;
                    int linked = ctx.previousCardCounter(ctx.source(), "linked");
                    CardInstance held = linked > 0 ? ctx.state().card(linked - 1) : null;
                    if (held != null && held.zone() == ZoneType.MONSTER_ZONE) ctx.banish(held);
                })));

        // Deskbot 007
        card(r, 97588916L,
                on("pend_lock_unnegatable", EffectType.CONTINUOUS)
                        .restriction(RestrictionKind.CONTROLLER_CANNOT_PENDULUM_SUMMON_MATCHING, (ctx, c) -> !arch(c, "Deskbot")),
                on("deskbot_boost", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 500 * (int) me(ctx).graveyard().stream().filter(c -> arch(c, "Deskbot")).count(), ctx -> 0),
                on("deskbot_wall", EffectType.CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_ATTACK_TARGET,
                        (ctx, c) -> c != ctx.source() && up(c) && c.controller() == ctx.controller() && arch(c, "Deskbot")),
                on("pierce", EffectType.CONTINUOUS).restriction(RestrictionKind.PIERCING, Filters.self()));

        // Tuning Magician
        card(r, 54941203L,
                tuningSummon("grave_tune"), tuningSummon("hand_tune"),
                on("gift", EffectType.TRIGGER).recoversLp((ctx, p) -> p == ctx.opponent()).inflictsDamage(DamageThreat.CONTROLLER)
                        .when((ctx, e) -> summoned(e, ctx.source(), SummonType.NORMAL, SummonType.TRIBUTE, SummonType.SPECIAL,
                                SummonType.PENDULUM))
                        .resolve(ctx -> {
                            int before = ctx.state().player(ctx.opponent()).lifePoints();
                            ctx.gainLifePoints(ctx.opponent(), 400);
                            if (ctx.state().player(ctx.opponent()).lifePoints() > before) {
                                ctx.then();
                                ctx.inflictDamage(ctx.controller(), 400);
                            }
                        }));

        // Black Illusion
        card(r, 32754886L, on("activate", EffectType.CARD_ACTIVATION)
                .condition(ctx -> !illusions(ctx).isEmpty())
                .resolve(ctx -> {
                    for (CardInstance m : illusions(ctx)) {
                        int uid = m.uid, life = m.incarnation();
                        EffectParts.CardFilter it = (c2, c) -> c.uid == uid && c.incarnation() == life;
                        ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE, it);
                        ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN, it);
                        ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_OPPONENT_CARDS, it);
                    }
                }));

        // Al-Lumi'raj
        card(r, 25795273L, on("drain", EffectType.CONTINUOUS).perCardAura((ctx, c) -> {
            if (!up(c)) return 0;
            return -300 * (c.data.monster().isXyz() ? c.rank() : ctx.level(c));
        }));
    }

    private static boolean sister(EffectContext ctx, CardInstance c) {
        return up(c) && c.controller() == ctx.controller() && arch(c, "Traptrix") && !Filters.hasName(c, "Traptrix Rafflesia");
    }

    private static List<CardInstance> holes(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.isHoleTrap(c.data) && ctx.canCopyHoleTrap(c)).toList();
    }

    private static int blueInGrave(EffectContext ctx) {
        return (int) me(ctx).graveyard().stream().filter(c -> c.data.isMonster() && arch(c, BLUE)).count();
    }

    private static List<CardInstance> illusions(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> up(c) && ctx.race(c) == MonsterRace.SPELLCASTER
                && ctx.hasAttribute(c, Attribute.DARK) && ctx.effectiveAtk(c) >= 2000).toList();
    }

    private static EffectDefinition.Builder tuningSummon(String key) {
        ZoneType from = key.startsWith("grave_") ? ZoneType.GRAVEYARD : ZoneType.HAND;
        var effect = on("grave_tune".equals(key) ? "grave_tune#grave" : "grave_tune#hand", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> ctx.source().zone() == from && me(ctx).freeMonsterZone() >= 0 && ctx.canBeSpecialSummoned(ctx.source())
                        && scales(ctx, ctx.controller()).stream().filter(c -> arch(c, MAGICIAN)).count() == 2)
                .resolve(ctx -> {
                    CardInstance self = ctx.source();
                    if (self.zone() != from || me(ctx).freeMonsterZone() < 0) return;
                    if (ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self))) ctx.banishWhenItLeaves(self);
                });
        return from == ZoneType.HAND ? effect.fromHand() : effect;
    }
}
