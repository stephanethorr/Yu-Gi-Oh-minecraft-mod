package com.ygocraft.cards.crms;

import com.ygocraft.cards.glas.GlasScriptsB;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.Cost;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.EffectParts.TriggerWhen;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static com.ygocraft.engine.effect.EffectContext.A_COUNTER;
import static com.ygocraft.engine.effect.EffectType.*;

/** Crimson Crisis, lot E : Plantes, Bêtes Gladiateurs, Grenouilles, Aliens. */
final class CrmsScriptsE {
    private CrmsScriptsE() {}

    private static final String COUNTER = "shown_counter";

    private static EffectDefinition.Builder on(String key, EffectType type) { return EffectDefinition.builder(key, type); }

    private static EffectDefinition rule(String key, RestrictionKind kind, EffectParts.CardFilter f) {
        return on(key, CONTINUOUS).restriction(kind, f).build();
    }

    private static PlayerState me(EffectContext ctx) { return ctx.state().player(ctx.controller()); }
    private static PlayerState foe(EffectContext ctx) { return ctx.state().player(ctx.opponent()); }
    private static boolean up(CardInstance c) { return c.zone().isOnField() && c.isFaceUp(); }
    private static boolean monsterUp(CardInstance c) { return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp(); }
    private static boolean plant(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.PLANT; }
    private static boolean alien(CardInstance c) { return c.data.isMonster() && Filters.isArchetype(c, "Alien"); }
    private static boolean gladiator(CardInstance c) { return Filters.isArchetype(c, "Gladiator Beast"); }
    private static boolean frog(CardInstance c) {
        return c.data.isMonster() && Filters.nameOf(c).contains("Frog") && !Filters.hasName(c, "Frog the Jam");
    }
    private static boolean moved(EffectContext ctx, int uid, ZoneType from) {
        return ctx.triggerEvents().stream().anyMatch(o -> o instanceof DuelEvent.CardMoved m && m.uid() == uid && m.from() == from
                && m.to() == ZoneType.GRAVEYARD);
    }

    private static void add(CardScriptRegistry r, long id, EffectDefinition... effects) { r.register(SimpleScript.of(id, effects)); }

    // ---- Super Solar Nutrient

