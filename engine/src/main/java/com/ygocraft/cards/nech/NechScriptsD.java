package com.ygocraft.cards.nech;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.rds.RdsScriptsE;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.DamageStepTiming;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;
import com.ygocraft.engine.card.MonsterRace;

import java.util.List;

/** The New Challengers, lot D. */
final class NechScriptsD {
    private NechScriptsD() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void card(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter affected) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, affected);
    }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean qli(CardInstance c) { return Filters.isArchetype(c, "Qli"); }

    private static boolean qliMonster(CardInstance c) { return c.data.isMonster() && qli(c); }

    private static final CardFilter SELF = (ctx, c) -> c == ctx.source();
    private static final CardFilter SELF_NORMAL = (ctx, c) -> c == ctx.source() && ctx.wasNormalSummonedOrSet(c);

    static void register(CardScriptRegistry r) {
        qliphorts(r);
        qliSupport(r);
        others(r);
    }

    // ------------------------------------------------------------------ Qliphort

    /** « You cannot Special Summon monsters, except "Qli" monsters. This effect cannot be negated. » */
    private static EffectDefinition.Builder pendLock() {
        return rule("pend_lock_unnegatable", RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (ctx, c) -> !qli(c));
    }

    private static EffectDefinition.Builder pendBoost() {
        return on("pend_boost", EffectType.CONTINUOUS).scalingAura((ctx, c) -> up(c) && c.controller() == ctx.controller() && qli(c),
                ctx -> 300, ctx -> 0);
    }

    private static EffectDefinition.Builder pendShrink() {
        return on("pend_shrink", EffectType.CONTINUOUS).scalingAura((ctx, c) -> up(c) && c.controller() == ctx.opponent(),
                ctx -> -300, ctx -> 0);
    }

    private static boolean weakened(EffectContext ctx) {
        CardInstance me = ctx.source();
        return ctx.cardCounter(me, DuelEngine.NO_TRIBUTE_KEY) > 0 || !ctx.wasNormalSummonedOrSet(me);
    }

    /** Les quatre effets de monstre communs aux Qliphort de Niveau 6 et plus. */
    private static List<EffectDefinition> qliMonsterRules() {
        return List.of(
                rule("free", RestrictionKind.MAY_NORMAL_SUMMON_WITHOUT_TRIBUTES_IF, (ctx, c) -> true).build(),
                RdsScriptsE.originalStatsSetBySummon("weak", NechScriptsD::weakened, ctx -> 1800, null),
                rule("level4", RestrictionKind.LEVEL_BECOMES_FOUR,
                        (ctx, c) -> c == ctx.source() && c.originalAtk() == 1800 && weakened(ctx)).build(),
                rule("immune", RestrictionKind.UNAFFECTED_BY_LOWER_LEVEL_ACTIVATIONS, SELF_NORMAL).build());
    }

    private static void qliphort(CardScriptRegistry r, long id, EffectDefinition.Builder pendulum, EffectDefinition... more) {
        java.util.ArrayList<EffectDefinition> all = new java.util.ArrayList<>(List.of(pendLock().build(), pendulum.build()));
        all.addAll(qliMonsterRules());
        all.addAll(List.of(more));
        r.register(new SimpleScript(id, all));
    }

    private static boolean tributedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.MONSTER_ZONE
                && ctx.leftByTribute(ctx.source());
    }

    private static boolean tributeSummonedWithQli(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE
                && ctx.tributesOf(ctx.source()).stream().anyMatch(NechScriptsD::qliMonster);
    }

    private static List<CardInstance> deckQli(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> qliMonster(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static boolean twoRooms(EffectContext ctx) { return ctx.freeMonsterZoneCodes().size() >= 2; }

    private static void qliphorts(CardScriptRegistry r) {
        // Qliphort Scout
        card(r, 65518099L, pendLock(),
                on("pend_search", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> !scoutTargets(ctx).isEmpty())
                        .cost(Cost.payLp(800))
                        .resolve(ctx -> {
                            if (ctx.source().zone() != ZoneType.SPELL_TRAP_ZONE) return;
                            List<CardInstance> found = scoutTargets(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Qliphort Carrier
        qliphort(r, 91907707L, pendBoost(),
                on("tributed", EffectType.TRIGGER).optional().allowedInDamageStep().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when(NechScriptsD::tributedSelf)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0)); }).build());

        // Qliphort Helix
        qliphort(r, 37991342L, pendShrink(),
                on("tributed", EffectType.TRIGGER).optional().allowedInDamageStep().destroysSpellTraps(ctx -> true)
                        .when(NechScriptsD::tributedSelf)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }).build());

        // Qliphort Disk
        qliphort(r, 64496451L, pendBoost(),
                on("summon", EffectType.TRIGGER).optional().specialSummons()
                        .when(NechScriptsD::tributeSummonedWithQli)
                        .condition(ctx -> twoRooms(ctx) && deckQli(ctx).size() >= 2)
                        .resolve(ctx -> {
                            List<CardInstance> found = deckQli(ctx);
                            if (!twoRooms(ctx) || found.size() < 2) return;
                            int turn = ctx.state().turnNumber();
                            for (CardInstance c : ctx.select("ygocraft.select.special_summon", found, 2, 2))
                                if (ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) ctx.destroyAtEndPhaseOfTurn(c, turn);
                        }).build());

        // Qliphort Shell
        qliphort(r, 90885155L, pendShrink(),
                on("mark", EffectType.CONTINUOUS).onEvent(EffectParts.EventListener.evenIfNegated((ctx, e) -> {
                    if (tributeSummonedWithQli(ctx, e)) ctx.setCardCounter(ctx.source(), "qli_shell", 1);
                })).build(),
                rule("twice", RestrictionKind.SECOND_ATTACK,
                        (ctx, c) -> c == ctx.source() && ctx.cardCounter(c, "qli_shell") == 1).build(),
                rule("pierce", RestrictionKind.PIERCING,
                        (ctx, c) -> c == ctx.source() && ctx.cardCounter(c, "qli_shell") == 1).build());

        // Apoqliphort Towers
        card(r, 27279764L,
                rule("only", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, SELF),
                rule("three", RestrictionKind.NEEDS_THREE_TRIBUTES, (ctx, c) -> false),
                rule("qli", RestrictionKind.TRIBUTES_MUST_MATCH, (ctx, c) -> qli(c)),
                rule("spells", RestrictionKind.UNAFFECTED_BY_SPELLS, SELF_NORMAL),
                rule("traps", RestrictionKind.UNAFFECTED_BY_TRAPS_AURA, SELF_NORMAL),
                rule("immune", RestrictionKind.UNAFFECTED_BY_LOWER_LEVEL_ACTIVATIONS, SELF_NORMAL),
                on("weaken", EffectType.CONTINUOUS).scalingAura((ctx, c) -> up(c) && !ctx.wasNormalSummonedOrSet(c),
                        ctx -> -500, ctx -> -500),
                on("demand", EffectType.IGNITION).oncePerTurn().threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> !ctx.state().player(ctx.opponent()).hand().isEmpty()
                                || !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                        .resolve(ctx -> {
                            var foe = ctx.state().player(ctx.opponent());
                            List<CardInstance> found = new java.util.ArrayList<>(foe.monsters());
                            foe.hand().stream().filter(c -> c.data.isMonster()).forEach(found::add);
                            if (found.isEmpty()) return;
                            ctx.select(ctx.opponent(), "ygocraft.select.send_to_grave", found, 1, 1)
                                    .forEach(ctx::sendToGraveyardByRule);
                        }));
    }

    private static List<CardInstance> scoutTargets(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> qli(c) && !Filters.hasName(c, "Qliphort Scout")).toList();
    }

    // ------------------------------------------------------------------ Magies / Pièges Qli

    private static List<CardInstance> extraQli(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> c.isFaceUp() && qliMonster(c) && c.data.monster().isPendulum()).toList();
    }

    private static boolean normalQli(EffectContext ctx, CardInstance c) {
        return up(c) && qli(c) && ctx.wasNormalSummonedOrSet(c);
    }

    private static void qliSupport(CardScriptRegistry r) {
        // Saqlifice
        CardFilter qliFace = Filters.faceUpMonster().and((ctx, c) -> qli(c));
        EffectDefinition equip = MrdScripts.equipActivation(qliFace, 300, 0);
        r.register(SimpleScript.of(17639150L, equip, LobScripts.equipOnlyTo((ctx, c) -> qli(c)),
                rule("shield", RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                        (ctx, c) -> c == ctx.equippedMonster(ctx.source())).build(),
                rule("double", RestrictionKind.EQUIP_DOUBLE_TRIBUTE, (ctx, summoned) -> qli(summoned)).build(),
                on("search", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !deckQliCards(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = deckQliCards(ctx);
                            if (found.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                            ctx.returnToHand(c);
                            ctx.reveal(c);
                            ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Laser Qlip
        card(r, 43034264L, on("activate", EffectType.CARD_ACTIVATION),
                rule("extra", RestrictionKind.EXTRA_NORMAL_SUMMON, (ctx, c) -> qliMonster(c)),
                rule("unstoppable", RestrictionKind.NORMAL_SUMMONS_OF_CANNOT_BE_NEGATED, (ctx, c) -> qliMonster(c)));

        // Qlimate Change
        card(r, 4450854L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn()
                .condition(ctx -> !extraQli(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = extraQli(ctx);
                    if (found.isEmpty()) return;
                    for (CardInstance c : ctx.select("ygocraft.select.add_to_hand", found, 1, Math.min(3, found.size()))) {
                        ctx.returnToHand(c);
                        ctx.reveal(c);
                    }
                }));

        // Qlipper Launch
        card(r, 30845999L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> (ctx.state().damageTiming() == null || ctx.state().damageTiming() == DamageStepTiming.START
                        || ctx.state().damageTiming() == DamageStepTiming.BEFORE_CALCULATION)
                        && ctx.state().monstersOnField().stream().anyMatch(c -> normalQli(ctx, c)))
                .resolve(ctx -> ctx.state().monstersOnField().stream().filter(c -> normalQli(ctx, c)).toList().forEach(c -> {
                    int uid = c.uid, incarnation = c.incarnation();
                    ctx.modifyStatsUntil(c, 300, 0, EffectContext.Until.END_OF_TURN);
                    ctx.restrictThisTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                            (x, o) -> o.uid == uid && o.incarnation() == incarnation);
                    ctx.unaffectedByOtherSpellTrapsThisTurn(c);
                })));
    }

    private static List<CardInstance> deckQliCards(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(NechScriptsD::qliMonster).toList();
    }

    // ------------------------------------------------------------------ autres

    private static List<CardInstance> fairies(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.FAIRY).toList();
    }

    /** Monstres que l'adversaire est en train d'Invoquer Spécialement (hors résolution d'un effet). */
    private static List<CardInstance> foeSpecialSummons(EffectContext ctx) {
        if (ctx.respondingTo() != null) return List.of();
        return ctx.beingSummoned().stream().filter(m -> m.controller() == ctx.opponent() && ctx.recentEvents().stream()
                .anyMatch(e -> e instanceof DuelEvent.Summoned s && s.uid() == m.uid && s.type().isSpecial())).toList();
    }

    private static boolean foeActivation(EffectContext ctx) {
        var link = ctx.respondingTo();
        return link != null && link.controller() == ctx.opponent()
                && (link.source().data.isMonster() || link.effect().type() == EffectType.CARD_ACTIVATION
                || link.source().data.isSpell() || link.source().data.isTrap());
    }

    private static boolean nobleArms(CardInstance c) {
        return c.zone().isOnField() && c.isFaceUp() && c.data.isSpell()
                && c.data.spellType() == com.ygocraft.engine.card.SpellType.EQUIP && Filters.isArchetype(c, "Noble Arms");
    }

    private static boolean bedwyrPair(EffectContext ctx, CardInstance arms, CardInstance monster) {
        return nobleArms(arms) && arms.equippedToUid() != null && up(monster) && ctx.equippedMonster(arms) != monster
                && !ctx.equipLocked(arms) && ctx.canEquipTo(arms, monster);
    }

    private static List<CardInstance> armsInDeck(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isSpell()
                && c.data.spellType() == com.ygocraft.engine.card.SpellType.EQUIP && Filters.isArchetype(c, "Noble Arms")).toList();
    }

    private static int driverUses(EffectContext ctx) {
        int v = ctx.cardCounter(ctx.source(), "driver");
        return v / 10 == ctx.state().turnNumber() ? v % 10 : 0;
    }

    private static boolean driverReady(EffectContext ctx) {
        CardInstance me = ctx.source();
        if (!up(me) || !me.summonedThisTurn() || driverUses(ctx) >= 2) return false;
        CardInstance by = ctx.specialSummonedByEffectOf(me);
        return by != null && by.data.isMonster() && Filters.isArchetype(by, "Dododo");
    }

    private static EffectDefinition.Builder driver(String key, int delta) {
        return on(key, EffectType.IGNITION)
                .condition(NechScriptsD::driverReady)
                .cost(Cost.of(ctx -> driverUses(ctx) < 2,
                        ctx -> ctx.setCardCounter(ctx.source(), "driver", ctx.state().turnNumber() * 10 + driverUses(ctx) + 1)))
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.controller()
                        && Filters.isArchetype(c, "Dododo") && c.data.monster().hasLevel() && ctx.level(c) > (delta < 0 ? 1 : 0)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t) && (delta > 0 || ctx.level(t) > 1)) ctx.lowerLevelOnField(t, -delta);
                });
    }

    private static List<CardInstance> goblins(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream()
                .filter(c -> Filters.isArchetype(c, "Goblin") && !Filters.hasName(c, "Goblin Fan")).toList();
    }

    private static List<CardInstance> wyrms(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream()
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.WYRM).toList();
    }

    private static boolean lowDefender(EffectContext ctx, CardInstance c) {
        return up(c) && !c.position().isAttack() && c.controller() == ctx.controller() && ctx.effectiveDef(c) <= 1000;
    }

    private static void others(CardScriptRegistry r) {
        // Herald of Ultimateness
        Cost fairyCost = Cost.sending(Cost.choose("ygocraft.select.hand_to_send", NechScriptsD::fairies, 1,
                (ctx, one) -> one.forEach(ctx::sendToGraveyard)));
        card(r, 48546368L,
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                on("herald", EffectType.QUICK).allowedInDamageStep().threatensMonsters(MonsterThreat.NEGATED_MONSTER)
                        .condition(ctx -> up(ctx.source()) && (foeActivation(ctx) || !foeSpecialSummons(ctx).isEmpty()))
                        .cost(fairyCost)
                        .resolve(ctx -> {
                            if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo());
                            else foeSpecialSummons(ctx).forEach(ctx::negateSummon);
                        }));

        // Noble Knight Bedwyr
        card(r, 30575681L,
                on("search", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && s.type() != SummonType.FLIP && s.type() != SummonType.SET)
                        .condition(ctx -> !armsInDeck(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> found = armsInDeck(ctx);
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_grave", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("rearm_flip", EffectType.CONTINUOUS).onEvent((ctx, e) -> {
                    if (e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && !ctx.source().isFaceUp())
                        ctx.setCardCounter(ctx.source(), "bedwyr", 0);
                }),
                on("rearm", EffectType.QUICK)
                        .condition(ctx -> up(ctx.source()) && ctx.cardCounter(ctx.source(), "bedwyr") == 0)
                        .cost(Cost.of(ctx -> true, ctx -> ctx.setCardCounter(ctx.source(), "bedwyr", 1)))
                        .target(new Targeting(2, 2,
                                (ctx, c) -> nobleArms(c) && ctx.state().monstersOnField().stream().anyMatch(m -> bedwyrPair(ctx, c, m))
                                        || up(c) && ctx.state().player(ctx.controller()).spellTraps().stream()
                                        .anyMatch(a -> bedwyrPair(ctx, a, c))
                                        || up(c) && ctx.state().player(ctx.opponent()).spellTraps().stream()
                                        .anyMatch(a -> bedwyrPair(ctx, a, c)),
                                (ctx, l) -> l.stream().filter(NechScriptsD::nobleArms).count() == 1
                                        && bedwyrPair(ctx, l.stream().filter(NechScriptsD::nobleArms).findFirst().orElseThrow(),
                                        l.stream().filter(c -> !nobleArms(c)).findFirst().orElse(null))))
                        .resolve(ctx -> {
                            CardInstance a = ctx.target(0), b = ctx.target(1);
                            CardInstance arms = nobleArms(a) ? a : b, m = arms == a ? b : a;
                            if (ctx.isStillValidTarget(arms) && ctx.isStillValidTarget(m) && up(m)) ctx.moveEquip(arms, m);
                        }));

        // Lancephorhynchus
        card(r, 48940337L, rule("pend_pierce", RestrictionKind.PIERCING,
                (ctx, c) -> up(c) && c.controller() == ctx.controller() && c.isNormalMonster()));

        // Dododo Driver
        card(r, 85310252L, driver("up", 1), driver("down", -1));

        // Scrounging Goblin
        card(r, 12152769L, on("loot", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid
                        && b.player() == ctx.opponent())
                .resolve(ctx -> {
                    var hand = ctx.state().player(ctx.opponent()).hand();
                    if (!hand.isEmpty() && ctx.chooseOption(ctx.opponent(), "ygocraft.option.scrounging_goblin",
                            List.of("ygocraft.option.scrounging_goblin.give", "ygocraft.option.scrounging_goblin.keep")) == 0) {
                        ctx.giveToHandOf(ctx.select(ctx.opponent(), "ygocraft.select.hand_to_opponent", hand, 1, 1).getFirst(),
                                ctx.controller());
                        return;
                    }
                    List<CardInstance> found = goblins(ctx);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.select("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                    ctx.returnToHand(c);
                    ctx.reveal(c);
                    ctx.shuffleDeck(ctx.controller());
                }));

        // Draw Muscle
        card(r, 41367003L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().drawsCards()
                .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                .target(Targeting.exactly(1, NechScriptsD::lowDefender))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    ctx.draw(ctx.controller(), 1);
                    if (ctx.isStillValidTarget(t) && up(t)) {
                        int uid = t.uid, incarnation = t.incarnation();
                        ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_DESTROYED_BY_BATTLE,
                                (x, c) -> c.uid == uid && c.incarnation() == incarnation);
                    }
                }));

        // Celestia
        CardFilter wyrm = Filters.faceUpMonster().and(Filters.race(MonsterRace.WYRM));
        card(r, 43912676L, on("activate", EffectType.CARD_ACTIVATION),
                on("aura", EffectType.CONTINUOUS).scalingAura(wyrm, ctx -> 300, ctx -> 300),
                on("sweep", EffectType.IGNITION).oncePerTurn().destroysTargets()
                        .threatensMonsters(MonsterThreat.ANY_MONSTER).destroysSpellTraps(ctx -> true)
                        .condition(ctx -> ctx.source().zone() == ZoneType.FIELD_ZONE && wyrms(ctx).size() >= 3)
                        .cost(Cost.chooseSet("ygocraft.select.banish", NechScriptsD::wyrms, 3,
                                ctx -> wyrms(ctx).size() >= 3, (ctx, chosen) -> chosen.size() == 3,
                                (ctx, chosen) -> chosen.forEach(ctx::banish)))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.FIELD_ZONE && ctx.isStillValidTarget(ctx.target(0)))
                                ctx.destroy(ctx.target(0));
                        }));
    }
}
