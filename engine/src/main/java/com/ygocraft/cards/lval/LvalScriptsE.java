package com.ygocraft.cards.lval;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/** Legacy of the Valiant, lot E : Chronomaly, Sylvan, Gimmick Puppet. */
final class LvalScriptsE {
    private LvalScriptsE() {}

    static void register(CardScriptRegistry r) {
        chronomaly(r);
        puppets(r);
        sylvan(r);
    }

    // ------------------------------------------------------------------ aides

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(SimpleScript.of(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toArray(EffectDefinition[]::new)));
    }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean chrono(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Chronomaly"); }
    private static boolean puppet(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Gimmick Puppet"); }
    private static boolean sylvanCard(CardInstance c) { return Filters.isArchetype(c, "Sylvan"); }
    private static boolean plant(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.PLANT; }
    private static boolean freeZone(EffectContext ctx) { return ctx.state().player(ctx.controller()).freeMonsterZone() >= 0; }
    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }
    private static List<CardInstance> grave(EffectContext ctx) { return ctx.state().player(ctx.controller()).graveyard(); }

    private static boolean summonedSelf(EffectContext ctx, DuelEvent e, boolean normal, boolean special) {
        return e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && up(ctx.source())
                && (normal && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE) || special && s.type().isSpecial());
    }

    private static void summon(EffectContext ctx, CardInstance c) {
        if (freeZone(ctx) && ctx.canBeSpecialSummoned(c)) ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
    }

    // ------------------------------------------------------------------ Chronomaly

    private static void chronomaly(CardScriptRegistry r) {
        // Chronomaly Moai Carrier
        add(r, 38007744L, on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> {
            var me = ctx.state().player(ctx.controller());
            return me.monsters().isEmpty() && me.spellTraps().isEmpty() && me.fieldZone() == null
                    && ctx.state().allCards().stream().anyMatch(c -> c.zone().isOnField() && c.controller() == ctx.opponent());
        }));

        // Chronomaly Winged Sphinx
        add(r, 65591858L, on("sphinx", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> summonedSelf(ctx, e, true, false))
                .condition(ctx -> freeZone(ctx) && ctx.cardsSummonedThisTurn().stream().noneMatch(c ->
                        c.controller() == ctx.controller() && ctx.wasSpecialSummoned(c) && !chrono(c)))
                .cost(Cost.of(ctx -> true, ctx -> {
                    int me = ctx.controller();
                    ctx.restrictThisTurn(RestrictionKind.SPECIAL_SUMMON_BLOCKED,
                            (c2, c) -> c.controller() == me && c.data.isMonster() && !chrono(c));
                }))
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && chrono(c) && ctx.level(c) == 5 && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) summon(ctx, ctx.target(0)); }));

        // Chronomaly Tula Guardian
        add(r, 5291803L,
                on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx ->
                        IntStream.range(0, 2).anyMatch(p -> {
                            CardInstance f = ctx.state().player(p).fieldZone();
                            return f != null && f.isFaceUp();
                        }) && ctx.state().player(ctx.controller()).monsters().stream()
                                .noneMatch(c -> c.isFaceUp() && Filters.hasName(c, "Chronomaly Tula Guardian"))),
                on("unique", EffectType.CONTINUOUS).restriction(RestrictionKind.UNIQUE_FACE_UP, Filters.self()));

        // Chronomaly City Babylon : cible choisie d'abord, puis le monstre de même Niveau banni en coût.
        add(r, 4357063L, on("activate", EffectType.CARD_ACTIVATION),
                on("babylon", EffectType.IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().isFaceUp() && freeZone(ctx))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && chrono(c) && ctx.canBeSpecialSummoned(c) && !twins(ctx, c).isEmpty()))
                        .cost(Cost.choose("ygocraft.select.banish_cost",
                                ctx -> ctx.targets().isEmpty() ? grave(ctx).stream().filter(c -> chrono(c) && !twins(ctx, c).isEmpty()).toList()
                                        : twins(ctx, ctx.targets().getFirst()),
                                1, (ctx, l) -> ctx.banish(l.getFirst())))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) summon(ctx, ctx.target(0)); }));

        // Chronomaly Gordian Knot
        add(r, 72837335L, on("knot", EffectType.TRIGGER).optional().canMissTiming().specialSummons()
                .when((ctx, e) -> summonedSelf(ctx, e, true, false))
                .condition(ctx -> freeZone(ctx) && !handChrono(ctx).isEmpty())
                .resolve(ctx -> {
                    var found = handChrono(ctx);
                    if (found.isEmpty() || !freeZone(ctx)) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    if (!ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c))) return;
                    CardInstance me = ctx.source();
                    if (up(me) && up(c)) ctx.setCardCounter(me, EffectContext.LEVEL_COUNTER,
                            ctx.cardCounter(me, EffectContext.LEVEL_COUNTER) + ctx.level(c) - ctx.level(me));
                }));
    }

    private static List<CardInstance> twins(EffectContext ctx, CardInstance t) {
        return grave(ctx).stream().filter(c -> c != t && chrono(c) && ctx.level(c) == ctx.level(t)).toList();
    }

    private static List<CardInstance> handChrono(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> chrono(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    // ------------------------------------------------------------------ Gimmick Puppet

    private static void puppets(CardScriptRegistry r) {
        // Gimmick Puppet Dreary Doll
        add(r, 92418590L,
                on("puppet_only", EffectType.CONTINUOUS).restriction(RestrictionKind.XYZ_MATERIAL_ONLY_FOR,
                        (ctx, c) -> Filters.isArchetype(c, "Gimmick Puppet")),
                on("grave_revive", EffectType.IGNITION).hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && freeZone(ctx) && ctx.canBeSpecialSummoned(ctx.source()))
                        .cost(Cost.choose("ygocraft.select.banish_cost",
                                ctx -> grave(ctx).stream().filter(c -> c != ctx.source() && puppet(c)).toList(), 1,
                                (ctx, l) -> ctx.banish(l.getFirst())))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) summon(ctx, ctx.source()); }));

        // Gimmick Puppet Magnet Doll
        add(r, 39806198L, on("procedure", EffectType.CONTINUOUS).handSpecialSummon(ctx -> {
            var mine = ctx.state().player(ctx.controller()).monsters();
            return !ctx.state().player(ctx.opponent()).monsters().isEmpty() && !mine.isEmpty()
                    && mine.stream().allMatch(c -> c.isFaceUp() && puppet(c));
        }));

        // Junk Puppet
        add(r, 67968069L, on("activate", EffectType.CARD_ACTIVATION).hardOncePerTurn().specialSummons()
                .condition(LvalScriptsE::freeZone)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                        && puppet(c) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) summon(ctx, ctx.target(0)); }));
    }

    // ------------------------------------------------------------------ Sylvan

    /** « excavate the top card of your Deck, and if it is a Plant monster, send it to the GY. Otherwise, place it on the bottom » */
    private static boolean excavateOne(EffectContext ctx) {
        List<CardInstance> top = ctx.excavate(ctx.controller(), 1);
        if (top.isEmpty()) return false;
        CardInstance c = top.getFirst();
        if (!plant(ctx, c)) { ctx.sendToDeckBottom(c); return false; }
        ctx.sendToGraveyard(c);
        return true;
    }

    /** « choose a number, excavate that many, send the Plants to the GY, place the rest on the bottom in any order ». */
    private static void excavateMany(EffectContext ctx, int max) {
        int limit = Math.min(max, deck(ctx).size());
        if (limit == 0) return;
        int n = limit == 1 ? 1 : 1 + ctx.chooseOption(ctx.controller(), "ygocraft.select.excavate_count",
                IntStream.rangeClosed(1, limit).mapToObj(i -> "ygocraft.option.number_" + i).toList());
        List<CardInstance> seen = deck(ctx).stream().limit(n).toList();          // l'ordre se choisit avant de montrer
        Predicate<CardInstance> sinks = c -> plant(ctx, c);
        List<CardInstance> rest = seen.stream().filter(sinks.negate()).toList();
        if (rest.size() > 1) rest = ctx.select("ygocraft.select.order_bottom", rest, rest.size(), rest.size());
        ctx.excavate(ctx.controller(), n);
        for (CardInstance c : seen.stream().filter(sinks).toList()) ctx.sendToGraveyard(c);
        for (CardInstance c : rest) ctx.sendToDeckBottom(c);
    }

    private static boolean milled(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.DECK
                && ctx.excavatedAndSent(ctx.source());
    }

    /** « If this card is excavated from the Deck and sent to the GY by a card effect: You can … ». */
    private static EffectDefinition.Builder bloom() {
        return on("sylvan_reward", EffectType.TRIGGER).optional().allowedInDamageStep().when(LvalScriptsE::milled);
    }

    private static boolean hasDeck(EffectContext ctx) { return !deck(ctx).isEmpty(); }

    private static boolean destroyedByOpponent(EffectContext ctx, DuelEvent e) {
        CardInstance me = ctx.source();
        return e instanceof DuelEvent.CardDestroyed d && d.uid() == me.uid && me.zone() == ZoneType.GRAVEYARD
                && me.owner == ctx.controller() && ctx.controllerWhenItLeftTheField(me) == me.owner
                && ctx.destroyedOnFieldByOpponentThisTurn(me);
    }

    private static List<CardInstance> sylvansInDeck(EffectContext ctx) { return deck(ctx).stream().filter(LvalScriptsE::sylvanCard).toList(); }

    /** Cherche 1 carte « Sylvan » et la place sur le dessus du Deck (mélangé d'abord). */
    private static void sylvanOnTop(EffectContext ctx) {
        var found = sylvansInDeck(ctx);
        if (found.isEmpty()) return;
        CardInstance c = ctx.select("ygocraft.select.top_of_deck", found, 1, 1).getFirst();
        ctx.shuffleDeck(ctx.controller());
        ctx.sendToDeckTop(c);
    }

    private static void sylvan(CardScriptRegistry r) {
        // Sylvan Peaskeeper
        add(r, 63257623L,
                on("peas", EffectType.TRIGGER).optional().canMissTiming().when((ctx, e) -> summonedSelf(ctx, e, true, true))
                        .condition(LvalScriptsE::hasDeck).resolve(LvalScriptsE::excavateOne),
                bloom().hardOncePerTurn().specialSummons()
                        .condition(ctx -> freeZone(ctx) && grave(ctx).stream().anyMatch(c -> smallPlant(ctx, c)))
                        .target(Targeting.exactly(1, LvalScriptsE::smallPlant))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) summon(ctx, ctx.target(0)); }));

        // Sylvan Komushroomo : « flipped face-up » (Invocation Flip, attaque, effet).
        add(r, 99641328L,
                on("flipped_spores", EffectType.TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.PositionChanged p && p.uid() == ctx.source().uid && p.from() != null
                                && !p.from().isFaceUp() && p.position().isFaceUp())
                        .condition(LvalScriptsE::hasDeck).resolve(ctx -> excavateMany(ctx, 5)),
                bloom().target(Targeting.exactly(1, Filters.spellTrapOnField())).destroysTargets()
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Sylvan Marshalleaf
        add(r, 36046926L,
                on("leaf", EffectType.TRIGGER).optional().canMissTiming().when((ctx, e) -> summonedSelf(ctx, e, true, false))
                        .condition(LvalScriptsE::hasDeck).resolve(ctx -> excavateMany(ctx, 2)),
                bloom().target(Targeting.exactly(1, Filters.monsterOnField())).destroysTargets()
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }));

        // Sylvan Flowerknight
        add(r, 62434031L,
                on("flower", EffectType.TRIGGER).optional().canMissTiming().when((ctx, e) -> summonedSelf(ctx, e, true, false))
                        .condition(LvalScriptsE::hasDeck).resolve(LvalScriptsE::excavateOne),
                bloom().condition(ctx -> !sylvansInDeck(ctx).isEmpty()).resolve(LvalScriptsE::sylvanOnTop));

        // Sylvan Guardioak
        add(r, 99429730L,
                on("oak", EffectType.IGNITION).oncePerTurn().condition(ctx -> up(ctx.source()) && hasDeck(ctx))
                        .resolve(ctx -> excavateMany(ctx, 3)),
                bloom().target(Targeting.exactly(1, (ctx, c) -> c != ctx.source() && c.zone() == ZoneType.GRAVEYARD
                                && c.owner == ctx.controller() && plant(ctx, c)))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToDeckTop(ctx.target(0)); }));

        // Sylvan Hermitree
        add(r, 25824484L,
                on("hermit", EffectType.IGNITION).oncePerTurn().drawsCards().condition(ctx -> up(ctx.source()) && hasDeck(ctx))
                        .resolve(ctx -> { if (excavateOne(ctx)) ctx.draw(ctx.controller(), 1); }),
                bloom().condition(LvalScriptsE::hasDeck).resolve(ctx -> {
                    int limit = Math.min(3, deck(ctx).size());
                    if (limit < 2) return;
                    int n = 1 + ctx.chooseOption(ctx.controller(), "ygocraft.select.look_count",
                            IntStream.rangeClosed(1, limit).mapToObj(i -> "ygocraft.option.number_" + i).toList());
                    List<CardInstance> seen = List.copyOf(deck(ctx).subList(0, n));
                    ctx.reorderDeckTop(ctx.controller(), ctx.select("ygocraft.select.order_top", seen, n, n));
                }));

        // Sylvan Cherubsprout
        add(r, 10753491L,
                on("sprout", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep()
                        .when((ctx, e) -> summonedSelf(ctx, e, false, true))
                        .condition(LvalScriptsE::hasDeck).resolve(ctx -> excavateMany(ctx, 2)),
                bloom().hardOncePerTurn().specialSummons()
                        .condition(ctx -> freeZone(ctx) && !sprouts(ctx).isEmpty())
                        .resolve(ctx -> {
                            var found = sprouts(ctx);
                            if (found.isEmpty() || !freeZone(ctx)) return;
                            summon(ctx, ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }));

        // Sylvan Mikorange
        add(r, 47077318L,
                on("fall", EffectType.TRIGGER).optional().canMissTiming().allowedInDamageStep().when(LvalScriptsE::destroyedByOpponent)
                        .condition(LvalScriptsE::hasDeck).resolve(LvalScriptsE::excavateOne),
                bloom().condition(ctx -> ctx.state().player(ctx.controller()).monsters().stream().anyMatch(c -> c.isFaceUp() && plant(ctx, c)))
                        .resolve(ctx -> ctx.state().player(ctx.controller()).monsters().stream().filter(c -> c.isFaceUp() && plant(ctx, c))
                                .toList().forEach(c -> ctx.modifyStats(c, 300, 300))));

        // Mystic Macrocarpa Seed : 2 effets identiques, le 2e proposé une fois le 1er utilisé (« up to twice per turn »).
        add(r, 51912531L,
                on("earth_only", EffectType.CONTINUOUS).restriction(RestrictionKind.SYNCHRO_MATERIAL_ONLY_FOR,
                        (ctx, c) -> c.data.isMonster() && c.data.monster().attribute() == Attribute.EARTH),
                shrink("seed").condition(ctx -> up(ctx.source())),
                shrink("seed_again").condition(ctx -> up(ctx.source()) && ctx.hardUsedThisTurn("seed")));

        // Alsei, the Sylvan High Protector
        add(r, 10406322L,
                on("declare", EffectType.IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && hasDeck(ctx) && !ctx.allCardNames().isEmpty())
                        .cost(MfcScripts.declareName(Cost.NONE))
                        .resolve(ctx -> {
                            List<CardData> all = ctx.allCardNames();
                            if (all.isEmpty() || deck(ctx).isEmpty()) return;
                            String name = all.get(ctx.costValue()).name();
                            CardInstance top = ctx.excavate(ctx.controller(), 1).getFirst();
                            if (top.data.name().equals(name)) ctx.returnToHand(top);
                            else ctx.sendToGraveyard(top);
                        }),
                on("root", EffectType.TRIGGER).optional().hardOncePerTurn()
                        .when((ctx, e) -> {
                            if (!up(ctx.source()) || !(e instanceof DuelEvent.SentByEffect s) || s.from() != ZoneType.DECK) return false;
                            CardInstance c = ctx.state().card(s.uid());
                            return c != null && c.owner == ctx.controller();
                        })
                        .cost(Cost.detach(1))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t)) return;
                            if (t.data.isExtraDeck() || topOrBottom(ctx) == 0) ctx.sendToDeckTop(t);
                            else ctx.sendToDeckBottom(t);
                        }));

        // Mount Sylvania
        add(r, 70222318L, on("activate", EffectType.CARD_ACTIVATION),
                on("sylvan_seek", EffectType.IGNITION).hardOncePerTurn()
                        .condition(ctx -> ctx.source().isFaceUp() && !sylvansInDeck(ctx).isEmpty())
                        .cost(Cost.choose("ygocraft.select.send_to_grave", LvalScriptsE::plantsToSend, 1,
                                (ctx, l) -> ctx.sendToGraveyard(l.getFirst())))
                        .resolve(LvalScriptsE::sylvanOnTop),
                on("mountain", EffectType.TRIGGER).optional().oncePerTurn()
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END
                                && ctx.state().turnPlayer() == ctx.opponent() && ctx.source().zone().isOnField() && ctx.source().isFaceUp()
                                && hasDeck(ctx))
                        .resolve(ctx -> {
                            if (deck(ctx).isEmpty()) return;
                            CardInstance c = ctx.excavate(ctx.controller(), 1).getFirst();
                            if (plant(ctx, c)) ctx.sendToGraveyard(c);
                            else if (topOrBottom(ctx) == 1) ctx.sendToDeckBottom(c);
                        }));

        // Sylvan Blessing
        add(r, 91650245L, on("activate", EffectType.CARD_ACTIVATION).specialSummons()
                .condition(ctx -> freeZone(ctx) && !offerings(ctx).isEmpty())
                .resolve(ctx -> {
                    var hand = offerings(ctx);
                    if (hand.isEmpty() || !freeZone(ctx)) return;
                    CardInstance put = ctx.select("ygocraft.select.to_deck", hand, 1, 1).getFirst();
                    int where = topOrBottom(ctx);
                    var found = blessed(ctx, put);
                    CardInstance c = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    var pos = ctx.choosePosition(c);
                    if (where == 0) ctx.sendToDeckTop(put); else ctx.sendToDeckBottom(put);
                    if (put.zone() == ZoneType.HAND || !ctx.specialSummon(c, ctx.controller(), pos)) return;
                    int uid = c.uid, life = c.incarnation();
                    CardFilter it = (x, y) -> y.uid == uid && y.incarnation() == life;
                    ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_SPELLS, it);
                    ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_TRAPS_AURA, it);
                    ctx.restrictThisTurn(RestrictionKind.UNAFFECTED_BY_OTHER_MONSTER_EFFECTS, it);
                    ctx.atEndPhase(hook -> hook.applyOutsideChain(end -> {
                        CardInstance m = end.state().card(uid);
                        if (m == null || m.incarnation() != life || m.zone() != ZoneType.MONSTER_ZONE) return;
                        if (topOrBottom(end) == 0) end.sendToDeckTop(m); else end.sendToDeckBottom(m);
                    }));
                }));
    }

    /** 0 : dessus du Deck, 1 : dessous. */
    private static int topOrBottom(EffectContext ctx) {
        return ctx.chooseOption(ctx.controller(), "ygocraft.select.top_or_bottom",
                List.of("ygocraft.option.deck_top", "ygocraft.option.deck_bottom"));
    }

    private static boolean smallPlant(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && plant(ctx, c) && ctx.levelAtMost(c, 4)
                && ctx.canBeSpecialSummoned(c);
    }

    private static List<CardInstance> sprouts(EffectContext ctx) {
        return deck(ctx).stream().filter(c -> plant(ctx, c) && ctx.level(c) == 1 && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> plantsToSend(EffectContext ctx) {
        var me = ctx.state().player(ctx.controller());
        List<CardInstance> out = new ArrayList<>(me.hand().stream().filter(c -> plant(ctx, c)).toList());
        me.monsters().stream().filter(c -> c.isFaceUp() && !c.isToken() && plant(ctx, c)).forEach(out::add);
        return out;
    }

    /** Les monstres « Sylvan » de la main ou du Cimetière qu'on peut Invoquer après avoir replacé {@code put}. */
    private static List<CardInstance> blessed(EffectContext ctx, CardInstance put) {
        var me = ctx.state().player(ctx.controller());
        return java.util.stream.Stream.concat(me.hand().stream(), me.graveyard().stream())
                .filter(c -> c != put && c.data.isMonster() && sylvanCard(c) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> offerings(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c != ctx.source() && !blessed(ctx, c).isEmpty()).toList();
    }

    private static EffectDefinition.Builder shrink(String key) {
        return on(key, EffectType.IGNITION).hardOncePerTurn()
                .target(Targeting.exactly(1, (ctx, c) -> up(c) && ctx.hasAttribute(c, Attribute.EARTH) && ctx.level(c) > 1))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && up(t) && ctx.level(t) > 1) ctx.lowerLevelOnField(t, 1);
                });
    }
}
