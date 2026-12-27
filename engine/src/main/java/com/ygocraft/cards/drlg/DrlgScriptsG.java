package com.ygocraft.cards.drlg;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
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
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/** Dragons of Legend, lot G. */
final class DrlgScriptsG {
    private DrlgScriptsG() {}

    static void register(CardScriptRegistry r) {
        timaeus(r);
        eatos(r);
        others(r);
    }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, CardFilter f) {
        return on(key, EffectType.CONTINUOUS).restriction(kind, f).build();
    }

    private static boolean faceUpOnField(CardInstance c) { return c != null && c.zone().isOnField() && c.isFaceUp(); }

    private static boolean faceUpMonster(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean named(CardInstance c, String name) { return Filters.hasName(c, name); }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid;
    }

    /** « This card is sent from the field to the GY ». */
    private static boolean fieldToGraveyard(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static List<CardInstance> in(EffectContext ctx, boolean deck, java.util.function.Predicate<CardInstance> p) {
        var me = ctx.state().player(ctx.controller());
        List<CardInstance> all = new ArrayList<>(me.hand());
        all.addAll(me.graveyard());
        if (deck) all.addAll(me.deck());
        return all.stream().filter(p).toList();
    }

    // ------------------------------------------------------------------ The Legend of Heart

    private static boolean legendarySpell(CardInstance c) {
        return c.data.isSpell() && (c.data.name().contains("Legendary Dragon") || c.data.text().contains("treated as \"Legendary Dragon"));
    }

    private static List<CardInstance> spellsFor(EffectContext ctx) { return in(ctx, false, c -> legendarySpell(c) && ctx.canBanish()); }

    private static List<CardInstance> knightsFor(EffectContext ctx) {
        return in(ctx, true, c -> c.data.isMonster() && c.data.name().startsWith("Legendary Knight") && ctx.canBeSpecialSummonedProperly(c));
    }

    private static int distinct(List<CardInstance> l) { return (int) l.stream().map(c -> c.data.name()).distinct().count(); }

    private static int freeZones(EffectContext ctx) {
        var p = ctx.state().player(ctx.controller());
        return (int) IntStream.range(0, 5).filter(p::monsterZoneUsable).count();
    }

    /** Choisit {@code min} à {@code max} cartes de noms différents, une à une. */
    private static List<CardInstance> distinctNames(EffectContext ctx, String key, List<CardInstance> from, int min, int max) {
        List<CardInstance> chosen = new ArrayList<>(), left = new ArrayList<>(from);
        while (chosen.size() < max && !left.isEmpty()) {
            var pick = ctx.select(key, left, chosen.size() < min ? 1 : 0, 1);
            if (pick.isEmpty()) break;
            chosen.add(pick.getFirst());
            left.removeIf(c -> c.data.name().equals(pick.getFirst().data.name()));
        }
        return chosen;
    }

    private static void timaeus(CardScriptRegistry r) {
        // Legendary Knight Timaeus
        r.register(SimpleScript.of(80019195L,
                on("procedure", EffectType.CONTINUOUS).cannotNormalSummon().build(),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_BY, (ctx, by) -> named(by, "Legend of Heart")),
                on("banish", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> summonedSelf(ctx, e) && ((DuelEvent.Summoned) e).type().isSpecial())
                        .target(Targeting.exactly(1, (ctx, c) -> faceUpOnField(c) && (c.data.isSpell() || c.data.isTrap()) && c.zone() != ZoneType.MONSTER_ZONE))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.banish(t);
                        }).build(),
                on("recall", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.AttackDeclared a && a.targetUid() == ctx.source().uid && faceUpMonster(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.controller() == ctx.controller()
                                && c.data.isSpell() && (c.data.spellType() == com.ygocraft.engine.card.SpellType.FIELD
                                || ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.setFromHand(t);
                        }).build()));

        // The Eye of Timaeus
        r.register(SimpleScript.of(1784686L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .target(Targeting.exactly(1, (ctx, c) -> faceUpMonster(c) && c.controller() == ctx.controller()
                        && Filters.isArchetype(c, "Dark Magician") && !eyeFusions(ctx, c).isEmpty()))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !faceUpMonster(t)) return;
                    var found = eyeFusions(ctx, t);
                    if (found.isEmpty()) return;
                    CardInstance fusion = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.sendToGraveyard(t);
                    if (t.zone() != ZoneType.MONSTER_ZONE && ctx.fusionSummonWithSent(fusion, List.of(t)))
                        ctx.summonedInPosition(fusion, ctx.choosePosition(fusion));
                }).build()));

        // Legend of Heart
        r.register(SimpleScript.of(89397517L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(ctx -> !spellsFor(ctx).isEmpty() && !knightsFor(ctx).isEmpty())
                .cost(Cost.of(ctx -> !ctx.isRuleActive(RestrictionKind.NO_TRIBUTES) && ctx.state().player(ctx.controller()).lifePoints() >= 2000
                                && !warriors(ctx).isEmpty(),
                        ctx -> {
                            CardInstance w = ctx.select("ygocraft.select.tribute", warriors(ctx), 1, 1).getFirst();
                            ctx.payLifePoints(2000);
                            ctx.tribute(w);
                        }))
                .resolve(ctx -> {
                    var spells = spellsFor(ctx);
                    var knights = knightsFor(ctx);
                    int max = Math.min(3, Math.min(freeZones(ctx), Math.min(distinct(spells), distinct(knights))));
                    if (max <= 0) return;
                    var banished = distinctNames(ctx, "ygocraft.select.banish", spells, 1, max);
                    banished.forEach(ctx::banish);
                    int count = (int) banished.stream().filter(c -> c.zone() == ZoneType.BANISHED).count();
                    var summoned = distinctNames(ctx, "ygocraft.select.special_summon", knightsFor(ctx), count, count);
                    for (CardInstance k : summoned) ctx.specialSummonIgnoringConditions(k, ctx.controller(), ctx.choosePosition(k));
                    ctx.shuffleDeck(ctx.controller());
                }).build()));
    }

    private static List<CardInstance> warriors(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream()
                .filter(c -> (c.isFaceUp() ? ctx.race(c) : c.data.monster().race()) == MonsterRace.WARRIOR && ctx.canBeTributed(c)).toList();
    }

    /** Fusions de l'Extra Deck qui nomment ce monstre comme Matériel. */
    private static List<CardInstance> eyeFusions(EffectContext ctx, CardInstance material) {
        String name = "\"" + Filters.nameOf(material) + "\"";
        return ctx.state().player(ctx.controller()).extraDeck().stream()
                .filter(c -> c.data.monster().frame() == MonsterFrame.FUSION && c.data.text().lines().findFirst().orElse("").contains(name)
                        && ctx.canBeSpecialSummonedProperly(c)).toList();
    }

    // ------------------------------------------------------------------ Eatos

    private static void eatos(CardScriptRegistry r) {
        // Guardian Dreadscythe
        r.register(SimpleScript.of(18175965L,
                on("procedure", EffectType.CONTINUOUS).cannotNormalSummon().build(),
                rule("only", RestrictionKind.SPECIAL_SUMMONED_ONLY_PROPERLY, (ctx, c) -> false),
                rule("no_normal", RestrictionKind.CONTROLLER_CANNOT_NORMAL_SUMMON, (ctx, c) -> false),
                rule("no_special", RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON, (ctx, c) -> false),
                on("avenge", EffectType.TRIGGER).optional().fromHand().allowedInDamageStep().specialSummons()
                        .when((ctx, e) -> {
                            if (ctx.source().zone() != ZoneType.HAND || !(e instanceof DuelEvent.CardDestroyed d)) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            return c != null && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && named(c, "Guardian Eatos");
                        })
                        .condition(ctx -> freeZones(ctx) > 0 && ctx.canBeSpecialSummonedProperly(ctx.source()))
                        .resolve(ctx -> {
                            if (ctx.source().zone() == ZoneType.HAND)
                                ctx.specialSummonProperly(ctx.source(), ctx.controller(), ctx.choosePosition(ctx.source()));
                        }).build(),
                on("scythe", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> summonedSelf(ctx, e) && ((DuelEvent.Summoned) e).type().isSpecial())
                        .condition(ctx -> ctx.state().player(ctx.controller()).freeSpellTrapZone() >= 0 && !scythes(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = scythes(ctx);
                            CardInstance me = ctx.source();
                            if (found.isEmpty() || !faceUpMonster(me) || ctx.state().player(ctx.controller()).freeSpellTrapZone() < 0) return;
                            CardInstance s = ctx.select("ygocraft.select.equip", found, 1, 1).getFirst();
                            ctx.equipWithoutActivating(s, me);
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                on("return", EffectType.TRIGGER).allowedInDamageStep().specialSummons()
                        .when(DrlgScriptsG::fieldToGraveyard)
                        .resolve(ctx -> {
                            var hand = ctx.state().player(ctx.controller()).hand();
                            if (hand.isEmpty()) return;
                            CardInstance d = ctx.select("ygocraft.select.send_to_grave", List.copyOf(hand), 1, 1).getFirst();
                            ctx.sendToGraveyard(d);
                            CardInstance me = ctx.source();
                            if (d.zone() == ZoneType.HAND || me.zone() != ZoneType.GRAVEYARD || !me.properlySummoned() || freeZones(ctx) == 0) return;
                            ctx.specialSummonProperly(me, ctx.controller(), ctx.choosePosition(me));
                        }).build()));

        // Celestial Sword - Eatos
        EffectDefinition equip = MrdScripts.equipActivation(Filters.faceUpMonster(), 500, 0);
        r.register(SimpleScript.of(55569674L, equip,
                on("feast", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when(DrlgScriptsG::fieldToGraveyard)
                        .target(Targeting.exactly(1, (ctx, c) -> faceUpMonster(c) && c.controller() == ctx.controller() && named(c, "Guardian Eatos")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || !faceUpMonster(t)) return;
                            int banished = (int) ctx.state().allCards().stream()
                                    .filter(c -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c.data.isMonster()).count();
                            ctx.modifyStats(t, 500 * banished, 0);
                        }).build()));

        // Reaper Scythe - Dreadscythe
        CardFilter owner = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && named(c, "Guardian Dreadscythe");
        r.register(SimpleScript.of(81954378L, MrdScripts.equipActivation(owner, 0, 0), LobScripts.equipOnlyTo(owner),
                on("reap", EffectType.CONTINUOUS).scalingAura((ctx, c) -> c == ctx.equippedMonster(ctx.source()),
                        ctx -> 500 * (int) ctx.state().allCards().stream()
                                .filter(c -> c.zone() == ZoneType.GRAVEYARD && c.data.isMonster()).count(),
                        ctx -> 0).build()));
    }

    private static List<CardInstance> scythes(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> named(c, "Reaper Scythe - Dreadscythe")).toList();
    }

    // ------------------------------------------------------------------ Autres

    private static final List<String> GODS = List.of("Slifer the Sky Dragon", "Obelisk the Tormentor", "The Winged Dragon of Ra");

    private static List<CardInstance> disciples(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(me.hand().stream(), me.deck().stream())
                .filter(c -> named(c, "Ra's Disciple") && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> dragonNormals(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(me.hand().stream(), me.deck().stream())
                .filter(c -> c.data.isMonster() && c.data.monster().frame() == MonsterFrame.NORMAL && ctx.race(c) == MonsterRace.DRAGON
                        && ctx.levelAtMost(c, 7) && ctx.canBeSpecialSummoned(c, BattlePosition.FACE_UP_DEFENSE)).toList();
    }

    private static boolean fusion(CardInstance c) {
        return faceUpMonster(c) && c.data.monster().frame() == MonsterFrame.FUSION;
    }

    private static void others(CardScriptRegistry r) {
        // Dark Magician Girl the Dragon Knight
        r.register(SimpleScript.of(43892409L,
                rule("only", RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("cut", EffectType.QUICK).oncePerTurn().destroysTargets().destroysSpellTraps(ctx -> true)
                        .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> faceUpMonster(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.send_to_grave", ctx -> ctx.state().player(ctx.controller()).hand(), 1,
                                (ctx, chosen) -> ctx.sendToGraveyard(chosen.getFirst())))
                        .target(Targeting.exactly(1, (ctx, c) -> faceUpOnField(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.destroy(t);
                        }).build()));

        // Final Fusion
        r.register(SimpleScript.of(89719143L, on("activate", EffectType.CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> ctx.state().phase() == Phase.BATTLE && ctx.state().damageTiming() == null
                        && fusion(ctx.attacker()) && fusion(ctx.attackTarget()))
                .target(Targeting.exactly(2, (ctx, c) -> c == ctx.attacker() || c == ctx.attackTarget()))
                .resolve(ctx -> {
                    CardInstance a = ctx.target(0), b = ctx.target(1);
                    if (!ctx.negateAttack() || !ctx.isStillValidTarget(a) || !ctx.isStillValidTarget(b) || !fusion(a) || !fusion(b)) return;
                    int sum = ctx.effectiveAtk(a) + ctx.effectiveAtk(b);
                    ctx.inflictDamage(ctx.opponent(), sum);
                    ctx.inflictDamage(ctx.controller(), sum);
                }).build()));

        // Carboneddon
        r.register(SimpleScript.of(15981690L,
                on("heat", EffectType.TRIGGER).allowedInDamageStep()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.PhaseChanged p) || p.timing() != DamageStepTiming.BEFORE_CALCULATION) return false;
                            CardInstance me = ctx.source(), foe = ctx.attacker() == me ? ctx.attackTarget() : ctx.attackTarget() == me ? ctx.attacker() : null;
                            return faceUpMonster(me) && foe != null && ctx.hasAttribute(foe, com.ygocraft.engine.card.Attribute.FIRE);
                        })
                        .resolve(ctx -> {
                            if (faceUpMonster(ctx.source()))
                                ctx.modifyStatsUntil(ctx.source(), 1000, 0, EffectContext.Until.END_OF_DAMAGE_CALCULATION);
                        }).build(),
                on("grave_fossil", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && freeZones(ctx) > 0 && !dragonNormals(ctx).isEmpty())
                        .cost(Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                                ctx -> ctx.banish(ctx.source()))))
                        .resolve(ctx -> {
                            var found = dragonNormals(ctx);
                            if (found.isEmpty() || freeZones(ctx) == 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            ctx.specialSummon(c, ctx.controller(), BattlePosition.FACE_UP_DEFENSE);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }).build()));

        // Ra's Disciple
        r.register(SimpleScript.of(74875003L,
                on("call", EffectType.TRIGGER).optional().allowedInDamageStep().specialSummons()
                        .when(DrlgScriptsG::summonedSelf)
                        .condition(ctx -> freeZones(ctx) > 0 && !disciples(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = disciples(ctx);
                            int max = Math.min(2, Math.min(freeZones(ctx), found.size()));
                            if (max <= 0) return;
                            var chosen = ctx.select("ygocraft.select.special_summon", found, 1, max);
                            for (CardInstance c : chosen) ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                rule("no_cost", RestrictionKind.CANNOT_BE_TRIBUTED_BY_EFFECTS, Filters.self()),
                rule("gods_only", RestrictionKind.TRIBUTABLE_ONLY_FOR, (ctx, c) -> ctx.source().zone() != ZoneType.MONSTER_ZONE
                        || !ctx.source().isFaceUp() || GODS.stream().anyMatch(n -> named(c, n))),
                rule("only_disciples", RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_EXCEPT_SAME_NAME, (ctx, c) -> false)));

        // Mathematician
        r.register(SimpleScript.of(41386308L,
                on("solve", EffectType.TRIGGER).optional()
                        .when((ctx, e) -> summonedSelf(ctx, e) && ((DuelEvent.Summoned) e).type() == SummonType.NORMAL)
                        .condition(ctx -> !lowInDeck(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = lowInDeck(ctx);
                            if (found.isEmpty()) return;
                            ctx.sendToGraveyard(ctx.select("ygocraft.select.send_to_grave", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                on("lesson", EffectType.TRIGGER).optional().drawsCards().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && d.byBattle()
                                && ctx.source().zone() == ZoneType.GRAVEYARD)
                        .condition(ctx -> !ctx.state().player(ctx.controller()).deck().isEmpty())
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build()));
    }

    private static List<CardInstance> lowInDeck(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).deck().stream().filter(c -> c.data.isMonster() && ctx.levelAtMost(c, 4)).toList();
    }
}
