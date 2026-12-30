package com.ygocraft.cards.jotl;

import com.ygocraft.cards.dcr.DcrScriptsF;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.rds.RdsScriptsE;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.effect.EffectParts.StatAura;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.Set;

/** Judgment of the Light, lot A : les Bujin, puis le reste. */
final class JotlScriptsA {
    private JotlScriptsA() {}

    private static final String SHARK = DuelEngine.SHOWN_COUNTER + "counter";
    private static final Set<MonsterRace> BEASTS = Set.of(MonsterRace.BEAST, MonsterRace.BEAST_WARRIOR, MonsterRace.WINGED_BEAST);

    static void register(CardScriptRegistry r) {
        bujin(r);
        others(r);
    }

    private static void bujin(CardScriptRegistry r) {
        // Bujin Yamato
        add(r, 32339440L,
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                on("yamato_search", EffectType.TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.controller() && up(ctx.source()))
                        .condition(ctx -> !deck(ctx, c -> bujinMonster(c)).isEmpty())
                        .resolve(ctx -> {
                            if (!search(ctx, deck(ctx, c -> bujinMonster(c)))) return;
                            ctx.andThen(next -> {
                                List<CardInstance> hand = next.state().player(next.controller()).hand();
                                if (!hand.isEmpty())
                                    next.sendToGraveyard(next.select("ygocraft.select.send_to_graveyard", List.copyOf(hand), 1, 1).getFirst());
                            });
                        }).build());

        // Bujingi Quilin
        add(r, 69723159L, on("grave_destroy", EffectType.IGNITION).hardOncePerTurn()
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.state().player(ctx.controller()).monsters().stream()
                        .anyMatch(c -> up(c) && bujin(c) && ctx.race(c) == MonsterRace.BEAST_WARRIOR))
                .cost(banishSelf())
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.isFaceUp() && c.controller() == ctx.opponent()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.destroy(t);
                }).build());

        // Bujingi Turtle
        add(r, 5818294L, on("grave_negate", EffectType.QUICK)
                .condition(ctx -> {
                    var link = ctx.respondingTo();
                    return ctx.source().zone() == ZoneType.GRAVEYARD && link != null && link.targetUids().stream().anyMatch(uid -> {
                        CardInstance t = ctx.state().card(uid);
                        return t != null && up(t) && bujin(t) && t.controller() == ctx.controller();
                    });
                })
                .cost(banishSelf())
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateEffect(ctx.respondingTo()); }).build());

        // Bujingi Wolf
        add(r, 32202803L, rule("pack", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                (ctx, c) -> c != ctx.source() && up(c) && c.controller() == ctx.controller() && BEASTS.contains(ctx.race(c))));

        // Bujingi Crane
        add(r, 68601507L, on("crane", EffectType.QUICK).fromHand().allowedInDamageStep()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION
                        && battlingBujin(ctx) != null)
                .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .resolve(ctx -> {
                    CardInstance m = battlingBujin(ctx);
                    if (m != null) ctx.modifyStatsUntil(m, 2 * ctx.originalAtk(m) - ctx.effectiveAtk(m), 0,
                            EffectContext.Until.END_OF_DAMAGE_CALCULATION);
                }).build());

        // Bujingi Ophidian (pas de Battle Phase au 1er tour)
        add(r, 94096616L, on("direct", EffectType.IGNITION).fromHand()
                .condition(ctx -> ctx.source().zone() == ZoneType.HAND && ctx.state().phase() == Phase.MAIN1 && ctx.state().turnNumber() > 1)
                .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone() == ZoneType.HAND, ctx -> ctx.sendToGraveyard(ctx.source()))))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && bujin(c) && c.controller() == ctx.controller()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !up(t)) return;
                    int uid = t.uid, body = t.incarnation();
                    ctx.restrictThisTurn(RestrictionKind.CAN_ATTACK_DIRECTLY, (x, c) -> c.uid == uid && c.incarnation() == body);
                }).build());

        // Bujintei Susanowo
        add(r, 75840616L,
                rule("unique", RestrictionKind.UNIQUE_FACE_UP, (ctx, c) -> false),
                rule("all", RestrictionKind.ATTACKS_ALL_MONSTERS, Filters.self()),
                on("susa_seek", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && !deck(ctx, c -> bujinMonster(c)).isEmpty())
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            var found = deck(ctx, c -> bujinMonster(c));
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.susanowo_card", found, 1, 1).getFirst();
                            if (ctx.isRuleActive(RestrictionKind.NO_DECK_TO_GRAVEYARD) || ctx.chooseOption(ctx.controller(), "ygocraft.select.susanowo",
                                    List.of("ygocraft.option.add_to_hand", "ygocraft.option.deck_to_grave")) == 0) {
                                ctx.reveal(c);
                                ctx.returnToHand(c);
                            } else ctx.sendToGraveyard(c);
                            ctx.shuffleDeck(ctx.controller());
                        }).build());

        // Bujincarnation
        add(r, 73906480L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.state().player(ctx.controller()).monsters().isEmpty()
                        && !ctx.state().player(ctx.opponent()).monsters().isEmpty() && zones(ctx) >= 2)
                .target(Targeting.oneEach(
                        (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && bujinMonster(c) && ctx.canBeSpecialSummoned(c),
                        (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller() && bujinMonster(c)
                                && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    var back = ctx.targets().stream().filter(c -> ctx.isStillValidTarget(c) && ctx.canBeSpecialSummoned(c)).toList();
                    if (back.size() != 2 || zones(ctx) < 2) return;
                    var positions = back.stream().map(ctx::choosePosition).toList();
                    for (int i = 0; i < 2; i++)
                        if (ctx.specialSummon(back.get(i), ctx.controller(), positions.get(i)))
                            ctx.restrictXyzMaterialToRaces(back.get(i), BEASTS);
                }).build());

        // Bujin Regalia - The Sword
        add(r, 30338466L,
                on("regalia_add", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && bujinMonster(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build(),
                on("regalia_bury", EffectType.CARD_ACTIVATION)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.owner == ctx.controller()
                                && bujinMonster(c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToGraveyard(ctx.target(0)); }).build());

        // Bujinfidel
        add(r, 66727115L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> !fodder(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.tribute", JotlScriptsA::fodder, 1, (ctx, chosen) -> {
                    ctx.setCardCounter(ctx.source(), "tributed", chosen.getFirst().uid);
                    ctx.tribute(chosen.getFirst());
                }))
                .target(Targeting.exactly(1, (ctx, c) -> {
                    CardInstance t = ctx.state().card(ctx.cardCounter(ctx.source(), "tributed"));
                    return revivable(ctx, c) && (t == null || !c.data.name().equals(t.data.name()));
                }).chosenAfterCost())
                .resolve(ctx -> {
                    CardInstance t = ctx.targets().isEmpty() ? null : ctx.target(0);
                    if (t != null && ctx.isStillValidTarget(t) && zones(ctx) > 0)
                        ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                }).build());

        // Bujingi Warg
        add(r, 80555062L, rule("guard", RestrictionKind.CANNOT_BE_DESTROYED_BY_EFFECT,
                (ctx, c) -> ctx.source().position() == BattlePosition.FACE_UP_DEFENSE && c != ctx.source() && up(c)
                        && c.controller() == ctx.controller() && bujin(c)));
    }

    private static void others(CardScriptRegistry r) {
        // Vampire Kingdom
        add(r, 62188962L,
                on("activate", EffectType.CARD_ACTIVATION).build(),
                on("night", EffectType.CONTINUOUS).aura(new StatAura((ctx, c) -> up(c) && ctx.race(c) == MonsterRace.ZOMBIE
                        && ctx.state().damageTiming() == DamageStepTiming.CALCULATION, 500, 0)).build(),
                on("kingdom_feed", EffectType.TRIGGER).oncePerTurn().destroysTargets()
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER).destroysSpellTraps(ctx -> true)
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.DECK || m.to() != ZoneType.GRAVEYARD
                                    || !ctx.source().isFaceUp() || !ctx.source().zone().isOnField()) return false;
                            CardInstance c = ctx.state().card(m.uid());
                            return c != null && c.owner == ctx.opponent();
                        })
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> {
                            if (!ctx.source().zone().isOnField() || !ctx.source().isFaceUp()) return;
                            var me = ctx.state().player(ctx.controller());
                            var food = java.util.stream.Stream.concat(me.hand().stream(), ctx.isRuleActive(RestrictionKind.NO_DECK_TO_GRAVEYARD) ? java.util.stream.Stream.<CardInstance>empty() : me.deck().stream())
                                    .filter(c -> c.data.isMonster() && Filters.isArchetype(c, "Vampire") && c.data.monster().attribute() == Attribute.DARK)
                                    .toList();
                            if (food.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.send_to_graveyard", food, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            ctx.sendToGraveyard(c);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                            CardInstance t = ctx.target(0);
                            if (c.zone() == ZoneType.GRAVEYARD && ctx.isStillValidTarget(t)) ctx.destroy(t);
                        }).build());

        // Vain Betrayer
        add(r, 94933468L,
                on("activate", EffectType.CARD_ACTIVATION)
                        .condition(MrdScripts::opponentJustAttacked)
                        .target(Targeting.exactly(1, (ctx, c) -> c == ctx.attacker() && c.controller() == ctx.opponent() && c.data.isMonster()
                                && c.data.monster().isXyz()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !ctx.source().zone().isOnField()) return;
                            RdsScriptsE.bind(ctx, t);
                            ctx.stopAttackOf(t);
                        }).build(),
                rule("mute", RestrictionKind.NEGATES_EFFECTS, RdsScriptsE::bound),
                rule("chain", RestrictionKind.CANNOT_ATTACK, RdsScriptsE::bound),
                on("betray", EffectType.TRIGGER).oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.opponent() && ctx.source().isFaceUp() && holder(ctx) != null)
                        .resolve(ctx -> {
                            if (ctx.source().zone().isOnField() && ctx.source().isFaceUp()) ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 3);
                        }).build(),
                on("broken", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE && m.to() != ZoneType.MONSTER_ZONE
                            && m.uid() == ctx.cardCounter(ctx.source(), "bound") && ctx.source().zone().isOnField()) ctx.destroy(ctx.source());
                }).build());

        // Star Eater
        add(r, 41517789L,
                rule("only_synchro", RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, (ctx, by) -> false),
                rule("unstoppable", RestrictionKind.SUMMON_CANNOT_BE_NEGATED, Filters.self()),
                rule("silence", RestrictionKind.NO_ACTIVATIONS_ON_ITS_SYNCHRO_SUMMON, Filters.self()),
                on("devour", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.AttackDeclared a && a.attackerUid() == ctx.source().uid) ctx.unaffectedDuringThisAttack(ctx.source());
                }).build());

        // Angel of Zera
        add(r, 42216237L,
                on("wrath", EffectType.CONTINUOUS).scalingAura(Filters.self(),
                        ctx -> 100 * ctx.state().player(ctx.opponent()).banished().size(), ctx -> 0).build(),
                on("zera_return", EffectType.TRIGGER).hardOncePerTurn().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY
                                && ctx.source().zone() == ZoneType.BANISHED && ctx.source().isFaceUp()
                                && ctx.turnBanished(ctx.source()) == ctx.state().turnNumber() - 1)
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.BANISHED && zones(ctx) > 0 && ctx.canBeSpecialSummoned(self))
                                ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                        }).build());

        // Shark Caesar
        add(r, 14306092L,
                on("shark_counter", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.detach(1))
                        .resolve(ctx -> {
                            if (up(ctx.source())) ctx.setCardCounter(ctx.source(), SHARK, ctx.cardCounter(ctx.source(), SHARK) + 1);
                        }).build(),
                on("frenzy", EffectType.CONTINUOUS).scalingAura(
                        (ctx, c) -> c == ctx.source() && ctx.state().damageTiming() != null && (ctx.attacker() == c || ctx.attackTarget() == c),
                        ctx -> 1000 * ctx.cardCounter(ctx.source(), SHARK), ctx -> 0).build());

        // Kujakujaku
        add(r, 24384095L, on("plume", EffectType.TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                        && m.to() == ZoneType.GRAVEYARD && ctx.leftByTribute(ctx.source()))
                .condition(ctx -> !winds(ctx).isEmpty())
                .resolve(ctx -> search(ctx, winds(ctx))).build());

        // Flying "C"
        add(r, 80978111L,
                on("infest", EffectType.TRIGGER).fromHand().optional().canMissTiming().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent() && s.type() != SummonType.FLIP
                                && ctx.source().zone() == ZoneType.HAND && ctx.state().damageTiming() == null)
                        .condition(ctx -> ctx.state().player(ctx.opponent()).freeMonsterZone() >= 0
                                && ctx.canBeSpecialSummoned(ctx.source(), BattlePosition.FACE_UP_DEFENSE))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND && ctx.state().player(ctx.opponent()).freeMonsterZone() >= 0)
                                ctx.specialSummon(ctx.source(), ctx.opponent(), BattlePosition.FACE_UP_DEFENSE);
                        }).build(),
                rule("no_xyz", RestrictionKind.CONTROLLER_CANNOT_XYZ_SUMMON, (ctx, c) -> false));

        // Transmodify
        add(r, 5288597L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> !molds(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.send_cost", JotlScriptsA::molds, 1, (ctx, chosen) -> {
                    ctx.setCardCounter(ctx.source(), "mold", chosen.getFirst().uid);
                    ctx.sendToGraveyard(chosen.getFirst());
                }))
                .resolve(ctx -> {
                    CardInstance m = ctx.state().card(ctx.cardCounter(ctx.source(), "mold"));
                    if (m == null || m.zone() != ZoneType.GRAVEYARD || zones(ctx) <= 0) return;
                    var found = next(ctx, m);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                    ctx.shuffleDeck(ctx.controller());
                }).build());

        // HTS Psyhemuth
        r.register(DcrScriptsF.banishAfterBattle(15028680L, true));
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) { r.register(new SimpleScript(id, List.of(effects))); }

    private static EffectDefinition rule(String key, RestrictionKind kind, com.ygocraft.engine.effect.EffectParts.CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f).build();
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean bujin(CardInstance c) { return Filters.isArchetype(c, "Bujin"); }

    private static boolean bujinMonster(CardInstance c) { return c.data.isMonster() && bujin(c); }

    private static int zones(EffectContext ctx) {
        return (int) ctx.freeMonsterZoneCodes().stream().filter(z -> z / 5 == ctx.controller()).count();
    }

    private static Cost banishSelf() {
        return Cost.banishing(Cost.of(EffectContext::canBanishFromGraveyard, ctx -> ctx.banish(ctx.source())));
    }

    private static List<CardInstance> deck(EffectContext ctx, java.util.function.Predicate<CardInstance> which) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(which).toList();
    }

    private static boolean search(EffectContext ctx, List<CardInstance> from) {
        if (from.isEmpty()) return false;
        var found = ctx.selectRevealed("ygocraft.select.add_to_hand", from, 1, 1);
        if (found.isEmpty()) return false;
        boolean fromDeck = found.getFirst().zone() == ZoneType.DECK;
        ctx.returnToHand(found.getFirst());
        if (fromDeck) ctx.shuffleDeck(ctx.controller());
        return true;
    }

    /** Le Bujin Bête-Guerrier qui combat un monstre adverse et n'a pas déjà le double de son ATK d'origine. */
    private static CardInstance battlingBujin(EffectContext ctx) {
        CardInstance a = ctx.attacker(), d = ctx.attackTarget();
        if (a == null || d == null || a.controller() == d.controller()) return null;
        CardInstance mine = a.controller() == ctx.controller() ? a : d;
        return mine.controller() == ctx.controller() && up(mine) && bujin(mine) && ctx.race(mine) == MonsterRace.BEAST_WARRIOR
                && ctx.effectiveAtk(mine) != 2 * ctx.originalAtk(mine) ? mine : null;
    }

    private static boolean revivable(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && bujinMonster(c) && ctx.canBeSpecialSummoned(c);
    }

    /** Bujin Bêtes-Guerriers Sacrifiables dont le Cimetière offre un Bujin d'un autre nom. */
    private static List<CardInstance> fodder(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return me.monsters().stream().filter(t -> bujin(t) && ctx.race(t) == MonsterRace.BEAST_WARRIOR && ctx.canBeTributed(t)
                && me.graveyard().stream().anyMatch(c -> revivable(ctx, c) && !c.data.name().equals(t.data.name()))).toList();
    }

    private static CardInstance holder(EffectContext ctx) {
        CardInstance c = ctx.state().card(ctx.cardCounter(ctx.source(), "bound"));
        return c != null && RdsScriptsE.bound(ctx, c) ? c : null;
    }

    private static List<CardInstance> winds(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(me.deck().stream(), me.graveyard().stream())
                .filter(c -> c.data.isMonster() && c.data.monster().attribute() == Attribute.WIND && ctx.levelAtMost(c, 4)
                        && !Filters.hasName(c, "Kujakujaku") && ctx.addable(c)).toList();
    }

    /** Monstres du Deck : même Type et Attribut d'origine, Niveau d'origine +1. */
    private static List<CardInstance> next(EffectContext ctx, CardInstance m) {
        var d = m.data.monster();
        return deck(ctx, c -> c.data.isMonster() && c.data.monster().hasLevel() && c.data.monster().level() == d.level() + 1
                && c.data.monster().race() == d.race() && c.data.monster().attribute() == d.attribute() && ctx.canBeSpecialSummoned(c));
    }

    private static List<CardInstance> molds(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(m -> m.isFaceUp() && !m.isToken() && m.data.monster().hasLevel() && !next(ctx, m).isEmpty()).toList();
    }
}
