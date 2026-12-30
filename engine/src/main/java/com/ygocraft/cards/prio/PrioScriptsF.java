package com.ygocraft.cards.prio;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts.CardFilter;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.EventListener;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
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

import static com.ygocraft.engine.effect.EffectType.*;

/** Primal Origin et Realm of Light (SDLI), lot F. */
final class PrioScriptsF {
    private PrioScriptsF() {}

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static void add(CardScriptRegistry r, long id, EffectDefinition.Builder... effects) {
        r.register(new SimpleScript(id, java.util.Arrays.stream(effects).map(EffectDefinition.Builder::build).toList()));
    }

    private static boolean up(CardInstance c) { return c != null && c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }

    private static boolean lightsworn(CardInstance c) { return Filters.isArchetype(c, "Lightsworn"); }

    private static int free(EffectContext ctx) { return 5 - ctx.state().player(ctx.controller()).monsters().size(); }

    private static List<CardInstance> deck(EffectContext ctx) { return ctx.state().player(ctx.controller()).deck(); }

    static void register(CardScriptRegistry r) {
        lightsworns(r);
        others(r);
    }

    /** « During each of your End Phases / Once per turn, during your End Phase: Send the top N cards » (obligatoire). */
    private static EffectDefinition.Builder endMill(int n) {
        return on("mill", TRIGGER).oncePerTurn()
                .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged p && p.phase() == Phase.END && p.timing() == null
                        && up(ctx.source()) && ctx.state().turnPlayer() == ctx.controller())
                .resolve(ctx -> ctx.sendTopOfDeckToGraveyard(ctx.controller(), n));
    }

    private static void lightsworns(CardScriptRegistry r) {
        // Minerva, Lightsworn Maiden
        CardFilter dragon = (ctx, c) -> c.zone() == ZoneType.DECK && c.owner == ctx.controller() && c.data.isMonster()
                && c.data.monster().attribute() == Attribute.LIGHT && c.data.monster().race() == MonsterRace.DRAGON
                && ctx.levelAtMost(c, lightswornNames(ctx));
        add(r, 40164421L,
                on("search", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .condition(ctx -> deck(ctx).stream().anyMatch(c -> dragon.test(ctx, c)))
                        .resolve(ctx -> {
                            List<CardInstance> found = deck(ctx).stream().filter(c -> dragon.test(ctx, c)).toList();
                            if (found.isEmpty()) return;
                            ctx.returnToHand(ctx.selectRevealed("ygocraft.select.search_deck", found, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }),
                on("grave_sent", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid
                                && (m.from() == ZoneType.HAND || m.from() == ZoneType.DECK) && m.to() == ZoneType.GRAVEYARD)
                        .resolve(ctx -> ctx.sendTopOfDeckToGraveyard(ctx.controller(), 1)),
                endMill(2));

        // Raiden, Hand of the Lightsworn
        add(r, 77558536L,
                on("raid", IGNITION).hardOncePerTurn()
                        .condition(ctx -> up(ctx.source()) && deck(ctx).size() >= 2)
                        .resolve(ctx -> {
                            List<CardInstance> top = new ArrayList<>(deck(ctx).subList(0, Math.min(2, deck(ctx).size())));
                            ctx.sendTopOfDeckToGraveyard(ctx.controller(), 2);
                            if (top.stream().anyMatch(c -> c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && lightsworn(c))
                                    && up(ctx.source()))
                                ctx.modifyStatsUntil(ctx.source(), 200, 0, EffectContext.Until.END_OF_NEXT_TURN);
                        }),
                endMill(2));

        // Lightsworn Sanctuary
        CardFilter back = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && lightsworn(c) && c.uid != ctx.costValue();
        add(r, 52665542L,
                on("activate", CARD_ACTIVATION),
                on("rescue", IGNITION).oncePerTurn()
                        .condition(ctx -> ctx.source().zone().isOnField() && ctx.source().isFaceUp() && !handLightsworn(ctx).isEmpty()
                                && (graveLightsworn(ctx) > 0))
                        .cost(Cost.sending(Cost.choose("ygocraft.select.send_to_graveyard", PrioScriptsF::handLightsworn, 1,
                                (ctx, chosen) -> {
                                    ctx.setCostValue(chosen.getFirst().uid);
                                    chosen.forEach(ctx::sendToGraveyard);
                                })))
                        .target(Targeting.exactly(1, back).chosenAfterCost())
                        .resolve(ctx -> {
                            if (!ctx.source().zone().isOnField() || !ctx.source().isFaceUp()) return;
                            if (ctx.isStillValidTarget(ctx.target(0))) ctx.returnToHand(ctx.target(0));
                        }),
                on("shine", CONTINUOUS).onEvent(EventListener.batch((ctx, events) -> {
                    if (events.stream().anyMatch(e -> e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.DECK
                            && m.to() == ZoneType.GRAVEYARD && ctx.state().card(m.uid()) != null
                            && ctx.state().card(m.uid()).owner == ctx.controller()))
                        ctx.setCardCounter(ctx.source(), "shown_shine", ctx.cardCounter(ctx.source(), "shown_shine") + 1);
                })),
                on("sanctuary", CONTINUOUS).restriction(RestrictionKind.SHINE_COUNTERS_SAVE_LIGHTSWORN, Filters.self()));

        // Michael, the Arch-Lightsworn (matériels lus par MaterialRules)
        CardFilter returnable = (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller() && c.data.isMonster()
                && lightsworn(c) && c != ctx.source();
        add(r, 4779823L,
                on("exile", IGNITION).oncePerTurn()
                        .condition(ctx -> up(ctx.source()) && ctx.canBanish())
                        .cost(Cost.payLp(1000))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.banish(ctx.target(0)); }),
                on("revenant", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid)
                        .target(new Targeting(1, 99, returnable))
                        .resolve(ctx -> {
                            int n = 0;
                            for (CardInstance t : List.copyOf(ctx.targets())) {
                                if (!ctx.isStillValidTarget(t)) continue;
                                ctx.shuffleIntoDeckOf(t, t.owner);
                                if (t.zone() == ZoneType.DECK || t.zone() == ZoneType.EXTRA_DECK) n++;
                            }
                            if (n > 0) ctx.gainLifePoints(ctx.controller(), 300 * n);
                        }),
                endMill(3));
    }

    private static int lightswornNames(EffectContext ctx) {
        return (int) ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster() && lightsworn(c))
                .map(Filters::nameOf).distinct().count();
    }

    private static List<CardInstance> handLightsworn(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster() && lightsworn(c)).toList();
    }

    private static long graveLightsworn(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> c.data.isMonster() && lightsworn(c)).count();
    }

    // ------------------------------------------------------------------ PRIO

    private static void others(CardScriptRegistry r) {
        // Majesty's Fiend
        add(r, 33746252L,
                on("no_special", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_SPECIAL_SUMMONED, Filters.self()),
                on("silence", CONTINUOUS).restriction(RestrictionKind.MONSTER_EFFECTS_CANNOT_BE_ACTIVATED, CardFilter.ANY));

        // Hazy Flame Hydra — « xyz_gain… » : donné au Xyz Invoqué avec elle.
        add(r, 8696773L,
                on("shroud", CONTINUOUS).restriction(RestrictionKind.CANNOT_BE_TARGETED_BY_OPPONENT, Filters.self()),
                on("fire_only", CONTINUOUS).restriction(RestrictionKind.CONTROLLER_CANNOT_SPECIAL_SUMMON_MATCHING,
                        (ctx, c) -> c.data.isMonster() && c.data.monster().attribute() != Attribute.FIRE),
                on("xyz_gain_attach", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.XYZ)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && c.data.isMonster() && Filters.isArchetype(c, "Hazy Flame")))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t)) ctx.attachMaterial(t, ctx.source());
                        }));

        // Phantom Fortress Enterblathnir — un des 4 effets, une fois par tour pour les 4.
        add(r, 95113856L,
                fortress("fort#field", ctx -> ctx.state().allCards().stream().anyMatch(c -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                        .threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .resolve(ctx -> {
                            List<CardInstance> all = ctx.state().allCards().stream()
                                    .filter(c -> c.zone().isOnField() && c.controller() == ctx.opponent()).toList();
                            if (!all.isEmpty()) ctx.banish(ctx.select("ygocraft.select.banish", all, 1, 1).getFirst());
                        }),
                fortress("fort#hand", ctx -> !ctx.state().player(ctx.opponent()).hand().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                            if (!hand.isEmpty()) ctx.banish(hand.get(ctx.randomIndex(hand.size())));
                        }),
                fortress("fort#grave", ctx -> !ctx.state().player(ctx.opponent()).graveyard().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> grave = ctx.state().player(ctx.opponent()).graveyard();
                            if (!grave.isEmpty()) ctx.banish(ctx.select("ygocraft.select.banish", grave, 1, 1).getFirst());
                        }),
                fortress("fort#deck", ctx -> !ctx.state().player(ctx.opponent()).deck().isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> d = ctx.state().player(ctx.opponent()).deck();
                            if (!d.isEmpty()) ctx.banish(d.getFirst());
                        }));

        // Blizzard Thunderbird
        add(r, 50920465L, on("blizzard", IGNITION).hardOncePerTurn().specialSummons()
                .condition(ctx -> up(ctx.source()) && free(ctx) >= 2 && !fromGrave(ctx).isEmpty())
                .cost(Cost.choose("ygocraft.select.discard_cost", ctx -> ctx.state().player(ctx.controller()).hand().stream()
                                .filter(c -> fromHand(ctx).stream().anyMatch(o -> o != c)).toList(), 1,
                        (ctx, chosen) -> chosen.forEach(ctx::discard)))
                .resolve(ctx -> {
                    if (free(ctx) < 2 || fromHand(ctx).isEmpty() || fromGrave(ctx).isEmpty()) return;
                    CardInstance a = ctx.select("ygocraft.select.special_summon", fromHand(ctx), 1, 1).getFirst();
                    CardInstance b = ctx.select("ygocraft.select.special_summon", fromGrave(ctx), 1, 1).getFirst();
                    var pa = ctx.choosePosition(a);
                    var pb = ctx.choosePosition(b);
                    boolean done = ctx.specialSummon(a, ctx.controller(), pa);
                    done |= ctx.specialSummon(b, ctx.controller(), pb);
                    if (done && up(ctx.source())) {
                        ctx.then();
                        ctx.returnToHand(ctx.source());
                    }
                }));

        // ZS - Vanish Sage (les 2 effets partagent « une fois par tour »)
        add(r, 51865604L,
                on("vanish#draw", IGNITION).hardOncePerTurn().drawsCards()
                        .condition(ctx -> up(ctx.source()) && !deck(ctx).isEmpty() && ctx.state().player(ctx.controller()).monsters().stream()
                                .anyMatch(c -> c.isFaceUp() && Filters.isArchetype(c, "Utopia")))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)),
                on("vanish#recall", TRIGGER).optional().hardOncePerTurn().specialSummons()
                        .threatensMonsters(MonsterThreat.ANY_MONSTER)
                        .when((ctx, e) -> up(ctx.source()) && ctx.state().phase() == Phase.BATTLE && removedFromMyField(ctx, e))
                        .condition(ctx -> up(ctx.source()) && ctx.canBanish() && !weakFoes(ctx).isEmpty())
                        .cost(Cost.banishing(Cost.of(ctx -> up(ctx.source()), ctx -> ctx.banish(ctx.source()))))
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.BANISHED && c.isFaceUp() && c != ctx.source()
                                && ctx.recentEvents().stream().anyMatch(e -> removedFromMyField(ctx, e) && ((DuelEvent.CardMoved) e).uid() == c.uid)
                                && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.isStillValidTarget(t) || free(ctx) <= 0 || !ctx.canBeSpecialSummoned(t)) return;
                            if (!ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                            List<CardInstance> foes = weakFoes(ctx);
                            if (foes.isEmpty()) return;
                            ctx.then();
                            ctx.banish(ctx.select("ygocraft.select.banish", foes, 1, 1).getFirst());
                        }));

        // Cairngorgon, Antiluminescent Knight
        add(r, 21501505L, on("redirect", QUICK).allowedInDamageStep()
                .condition(ctx -> up(ctx.source()) && soleFieldTarget(ctx) != null)
                .cost(Cost.detach(1))
                .target(Targeting.exactly(1, (ctx, c) -> {
                    var link = ctx.respondingTo();
                    CardInstance old = soleFieldTarget(ctx);
                    return link != null && old != null && c != old && c.zone().isOnField() && ctx.isAppropriateTarget(link, c);
                }))
                .resolve(ctx -> {
                    var link = ctx.respondingTo();
                    if (link != null && ctx.isStillValidTarget(ctx.target(0))) ctx.retarget(link, ctx.target(0));
                }));
    }

    /** La seule cible (sur le Terrain) de l'activation à laquelle on répond, sinon null. */
    private static CardInstance soleFieldTarget(EffectContext ctx) {
        var link = ctx.respondingTo();
        if (link == null || link.source() == ctx.source() || link.targetUids().size() != 1) return null;
        CardInstance t = ctx.state().card(link.targetUids().getFirst());
        return t != null && t.zone().isOnField() ? t : null;
    }

    private static EffectDefinition.Builder fortress(String key, com.ygocraft.engine.effect.EffectParts.Condition possible) {
        return on(key, IGNITION).oncePerTurn()
                .condition(ctx -> up(ctx.source()) && ctx.canBanish() && possible.test(ctx))
                .cost(Cost.detach(1));
    }

    private static boolean bird(EffectContext ctx, CardInstance c) {
        return c.data.isMonster() && ctx.race(c) == MonsterRace.WINGED_BEAST && c.data.monster().attribute() == Attribute.WATER
                && !Filters.hasName(c, "Blizzard Thunderbird") && ctx.canBeSpecialSummoned(c);
    }

    private static List<CardInstance> fromHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> bird(ctx, c)).toList();
    }

    private static List<CardInstance> fromGrave(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> bird(ctx, c)).toList();
    }

    private static boolean removedFromMyField(EffectContext ctx, DuelEvent e) {
        if (!(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.MONSTER_ZONE || m.to() != ZoneType.BANISHED) return false;
        CardInstance c = ctx.state().card(m.uid());
        return c != null && c != ctx.source() && ctx.controllerWhenItLeftTheField(c) == ctx.controller();
    }

    private static List<CardInstance> weakFoes(EffectContext ctx) {
        return ctx.state().player(ctx.opponent()).monsters().stream().filter(c -> c.isFaceUp() && ctx.effectiveAtk(c) <= 3000).toList();
    }
}
