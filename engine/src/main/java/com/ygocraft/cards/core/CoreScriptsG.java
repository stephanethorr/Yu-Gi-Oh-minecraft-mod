package com.ygocraft.cards.core;

import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;
import static com.ygocraft.engine.effect.EffectType.CONTINUOUS;
import static com.ygocraft.engine.effect.EffectType.IGNITION;
import static com.ygocraft.engine.effect.EffectType.QUICK;
import static com.ygocraft.engine.effect.EffectType.TRIGGER;

import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.MonsterFrame;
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
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import com.ygocraft.engine.summon.SummonType;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Clash of Rebellions, lot G : Raidraptor, Infernoid, Kozmo, Kaiju, Mistaken Arrest. */
public final class CoreScriptsG {
    private CoreScriptsG() {}

    private static final String RAPTOR = "Raidraptor", INFERNOID = "Infernoid", KOZMO = "Kozmo", KAIJU = "Kaiju";

    static void register(CardScriptRegistry r) {
        raidraptors(r);
        infernoids(r);
        kozmo(r);
        kaiju(r);
        // Mistaken Arrest
        add(r, 4227096L, on("activate", CARD_ACTIVATION)
                .resolve(ctx -> ctx.restrictUntilEndOfTurn(RestrictionKind.NO_SEARCH, (c2, c) -> true,
                        ctx.state().turnNumber() + (ctx.state().turnPlayer() == ctx.controller() ? 2 : 1))));
    }

    // ------------------------------------------------------------------ Raidraptor

    private static void raidraptors(CardScriptRegistry r) {
        // Raidraptor - Fuzzy Lanius
        add(r, 5929801L,
                on("fuzzy_hand", IGNITION).fromHand().hardOncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(ctx.source())
                                && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && raptor(c)
                                && !Filters.hasName(c, "Raidraptor - Fuzzy Lanius")))
                        .cost(raptorOath())
                        .resolve(ctx -> {
                            CardInstance self = ctx.source();
                            if (self.zone() == ZoneType.HAND && room(ctx) && ctx.canBeSpecialSummoned(self))
                                ctx.specialSummon(self, ctx.controller(), ctx.choosePosition(self));
                        }),
                on("grave_fuzzy", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when(CoreScriptsG::sentToGy)
                        .condition(ctx -> !fuzzies(ctx).isEmpty())
                        .cost(raptorOath())
                        .resolve(ctx -> search(ctx, fuzzies(ctx))));