    private static List<CardInstance> solarPlants(EffectContext ctx, int maxLevel) {
        return Stream.concat(me(ctx).hand().stream(), me(ctx).deck().stream())
                .filter(c -> plant(ctx, c) && ctx.levelAtMost(c, maxLevel) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static List<CardInstance> solarTributes(EffectContext ctx) {
        return me(ctx).monsters().stream().filter(c -> plant(ctx, c) && ctx.levelAtMost(c, 2) && !solarPlants(ctx, ctx.level(c) + 3).isEmpty()).toList();
    }

    private static CardInstance linked(EffectContext ctx, int counter) {
        if (counter <= 0) return null;
        CardInstance m = ctx.state().card(counter - 1);
        return m != null && m.zone() == ZoneType.MONSTER_ZONE ? m : null;
    }

    // ---- Code A Ancient Ruins

    private static Cost removeTwoCounters() {
        return new Cost() {
            List<CardInstance> holders(EffectContext ctx) {
                return ctx.state().allCards().stream().filter(c -> up(c) && ctx.cardCounter(c, A_COUNTER) > 0).toList();
            }
            public boolean canPay(EffectContext ctx) { return holders(ctx).stream().mapToInt(c -> ctx.cardCounter(c, A_COUNTER)).sum() >= 2; }
            public void pay(EffectContext ctx) { throw new IllegalStateException("choice cost paid without a choice"); }
            public EffectParts.CostChoice choice(EffectContext ctx) {
                List<CardInstance> h = holders(ctx);
                return new EffectParts.CostChoice("ygocraft.select.a_counter_remove", h, 1, Math.min(2, h.size()));
            }
            public boolean chosenAllowed(EffectContext ctx, List<CardInstance> chosen) {
                return chosen.size() == 2 || ctx.cardCounter(chosen.getFirst(), A_COUNTER) >= 2;
            }
            public void pay(EffectContext ctx, List<CardInstance> chosen) {
                int each = chosen.size() == 1 ? 2 : 1;
                chosen.forEach(c -> ctx.setCardCounter(c, A_COUNTER, ctx.cardCounter(c, A_COUNTER) - each));
            }
        };
    }

    static void register(CardScriptRegistry r) {
        // Twilight Rose Knight
        add(r, 2986553L,
                rule("guard", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c.controller() == ctx.controller() && monsterUp(c) && plant(ctx, c)),
                on("call", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid
                                && (s.type() == SummonType.NORMAL || s.type() == SummonType.TRIBUTE))
                        .condition(ctx -> me(ctx).freeMonsterZone() >= 0
                                && me(ctx).hand().stream().anyMatch(c -> plant(ctx, c) && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            List<CardInstance> hand = me(ctx).hand().stream()
                                    .filter(c -> plant(ctx, c) && ctx.levelAtMost(c, 4) && ctx.canBeSpecialSummoned(c)).toList();
                            if (hand.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", hand, 1, 1).getFirst();
                            ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                        }).build());

        // Seed Cannon
        add(r, 81524977L, on("activate", CARD_ACTIVATION).build(),
                on("grow", CONTINUOUS).onEvent(EffectParts.EventListener.batch((ctx, events) -> {
                    boolean any = events.stream().anyMatch(e -> e instanceof DuelEvent.Summoned s
                            && ctx.state().card(s.uid()) != null && plant(ctx, ctx.state().card(s.uid())));
                    if (any && up(ctx.source())) ctx.setCardCounter(ctx.source(), COUNTER, Math.min(5, ctx.cardCounter(ctx.source(), COUNTER) + 1));
                })).build(),
                on("cannon", IGNITION).inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                        .condition(ctx -> up(ctx.source()) && ctx.cardCounter(ctx.source(), COUNTER) > 0)
                        .cost(Cost.sending(Cost.of(ctx -> ctx.cardCounter(ctx.source(), COUNTER) > 0, ctx -> {
                            ctx.setCostValue(ctx.cardCounter(ctx.source(), COUNTER));
                            ctx.sendToGraveyard(ctx.source());
                        })))
                        .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 500 * ctx.costValue())).build());

        // Super Solar Nutrient
        add(r, 28529976L,
                on("activate", CARD_ACTIVATION).specialSummons()
                        .cost(Cost.choose("ygocraft.select.tribute", CrmsScriptsE::solarTributes, 1, (ctx, chosen) -> {
                            ctx.setCostValue(ctx.level(chosen.getFirst()));
                            ctx.tribute(chosen.getFirst());
                        }))
                        .resolve(ctx -> {
                            List<CardInstance> options = solarPlants(ctx, ctx.costValue() + 3);
                            if (!up(ctx.source()) || me(ctx).freeMonsterZone() < 0 || options.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            BattlePosition pos = ctx.choosePosition(c);
                            if (ctx.specialSummon(c, ctx.controller(), pos)) ctx.setCardCounter(ctx.source(), "linked", c.uid + 1);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }).build(),
                on("left", TRIGGER).threatensMonsters()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && !m.to().isOnField() && linked(ctx, ctx.previousCardCounter(ctx.source(), "linked")) != null)
                        .resolve(ctx -> {
                            CardInstance m = linked(ctx, ctx.previousCardCounter(ctx.source(), "linked"));
                            if (m != null) ctx.destroy(m);
                        }).build(),
                on("monster_left", TRIGGER)
                        .when((ctx, e) -> up(ctx.source()) && e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE
                                && m.to() != ZoneType.MONSTER_ZONE && ctx.cardCounter(ctx.source(), "linked") == m.uid() + 1)
                        .resolve(ctx -> { if (up(ctx.source())) ctx.destroy(ctx.source()); }).build());

        // Verdant Sanctuary
        add(r, 80402389L, on("activate", CARD_ACTIVATION).build(),
                on("sanctuary", TRIGGER).optional()
                        .when(TriggerWhen.by((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || !up(ctx.source())) return false;
                            CardInstance c = ctx.state().card(d.uid());
                            return c != null && c.zone() == ZoneType.GRAVEYARD && c.data.isMonster() && ctx.race(c) == MonsterRace.INSECT
                                    && moved(ctx, c.uid, ZoneType.MONSTER_ZONE) && ctx.wasFaceUpWhenItLeftTheField(c)
                                    && ctx.state().player(ctx.controllerWhenItLeftTheField(c)).deck().stream()
                                    .anyMatch(x -> x.data.isMonster() && ctx.race(x) == MonsterRace.INSECT && ctx.level(x) == ctx.level(c));
                        }, (ctx, e) -> ctx.controllerWhenItLeftTheField(ctx.state().card(((DuelEvent.CardDestroyed) e).uid()))))
                        .resolve(ctx -> {
                            // shortcut: Type et Niveau lus au Cimetière (imprimés), pas ceux qu'il avait sur le Terrain
                            List<Integer> levels = ctx.triggerEvents().stream()
                                    .map(e -> e instanceof DuelEvent.CardDestroyed d ? ctx.state().card(d.uid()) : null)
                                    .filter(c -> c != null && c.data.isMonster() && ctx.race(c) == MonsterRace.INSECT
                                            && ctx.controllerWhenItLeftTheField(c) == ctx.controller())
                                    .map(ctx::level).toList();
                            List<CardInstance> options = me(ctx).deck().stream()
                                    .filter(x -> x.data.isMonster() && ctx.race(x) == MonsterRace.INSECT && levels.contains(ctx.level(x))).toList();
                            if (!up(ctx.source()) || options.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.search_deck", options, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build());

        // Ivy Shackles
        add(r, 14730606L, on("activate", CARD_ACTIVATION).build(),
                rule("shackles", RestrictionKind.TREATED_AS_PLANT, (ctx, c) -> c.controller() == ctx.opponent() && monsterUp(c)
                        && ctx.state().turnPlayer() == ctx.controller()),
                on("severed", TRIGGER).drawsCards()
                        .when((ctx, e) -> e instanceof DuelEvent.SentByEffect s && s.uid() == ctx.source().uid && s.from().isOnField()
                                && s.byPlayer() != ctx.source().owner && ctx.source().zone() == ZoneType.GRAVEYARD
                                && ctx.wasFaceUpWhenItLeftTheField(ctx.source()) && ctx.controllerWhenItLeftTheField(ctx.source()) == ctx.source().owner
                                && ctx.destroyedOnFieldThisTurn(ctx.source()))
                        .resolve(ctx -> ctx.draw(ctx.controller(), 1)).build());

        // Wall of Thorns
        add(r, 2779999L, on("activate", CARD_ACTIVATION).threatensMonsters()
                .condition(ctx -> {
                    CardInstance a = ctx.attacker(), t = ctx.attackTarget();
                    return a != null && t != null && a.controller() == ctx.opponent() && t.controller() == ctx.controller()
                            && monsterUp(t) && plant(ctx, t);
                })
                .resolve(ctx -> ctx.destroyAll(foe(ctx).monsters().stream().filter(m -> m.position() == BattlePosition.FACE_UP_ATTACK).toList()))
                .build());

        // Gladiator Beast Samnite
        add(r, 2619149L, GlasScriptsB.battledNote(),
                on("spoils", TRIGGER).optional().allowedInDamageStep()
                        .when((ctx, e) -> {
                            if (!(e instanceof DuelEvent.CardDestroyed d) || !d.byBattle()
                                    || ctx.cardCounter(ctx.source(), "by_gladiator") != 1) return false;
                            return ctx.destroyedByBattleThisTurn(ctx.source()).stream()
                                    .anyMatch(c -> c.uid == d.uid() && c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.opponent());
                        })
                        .condition(ctx -> me(ctx).deck().stream().anyMatch(CrmsScriptsE::gladiator))
                        .resolve(ctx -> {
                            List<CardInstance> options = me(ctx).deck().stream().filter(CrmsScriptsE::gladiator).toList();
                            if (options.isEmpty()) return;
                            ctx.returnToHand(ctx.select("ygocraft.select.search_deck", options, 1, 1).getFirst());
                            ctx.shuffleDeck(ctx.controller());
                        }).build(),
                GlasScriptsB.swap("Gladiator Beast Samnite"));

        // Indomitable Gladiator Beast
        add(r, 55136228L,
                on("activate", CARD_ACTIVATION).allowedInDamageStep()
                        .condition(EffectContext::damageNotYetCalculated)
                        .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && c.controller() == ctx.controller() && gladiator(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && monsterUp(t)) ctx.modifyStatsUntil(t, 500, 0, EffectContext.Until.END_OF_TURN);
                        }).build(),
                on("grave_recover", IGNITION)
                        .condition(ctx -> ctx.source().zone() == ZoneType.GRAVEYARD)
                        .cost(Cost.choose("ygocraft.select.deck_shuffle_own",
                                ctx -> me(ctx).graveyard().stream().filter(c -> c != ctx.source() && gladiator(c)).toList(), 2,
                                (ctx, chosen) -> chosen.forEach(c -> ctx.shuffleIntoDeckOf(c, c.owner))))
                        .resolve(ctx -> { if (ctx.source().zone() == ZoneType.GRAVEYARD) ctx.returnToHand(ctx.source()); }).build());

        // Trojan Gladiator Beast
        add(r, 76384284L, on("activate", CARD_ACTIVATION).specialSummons().drawsCards()
                .condition(ctx -> !me(ctx).deck().isEmpty() && foe(ctx).freeMonsterZone() >= 0
                        && me(ctx).hand().stream().anyMatch(c -> c.data.isMonster() && gladiator(c) && ctx.canBeSpecialSummoned(c)))
                .resolve(ctx -> {
                    List<CardInstance> hand = me(ctx).hand().stream()
                            .filter(c -> c.data.isMonster() && gladiator(c) && ctx.canBeSpecialSummoned(c)).toList();
                    if (hand.isEmpty() || foe(ctx).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", hand, 1, 1).getFirst();
                    if (!ctx.specialSummon(c, ctx.opponent(), ctx.choosePosition(c))) return;
                    ctx.then();
                    ctx.draw(ctx.controller(), 1);
                }).build());

        // Dupe Frog (nom « Des Frog » : moteur, d'après le texte)
        add(r, 46239604L,
                rule("only_me", RestrictionKind.CANNOT_BE_ATTACK_TARGET, (ctx, c) -> c.controller() == ctx.controller()
                        && c != ctx.source() && c.zone() == ZoneType.MONSTER_ZONE),
                on("call", TRIGGER).optional()
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField()
                                && m.to() == ZoneType.GRAVEYARD)
                        .condition(ctx -> Stream.concat(me(ctx).deck().stream(), me(ctx).graveyard().stream())
                                .anyMatch(c -> frog(c) && !Filters.hasName(c, "Dupe Frog") && ctx.addable(c)))
                        .resolve(ctx -> {
                            List<CardInstance> options = Stream.concat(me(ctx).deck().stream(), me(ctx).graveyard().stream())
                                    .filter(c -> frog(c) && !Filters.hasName(c, "Dupe Frog") && ctx.addable(c)).toList();
                            if (options.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.search_deck", options, 1, 1).getFirst();
                            boolean fromDeck = c.zone() == ZoneType.DECK;
                            ctx.returnToHand(c);
                            if (fromDeck) ctx.shuffleDeck(ctx.controller());
                        }).build());

        // Flip Flop Frog
        add(r, 81278754L,
                on("hide", IGNITION).oncePerTurn()
                        .condition(ctx -> monsterUp(ctx.source()) && ctx.faceDownAllowed())
                        .resolve(ctx -> { if (monsterUp(ctx.source())) ctx.changePosition(ctx.source(), BattlePosition.FACE_DOWN_DEFENSE); })
                        .build(),
                on("splash", FLIP).optional()
                        .condition(ctx -> !foe(ctx).monsters().isEmpty() && me(ctx).monsters().stream().anyMatch(c -> c.isFaceUp() && frog(c)))
                        .resolve(ctx -> {
                            int n = (int) me(ctx).monsters().stream().filter(c -> c.isFaceUp() && frog(c)).count();
                            List<CardInstance> foes = new ArrayList<>(foe(ctx).monsters());
                            if (n == 0 || foes.isEmpty()) return;
                            ctx.select("ygocraft.select.return_to_hand", foes, 1, Math.min(n, foes.size())).forEach(ctx::returnToHand);
                        }).build());

        // Submarine Frog
        add(r, 63948258L, rule("pierce", RestrictionKind.PIERCING, Filters.self()));

        // Code A Ancient Ruins
        add(r, 99342953L, on("activate", CARD_ACTIVATION).build(),
                on("record", CONTINUOUS).onEvent(EffectParts.EventListener.batch((ctx, events) -> {
                    boolean fell = events.stream().anyMatch(e -> {
                        if (!(e instanceof DuelEvent.CardDestroyed d)) return false;
                        CardInstance c = ctx.state().card(d.uid());
                        return c != null && alien(c) && ctx.wasFaceUpWhenItLeftTheField(c)
                                && events.stream().anyMatch(o -> o instanceof DuelEvent.CardMoved m && m.uid() == d.uid()
                                && m.from() == ZoneType.MONSTER_ZONE);
                    });
                    if (fell && up(ctx.source())) ctx.setCardCounter(ctx.source(), A_COUNTER, ctx.cardCounter(ctx.source(), A_COUNTER) + 1);
                })).build(),
                on("revive_alien", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> up(ctx.source()) && me(ctx).freeMonsterZone() >= 0)
                        .cost(removeTwoCounters())
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone() == ZoneType.GRAVEYARD && c.owner == ctx.controller()
                                && alien(c) && ctx.canBeSpecialSummoned(c)))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (up(ctx.source()) && ctx.isStillValidTarget(t)) ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }).build());

        // Mysterious Triangle
        add(r, 53291093L, on("activate", CARD_ACTIVATION).destroysTargets().threatensMonsters().specialSummons()
                .target(Targeting.exactly(1, (ctx, c) -> monsterUp(c) && ctx.cardCounter(c, A_COUNTER) > 0))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t) || !ctx.destroy(t)) return;
                    ctx.then();
                    ctx.andThen(next -> {
                        List<CardInstance> deck = next.state().player(next.controller()).deck().stream()
                                .filter(c -> alien(c) && next.level(c) == 4 && next.canBeSpecialSummoned(c)).toList();
                        if (deck.isEmpty() || next.state().player(next.controller()).freeMonsterZone() < 0) return;
                        List<CardInstance> chosen = next.select("ygocraft.select.special_summon", deck, 0, 1);
                        if (chosen.isEmpty()) return;
                        CardInstance c = chosen.getFirst();
                        BattlePosition pos = next.choosePosition(c);
                        if (next.specialSummon(c, next.controller(), pos)) next.destroyAtEndPhaseOfTurn(c, next.state().turnNumber());
                        next.shuffleDeck(next.controller());
                    });
                }).build());
    }
}