        // Raidraptor - Singing Lanius
        add(r, 31314549L,
                on("procedure", CONTINUOUS).handSpecialSummon(ctx -> !ctx.usedOncePerDuel("procedure:31314549:" + ctx.state().turnNumber())
                        && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && c.data.isMonster() && c.data.monster().isXyz())),
                rule("once", RestrictionKind.PROCEDURE_ONCE_PER_TURN, Filters.self()));

        // Rank-Up-Magic Raptor's Force
        add(r, 43383478L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> ctx.destroyedAndSentThisTurn().stream()
                        .anyMatch(c -> raptor(c) && c.data.monster().isXyz()))
                .target(Targeting.exactly(1, CoreScriptsG::forceTarget))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!room(ctx) || !ctx.isStillValidTarget(t) || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                    CardInstance base = ctx.state().card(t.uid);
                    List<CardInstance> found = me(ctx).extraDeck().stream()
                            .filter(x -> rankUpFrom(x, base) && ctx.rankUpSummonable(x, base)).toList();
                    if (found.isEmpty()) return;
                    CardInstance x = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.rankUpSummon(x, base, ctx.choosePosition(x));
                }));

        // Raidraptor - Return
        add(r, 30500113L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep()
                        .condition(ctx -> ctx.recentEvents().stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d
                                && d.byBattle() && lostRaptor(ctx, d.uid()) != null))
                        .target(Targeting.exactly(1, (ctx, c) -> myGrave(ctx, c) && c.data.isMonster() && raptor(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.returnToHand(t);
                        }),
                on("grave_return", TRIGGER).optional().hardOncePerTurn().allowedInDamageStep()
                        .when((ctx, e) -> ctx.source().zone() == ZoneType.GRAVEYARD && e instanceof DuelEvent.CardDestroyed d
                                && !d.byBattle() && d.uid() != ctx.source().uid && lostFaceUpRaptor(ctx, d.uid()))
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && !raptorCards(ctx).isEmpty())
                        .cost(banishSelf())
                        .resolve(ctx -> search(ctx, raptorCards(ctx))));

        // Raptor's Gust
        add(r, 66994718L, on("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> MrdScripts.cardActivationBelow(ctx, true, true)
                        && java.util.stream.Stream.concat(me(ctx).monsters().stream(), me(ctx).spellTraps().stream())
                        .anyMatch(c -> c.isFaceUp() && c != ctx.source() && Filters.isArchetype(c, RAPTOR)))
                .resolve(ctx -> { if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo()); }));
    }

    private static boolean raptor(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, RAPTOR); }

    /** « You cannot Special Summon monsters the turn you activate…, except "Raidraptor" monsters. » */
    private static Cost raptorOath() {
        return Cost.of(ctx -> !ctx.specialSummonedOutsideArchetypeThisTurn(ctx.controller(), RAPTOR),
                ctx -> ctx.restrictThisTurn(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING, (c2, c) -> !raptor(c)));
    }

    private static List<CardInstance> fuzzies(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.hasName(c, "Raidraptor - Fuzzy Lanius")).toList();
    }

    private static List<CardInstance> raptorCards(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.isArchetype(c, RAPTOR)).toList();
    }

    private static boolean rankUpFrom(CardInstance x, CardInstance base) {
        return x.data.isMonster() && x.data.monster().isXyz() && Filters.isArchetype(x, RAPTOR) && x.rank() == base.rank() + 1;
    }

    private static boolean forceTarget(EffectContext ctx, CardInstance c) {
        return myGrave(ctx, c) && raptor(c) && c.data.monster().isXyz() && room(ctx) && ctx.canBeSpecialSummoned(c)
                && me(ctx).extraDeck().stream().anyMatch(x -> rankUpFrom(x, c) && ctx.canBeSpecialSummonedFromExtra(x));
    }

    /** Le « Raidraptor » que vous contrôliez, disparu avec cet événement, sinon {@code null}. */
    private static CardInstance lostRaptor(EffectContext ctx, int uid) {
        CardInstance c = ctx.departed(uid);
        return c != null && raptor(c) && ctx.zoneWhenItLeftTheField(c) == ZoneType.MONSTER_ZONE
                && ctx.controllerWhenItLeftTheField(c) == ctx.controller() ? c : null;
    }

    private static boolean lostFaceUpRaptor(EffectContext ctx, int uid) {
        CardInstance c = lostRaptor(ctx, uid);
        return c != null && ctx.wasFaceUpWhenItLeftTheField(c);
    }

    // ------------------------------------------------------------------ Infernoid

    private static void infernoids(CardScriptRegistry r) {
        // Infernoid Decatron
        add(r, 58446973L, on("decatron", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                .condition(ctx -> !decatronPool(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> pool = decatronPool(ctx);
                    if (pool.isEmpty()) return;
                    CardInstance sent = ctx.select("ygocraft.select.send_to_grave", pool, 1, 1).getFirst();
                    int level = sent.data.monster().level();
                    long cardId = sent.data.id();
                    String name = sent.data.name();
                    ctx.sendToGraveyard(sent);
                    ctx.shuffleDeck(ctx.controller());
                    CardInstance self = ctx.source();
                    CardInstance there = ctx.state().card(sent.uid);
                    if (there == null || there.zone() != ZoneType.GRAVEYARD || !up(self)) return;
                    ctx.setCardCounter(self, EffectContext.LEVEL_COUNTER, ctx.cardCounter(self, EffectContext.LEVEL_COUNTER) + level);
                    ctx.rename(self, name);
                    ctx.gainEffectsWhileOnField(self, cardId);
                }));

        // Infernoid Tierra
        add(r, 82734805L, on("tierra", TRIGGER).optional().allowedInDamageStep()
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.FUSION)
                .condition(ctx -> tierraApplies(ctx, names(ctx)))
                .resolve(ctx -> tierra(ctx, names(ctx))));

        // Void Imagination
        CardFilter lowered = (ctx, c) -> c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && c.controller() == ctx.controller()
                && c.data.isMonster() && Filters.isArchetype(c, INFERNOID) && c.data.monster().level() >= 2;
        add(r, 31444249L,
                on("activate", CARD_ACTIVATION),
                rule("level_one", RestrictionKind.LEVEL_BECOMES_ONE, lowered),
                rule("half", RestrictionKind.HALVE_BATTLE_DAMAGE_DEALT, lowered),
                on("void_fusion", IGNITION).specialSummons()
                        .condition(ctx -> ctx.source().zone().isOnField() && ctx.source().isFaceUp() && !voidFusions(ctx).isEmpty())
                        .cost(Cost.sending(Cost.of(ctx -> ctx.source().zone().isOnField(), ctx -> ctx.sendToGraveyard(ctx.source()))))
                        .resolve(CoreScriptsG::voidFusion));
    }

    private static List<CardInstance> decatronPool(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, INFERNOID)
                && !Filters.hasName(c, "Infernoid Decatron")).toList();
    }

    private static int names(EffectContext ctx) {
        return (int) ctx.fusionMaterialsUsed(ctx.source()).stream().map(c -> c.data.name()).distinct().count();
    }

    private static boolean tierraApplies(EffectContext ctx, int n) {
        int foe = ctx.opponent(), me = ctx.controller();
        PlayerState a = ctx.state().player(me), b = ctx.state().player(foe);
        return n >= 3 && a.extraDeck().size() >= 3 && b.extraDeck().size() >= 3
                || n >= 5 && a.deck().size() >= 3 && b.deck().size() >= 3
                || n >= 8 && !a.banished().isEmpty() && !b.banished().isEmpty()
                || n >= 10 && a.hand().size() + b.hand().size() > 0;
    }

    private static void tierra(EffectContext ctx, int n) {
        int[] players = {ctx.controller(), ctx.opponent()};
        if (n >= 3) choose(ctx, players, p -> ctx.state().player(p).extraDeck(), 3, 3).forEach(ctx::sendToGraveyard);
        if (n >= 5) for (int p : players) ctx.sendTopOfDeckToGraveyard(p, 3);
        if (n >= 8) choose(ctx, players, p -> ctx.state().player(p).banished(), 1, 3).forEach(ctx::sendToGraveyard);
        if (n >= 10) {
            List<CardInstance> hands = new ArrayList<>();
            for (int p : players) hands.addAll(ctx.state().player(p).hand());
            hands.forEach(ctx::sendToGraveyard);
        }
    }

    /** Chaque joueur choisit de {@code min} à {@code max} de ses cartes (toutes s'il en a moins). */
    private static List<CardInstance> choose(EffectContext ctx, int[] players,
                                             java.util.function.IntFunction<List<CardInstance>> zone, int min, int max) {
        List<CardInstance> out = new ArrayList<>();
        for (int p : players) {
            List<CardInstance> cards = List.copyOf(zone.apply(p));
            if (!cards.isEmpty()) out.addAll(ctx.select(p, "ygocraft.select.send_to_grave", cards,
                    Math.min(min, cards.size()), Math.min(max, cards.size())));
        }
        return out;
    }

    private static final int FROM_DECK_MAX = 6;

    private static List<CardInstance> voidPool(EffectContext ctx) {
        List<CardInstance> pool = new ArrayList<>(me(ctx).hand().stream().filter(c -> c != ctx.source() && c.data.isMonster()).toList());
        pool.addAll(me(ctx).monsters());
        if (fromExtra(ctx, ctx.opponent()) && !fromExtra(ctx, ctx.controller()))
            me(ctx).deck().stream().filter(c -> c.data.isMonster()).forEach(pool::add);
        if (ctx.chainMaterial()) com.ygocraft.cards.lob.LobScripts.addChainMaterials(ctx, pool);
        return pool;
    }

    private static boolean fromExtra(EffectContext ctx, int player) {
        return ctx.state().player(player).monsters().stream()
                .anyMatch(c -> ctx.wasSpecialSummoned(c) && ctx.arrivedFrom(c) == ZoneType.EXTRA_DECK);
    }

    private static List<CardInstance> voidFusions(EffectContext ctx) {
        if (ctx.isRuleActive(RestrictionKind.NO_FUSION_SUMMONS)) return List.of();
        List<CardInstance> pool = voidPool(ctx);
        return me(ctx).extraDeck().stream().filter(f -> f.data.isMonster() && f.data.monster().frame() == MonsterFrame.FUSION
                && Filters.isArchetype(f, INFERNOID) && !ctx.controlsUniqueCopy(f)
                && (ctx.canBeFusionSummoned(f) || pool.stream().anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE))
                && completes(ctx, f, usable(ctx, f, pool), new ArrayList<>(), 0)).toList();
    }

    private static List<CardInstance> usable(EffectContext ctx, CardInstance f, List<CardInstance> pool) {
        return pool.stream().filter(c -> MaterialRules.fusionMaterial(f.data, ctx.materialData(c))).toList();
    }

    /** {@code chosen} peut-il devenir un jeu valide du nombre minimal de Matériels ? */
    private static boolean completes(EffectContext ctx, CardInstance f, List<CardInstance> pool, List<CardInstance> chosen, int from) {
        if (chosen.size() >= MaterialRules.fusionCount(f.data))
            return MaterialRules.fusion(f.data, chosen.stream().map(ctx::materialData).toList());
        for (int i = from; i < pool.size(); i++) {
            if (chosen.contains(pool.get(i))) continue;
            chosen.add(pool.get(i));
            boolean ok = completes(ctx, f, pool, chosen, i + 1);
            chosen.removeLast();
            if (ok) return true;
        }
        return false;
    }

    private static void voidFusion(EffectContext ctx) {
        List<CardInstance> fusions = voidFusions(ctx);
        if (fusions.isEmpty()) return;
        CardInstance f = ctx.select("ygocraft.select.fusion_monster", fusions, 1, 1).getFirst();
        List<CardInstance> all = voidPool(ctx), pool = usable(ctx, f, all);
        List<CardInstance> mats = new ArrayList<>();
        while (mats.size() < MaterialRules.fusionCount(f.data)) {
            List<CardInstance> next = pool.stream().filter(c -> {
                if (mats.contains(c)) return false;
                List<CardInstance> with = new ArrayList<>(mats);
                with.add(c);
                return completes(ctx, f, pool, with, 0);
            }).toList();
            if (next.isEmpty()) return;
            mats.add(ctx.select("ygocraft.select.fusion_materials", next, 1, 1).getFirst());
        }
        if (MaterialRules.openEnded(f.data)) {                 // « 1 or more » : le reste au choix, main / Terrain puis Deck
            addMore(ctx, f, mats, pool.stream().filter(c -> c.zone() != ZoneType.DECK).toList(), Integer.MAX_VALUE);
            addMore(ctx, f, mats, pool.stream().filter(c -> c.zone() == ZoneType.DECK).toList(),
                    (ctx.chainMaterial() ? Integer.MAX_VALUE : FROM_DECK_MAX) - (int) mats.stream().filter(c -> c.zone() == ZoneType.DECK).count());
        }
        boolean deck = mats.stream().anyMatch(c -> c.zone() == ZoneType.DECK);
        BattlePosition pos = ctx.choosePosition(f);
        ctx.lendFusionMaterials(all);
        java.util.Set<ZoneType> normal = fromExtra(ctx, ctx.opponent()) && !fromExtra(ctx, ctx.controller())
                ? java.util.Set.of(ZoneType.HAND, ZoneType.MONSTER_ZONE, ZoneType.DECK) : com.ygocraft.cards.lob.LobScripts.HAND_AND_FIELD;
        boolean chain = com.ygocraft.cards.lob.LobScripts.useChain(ctx, f, mats, normal);
        if (chain ? ctx.fusionSummonBanishingExact(f, mats) : ctx.fusionSummonExact(f, mats)) {
            ctx.summonedInPosition(f, pos);
            if (chain) com.ygocraft.cards.lob.LobScripts.chainMaterialPrice(ctx, f);
        }
        if (deck) ctx.shuffleDeck(ctx.controller());
    }

    private static void addMore(EffectContext ctx, CardInstance f, List<CardInstance> mats, List<CardInstance> from, int max) {
        List<CardInstance> more = from.stream().filter(c -> !mats.contains(c)
                && MaterialRules.extraMaterial(f.data, ctx.materialData(c))).toList();
        int n = Math.min(max, more.size());
        if (n > 0) mats.addAll(ctx.select("ygocraft.select.more_materials", more, 0, n));
    }

    // ------------------------------------------------------------------ Kozmo

    private static void kozmo(CardScriptRegistry r) {
        // Kozmo Farmgirl
        add(r, 31061682L,
                jump("farm_jump", 4),
                on("farm_search", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.BattleDamage d && d.sourceUid() == ctx.source().uid
                                && d.player() == ctx.opponent() && d.amount() > 0 && up(ctx.source()))
                        .condition(ctx -> !kozmoCards(ctx).isEmpty())
                        .cost(Cost.payLp(500))
                        .resolve(ctx -> search(ctx, kozmoCards(ctx))));

        // Kozmo Goodwitch
        add(r, 67050396L,
                jump("witch_jump", 5),
                on("witch_flip", IGNITION).oncePerTurn().threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.TARGETED_MONSTER)
                        .condition(ctx -> up(ctx.source()))
                        .cost(Cost.payLp(500))
                        .target(Targeting.exactly(1, (ctx, c) -> up(c) && c.controller() == ctx.opponent() && ctx.canBeTurnedFaceDown(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && up(t)) ctx.changePosition(t, BattlePosition.FACE_DOWN_DEFENSE);
                        }));

        // Kozmo Sliprider
        add(r, 94454495L,
                on("slip_break", TRIGGER).optional().allowedInDamageStep().destroysTargets()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() != SummonType.FLIP)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.zone() != ZoneType.MONSTER_ZONE))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t)) ctx.destroy(t);
                        }),
                wreck("grave_slip", 4));

        // Kozmo Forerunner
        add(r, 20849090L,
                rule("veil", RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, Filters.self()),
                on("fore_heal", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.STANDBY && p.step() == null
                                && p.timing() == null && ctx.state().turnPlayer() == ctx.controller() && up(ctx.source()))
                        .resolve(ctx -> ctx.gainLifePoints(ctx.controller(), 1000)),
                wreck("grave_fore", 6));

        // Kozmotown
        add(r, 67237709L,
                on("activate", CARD_ACTIVATION),
                on("town_recall", IGNITION).oncePerTurn()
                        .condition(ctx -> fieldSpell(ctx.source()))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.owner == ctx.controller()
                                && c.isFaceUp() && c.data.isMonster() && Filters.isArchetype(c, KOZMO)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!fieldSpell(ctx.source()) || !ctx.isStillValidTarget(t)) return;
                            int lv = t.data.monster().level();
                            ctx.returnToHand(t);
                            CardInstance now = ctx.state().card(t.uid);
                            if (now == null || now.zone() != ZoneType.HAND) return;
                            ctx.reveal(now);
                            ctx.setLifePoints(ctx.controller(), me(ctx).lifePoints() - lv * 100);
                        }),
                on("town_redraw", IGNITION).oncePerTurn().drawsCards()
                        .condition(ctx -> fieldSpell(ctx.source()) && !me(ctx).deck().isEmpty() && !handKozmo(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> hand = handKozmo(ctx);
                            if (!fieldSpell(ctx.source()) || hand.isEmpty()) return;
                            List<CardInstance> chosen = ctx.select("ygocraft.select.shuffle_into_deck", hand, 1, hand.size());
                            chosen.forEach(ctx::reveal);
                            chosen.forEach(ctx::sendToDeckBottom);
                            ctx.shuffleDeck(ctx.controller());
                            ctx.draw(ctx.controller(), chosen.size());
                        }),
                on("town_wreck", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && !d.byBattle()
                                && ctx.zoneWhenItLeftTheField(ctx.source()) == ZoneType.FIELD_ZONE)
                        .condition(ctx -> !kozmoCards(ctx).isEmpty())
                        .resolve(ctx -> search(ctx, kozmoCards(ctx))));
    }

    private static boolean fieldSpell(CardInstance c) { return c.zone() == ZoneType.FIELD_ZONE && c.isFaceUp(); }

    private static List<CardInstance> kozmoCards(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> Filters.isArchetype(c, KOZMO)).toList();
    }

    private static List<CardInstance> handKozmo(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, KOZMO)).toList();
    }

    /** « During either player's turn: You can banish this card; Special Summon 1 Level N or higher "Kozmo" from your hand. » */
    public static EffectDefinition.Builder jump(String key, int level) {
        Predicate<CardInstance> big = c -> c.data.isMonster() && Filters.isArchetype(c, KOZMO) && c.data.monster().level() >= level;
        return on(key, QUICK).hardOncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && me(ctx).hand().stream()
                        .anyMatch(c -> big.test(c) && ctx.canBeSpecialSummonedWithout(c, ctx.source())))
                .cost(Cost.banishing(Cost.of(ctx -> up(ctx.source()), ctx -> ctx.banish(ctx.source()))))
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).hand().stream().filter(c -> big.test(c) && ctx.canBeSpecialSummoned(c)).toList();
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                });
    }

    /** « If this card is destroyed by battle or card effect and sent to the GY: banish it; Special Summon from the Deck. » */
    public static EffectDefinition.Builder wreck(String key, int level) {
        Predicate<CardInstance> small = c -> c.data.isMonster() && Filters.isArchetype(c, KOZMO) && c.data.monster().level() <= level;
        return on(key, TRIGGER).optional().allowedInDamageStep().specialSummons()
                .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid
                        && ctx.source().zone() == ZoneType.GRAVEYARD)
                .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && room(ctx)
                        && me(ctx).deck().stream().anyMatch(c -> small.test(c) && ctx.canBeSpecialSummoned(c)))
                .cost(banishSelf())
                .resolve(ctx -> {
                    List<CardInstance> found = me(ctx).deck().stream().filter(c -> small.test(c) && ctx.canBeSpecialSummoned(c)).toList();
                    if (found.isEmpty() || !room(ctx)) return;
                    CardInstance m = ctx.select("ygocraft.select.special_summon", found, 1, 1).getFirst();
                    ctx.specialSummon(m, ctx.controller(), ctx.choosePosition(m));
                    ctx.shuffleDeck(ctx.controller());
                });
    }

    // ------------------------------------------------------------------ Kaiju

    private static void kaiju(CardScriptRegistry r) {
        // Dogoran, the Mad Flame Kaiju
        add(r, 93332803L,
                kaijuProcedure(), onlyOneKaiju(),
                on("dogoran_fire", IGNITION).oncePerTurn().threatensMonsters(com.ygocraft.engine.effect.EffectParts.MonsterThreat.ANY_MONSTER)
                        .condition(ctx -> up(ctx.source()) && ctx.source().attacksThisTurn() == 0 && kaijuCounters(ctx) >= 3
                                && !ctx.state().player(ctx.opponent()).monsters().isEmpty())
                        .cost(kaijuCost(3, ctx -> ctx.forbidAttackUntilTurn(ctx.source(), ctx.state().turnNumber())))
                        .resolve(ctx -> ctx.destroyAll(List.copyOf(ctx.state().player(ctx.opponent()).monsters()))));

        // Kumongous, the Sticky String Kaiju
        add(r, 29726552L,
                kaijuProcedure(), onlyOneKaiju(),
                on("web", TRIGGER).optional().canMissTiming()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.player() == ctx.opponent()
                                && s.type() != SummonType.FLIP && up(ctx.source()))
                        .condition(ctx -> kaijuCounters(ctx) >= 2 && !webbed(ctx).isEmpty())
                        .cost(kaijuCost(2, ctx -> webbed(ctx).forEach(m ->
                                ctx.setCardCounter(m, "web_" + ctx.source().uid, ctx.state().turnNumber()))))
                        .resolve(ctx -> {
                            int until = ctx.state().turnNumber() + 1;
                            for (CardInstance m : ctx.state().player(ctx.opponent()).monsters()) {
                                if (!m.isFaceUp() || ctx.cardCounter(m, "web_" + ctx.source().uid) != ctx.state().turnNumber()) continue;
                                int uid = m.uid, life = m.incarnation();
                                ctx.forbidAttackUntilTurn(m, until);
                                ctx.restrictUntilEndOfTurn(RestrictionKind.NEGATE_EFFECTS_THIS_TURN,
                                        (c2, c) -> c.uid == uid && c.incarnation() == life, until);
                            }
                        }));

        // Kyoutou Waterfront
        add(r, 56111151L,
                on("activate", CARD_ACTIVATION),
                on("flood", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.CardMoved m) || !m.from().isOnField() || m.to() != ZoneType.GRAVEYARD
                            || m.uid() == ctx.source().uid || !fieldSpell(ctx.source())) return;
                    int now = ctx.cardCounter(ctx.source(), EffectContext.KAIJU_COUNTER);
                    if (now < 5) ctx.setCardCounter(ctx.source(), EffectContext.KAIJU_COUNTER, now + 1);
                }),
                on("harbor", IGNITION).oncePerTurn()
                        .condition(ctx -> fieldSpell(ctx.source()) && ctx.cardCounter(ctx.source(), EffectContext.KAIJU_COUNTER) >= 3
                                && !kaijuCards(ctx).isEmpty())
                        .resolve(ctx -> { if (fieldSpell(ctx.source())) search(ctx, kaijuCards(ctx)); }),
                rule("dam", RestrictionKind.MAY_REMOVE_COUNTER_INSTEAD, Filters.self()));
    }

    public static EffectDefinition.Builder kaijuProcedure() {
        return on("procedure", CONTINUOUS).kaijuProcedure(ctx -> ctx.state().player(ctx.opponent()).monsters().stream()
                .anyMatch(c -> c.isFaceUp() && Filters.isArchetype(c, KAIJU)));
    }

    public static EffectDefinition.Builder onlyOneKaiju() {
        return rule("one_kaiju", RestrictionKind.UNIQUE_ARCHETYPE_ON_FIELD_PER_PLAYER,
                (ctx, c) -> c.data.isMonster() && Filters.isArchetype(c, KAIJU));
    }

    private static List<CardInstance> kaijuCards(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> c.data.isMonster() && Filters.isArchetype(c, KAIJU)).toList();
    }

    private static List<CardInstance> counterHolders(EffectContext ctx) {
        return ctx.state().allCards().stream()
                .filter(c -> c.zone().isOnField() && ctx.cardCounter(c, EffectContext.KAIJU_COUNTER) > 0)
                .sorted(java.util.Comparator.comparing(c -> c.controller() != ctx.controller())).toList();
    }

    public static int kaijuCounters(EffectContext ctx) {
        return counterHolders(ctx).stream().mapToInt(c -> ctx.cardCounter(c, EffectContext.KAIJU_COUNTER)).sum();
    }

    /**
     * Coût « remove {@code n} Kaiju Counters from anywhere on the field » : avec deux porteurs, le joueur déclare combien
     * viennent du sien (le reste de l'autre) ; {@code also} est payé avec.
     */
    public static Cost kaijuCost(int n, java.util.function.Consumer<EffectContext> also) {
        return Cost.declaring(Cost.of(ctx -> kaijuCounters(ctx) >= n, ctx -> {
            List<CardInstance> holders = counterHolders(ctx);
            int[] split = split(ctx, holders, n);
            int left = n, first = split[0] + (split[1] > split[0] ? ctx.costValue() : 0);
            for (int i = 0; i < holders.size() && left > 0; i++) {
                CardInstance c = holders.get(i);
                int take = Math.min(left, i == 0 ? first : ctx.cardCounter(c, EffectContext.KAIJU_COUNTER));
                ctx.setCardCounter(c, EffectContext.KAIJU_COUNTER, ctx.cardCounter(c, EffectContext.KAIJU_COUNTER) - take);
                left -= take;
            }
            also.accept(ctx);
        }), "ygocraft.select.kaiju_counters", ctx -> {
            int[] split = split(ctx, counterHolders(ctx), n);
            if (split[1] <= split[0]) return List.of();                 // une seule répartition possible : pas de question
            return java.util.stream.IntStream.rangeClosed(split[0], split[1]).mapToObj(k -> "ygocraft.option.number_" + k).toList();
        });
    }

    /** {min, max} de Compteurs pris sur le premier porteur (le vôtre d'abord). */
    private static int[] split(EffectContext ctx, List<CardInstance> holders, int n) {
        if (holders.isEmpty()) return new int[]{0, 0};
        int first = ctx.cardCounter(holders.getFirst(), EffectContext.KAIJU_COUNTER);
        int others = holders.stream().skip(1).mapToInt(c -> ctx.cardCounter(c, EffectContext.KAIJU_COUNTER)).sum();
        return new int[]{Math.max(0, n - others), Math.min(n, first)};
    }

    /** Les monstres adverses face recto de l'Invocation (Normale ou Spéciale) à laquelle on répond. */
    private static List<CardInstance> webbed(EffectContext ctx) {
        List<CardInstance> out = new ArrayList<>();
        for (DuelEvent e : ctx.recentEvents()) {
            if (!(e instanceof DuelEvent.Summoned s) || s.player() != ctx.opponent() || s.type() == SummonType.FLIP) continue;
            CardInstance c = ctx.state().card(s.uid());
            if (c != null && up(c) && !out.contains(c)) out.add(c);
        }
        return out;
    }

    // ------------------------------------------------------------------ commun

    private static boolean sentToGy(EffectContext ctx, DuelEvent e) {
        return e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.to() == ZoneType.GRAVEYARD
                && ctx.source().zone() == ZoneType.GRAVEYARD;
    }

    private static Cost banishSelf() {
        return Cost.banishing(Cost.of(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD && ctx.canBanishFromGraveyard(),
                ctx -> ctx.banish(ctx.source())));
    }

    private static void search(EffectContext ctx, List<CardInstance> found) {
        if (found.isEmpty()) return;
        ctx.select("ygocraft.select.search_deck", found, 1, 1).forEach(c -> {
            ctx.returnToHand(c);
            ctx.reveal(c);
        });
        ctx.shuffleDeck(ctx.controller());
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }

    private static boolean room(EffectContext ctx) { return me(ctx).roomForMonster(0); }

    private static boolean up(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean myGrave(EffectContext ctx, CardInstance c) { return c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller(); }

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition.Builder rule(String key, RestrictionKind kind, CardFilter f) {
        return EffectDefinition.builder(key, CONTINUOUS).restriction(kind, f);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }
}
