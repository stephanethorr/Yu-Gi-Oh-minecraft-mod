package com.ygocraft.cards.csoc;

import com.ygocraft.cards.crv.CrvScriptsE;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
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
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;
import java.util.Set;

import static com.ygocraft.cards.csoc.CsocScripts.*;
import static com.ygocraft.engine.effect.EffectType.*;

/** Crossroads of Chaos, lot C : les Plantes. */
final class CsocScriptsC {
    private CsocScriptsC() {}

    static final CardData HORSEYTAIL_TOKEN = token(82994510L, "Horseytail Token", Attribute.WIND, 1, 0, 0);
    static final CardData ROSE_TOKEN = token(71645243L, "Rose Token", Attribute.DARK, 2, 800, 800);
    static final CardData PLANT_TOKEN = token(28062326L, "Plant Token", Attribute.EARTH, 1, 800, 500);
    private static final String FLOWER = CrvScriptsE.COUNTER;

    private static CardData token(long id, String name, Attribute a, int level, int atk, int def) {
        return CardData.monster(id, name, new MonsterData(MonsterFrame.NORMAL, Set.of(), a, MonsterRace.PLANT, level, atk, def),
                "Special Summoned by a card effect.");
    }

    static void register(CardScriptRegistry r) {
        // Rose, Warrior of Revenge
        add(r, 1557341L, on("burn", TRIGGER).inflictsDamage(DamageThreat.OPPONENT)
                .when((ctx, e) -> e instanceof DuelEvent.BattleDamage b && b.sourceUid() == ctx.source().uid && b.player() == ctx.opponent())
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 300)));
        // Nettles. shortcut: le remplacement est automatique (« you can ») comme Zanji ; ajouter une question si on veut refuser.
        add(r, 19505896L, rule("shield", RestrictionKind.DESTROYS_INSTEAD_OF_SELF,
                (ctx, c) -> c != ctx.source() && c.isFaceUp() && plant(ctx, c)));
        // Gigantic Cephalotus
        add(r, 82116191L, on("grow", CONTINUOUS).onEvent((ctx, e) -> {
            if (!(e instanceof DuelEvent.CardMoved m) || m.from() != ZoneType.MONSTER_ZONE || m.to() != ZoneType.GRAVEYARD) return;
            CardInstance c = ctx.state().card(m.uid());
            if (c != null && c != ctx.source() && ctx.source().zone() == ZoneType.MONSTER_ZONE && plant(ctx, c)) ctx.modifyStats(ctx.source(), 200, 0);
        }));
        // Horseytail
        add(r, 82994509L, on("token", TRIGGER).specialSummons().when(CsocScripts::diedInBattle).resolve(CsocScriptsC::horseytailToken));
        // Botanical Girl
        add(r, 84824601L, on("search", TRIGGER).optional()
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from().isOnField() && m.to() == ZoneType.GRAVEYARD)
                .condition(ctx -> !girlTargets(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> found = girlTargets(ctx);
                    if (found.isEmpty()) return;
                    CardInstance c = ctx.selectRevealed("ygocraft.select.add_to_hand", found, 1, 1).getFirst();
                    ctx.returnToHand(c);
                    ctx.shuffleDeck(ctx.controller());
                }));
        // Cursed Fig
        add(r, 18489208L, on("curse", TRIGGER).when(CsocScripts::diedInBattle)
                .target(Targeting.exactly(2, Filters.spellTrapOnField().and((ctx, c) -> !c.isFaceUp())))
                .resolve(CsocScriptsC::curse));
        // Tytannial, Princess of Camellias
        add(r, 11819616L, on("negate", QUICK).allowedInDamageStep()
                .condition(ctx -> ctx.respondingTo() != null && ctx.respondingTo().targetUids().stream()
                        .map(u -> ctx.state().card(u)).anyMatch(c -> c != null && c.zone().isOnField()))
                .cost(tributePlant())
                .resolve(ctx -> ctx.negateActivation(ctx.respondingTo()))
                .threatensMonsters());
        // Queen of Thorns
        add(r, 45500495L, rule("tax", RestrictionKind.HAND_SUMMON_COSTS_1000, (ctx, c) -> !plant(ctx, c)));
        // Seed of Deception
        add(r, 18752938L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0 && !seedlings(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> options = seedlings(ctx);
                    if (options.isEmpty() || me(ctx).freeMonsterZone() < 0) return;
                    CardInstance c = ctx.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                    ctx.specialSummon(c, ctx.controller(), ctx.choosePosition(c));
                }));
        // Mark of the Rose
        add(r, 45247637L, on("activate", CARD_ACTIVATION)
                .cost(Cost.choose("ygocraft.select.banish_graveyard",
                        ctx -> ctx.banishableGraveyardMonsters((x, c) -> plant(x, c)), 1, (ctx, chosen) -> chosen.forEach(ctx::banish)))
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByOpponent()).and(Filters.controlCanChange())))
                .condition(ctx -> me(ctx).freeMonsterZone() >= 0)
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp() && ctx.source().zone().isOnField() && ctx.takeControlWhileOnField(t))
                        ctx.equip(ctx.source(), t, 0, 0);
                }),
                on("release", TRIGGER)
                        .when((ctx, e) -> myPhase(ctx, e, Phase.END) && ctx.equippedMonster(ctx.source()) != null
                                && ctx.equippedMonster(ctx.source()).controller() == ctx.controller())
                        .resolve(ctx -> ctx.releaseControlOf(ctx.source())),
                on("retake", TRIGGER)
                        .when((ctx, e) -> myPhase(ctx, e, Phase.STANDBY) && ctx.equippedMonster(ctx.source()) != null
                                && ctx.equippedMonster(ctx.source()).controller() == ctx.opponent())
                        .resolve(ctx -> {
                            CardInstance m = ctx.equippedMonster(ctx.source());
                            if (m != null) ctx.takeControlWhileOnField(m);
                        }));
        // Black Garden : le moniteur note les monstres Invoqués, le déclencheur les traite tous ensemble
        add(r, 71645242L, on("activate", CARD_ACTIVATION), on("seen", CONTINUOUS).onEvent((ctx, e) -> {
                    if (!(e instanceof DuelEvent.Summoned s) || s.type() == SummonType.FLIP) return;
                    CardInstance c = ctx.state().card(s.uid());
                    if (c != null && monsterUp(c) && c.data.id() != ROSE_TOKEN.id()) ctx.setCardCounter(c, "black_garden", ctx.source().uid + 1);
                }),
                on("wither", TRIGGER).specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.Summoned s && ctx.state().card(s.uid()) != null
                                && marked(ctx, ctx.state().card(s.uid())))
                        .resolve(CsocScriptsC::wither),
                on("bg_harvest", IGNITION).specialSummons().threatensMonsters()
                        .condition(ctx -> ctx.source().zone() == ZoneType.FIELD_ZONE && ctx.source().isFaceUp())
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> ctx.canBeSpecialSummoned(c) && c.data.monster().atk() == plantAtk(ctx))))
                        .resolve(CsocScriptsC::harvest));
        // Miracle Fertilizer
        add(r, 44887817L, on("activate", CARD_ACTIVATION),
                on("fert_revive", IGNITION).oncePerTurn().specialSummons()
                        .condition(ctx -> ctx.source().isFaceUp() && me(ctx).freeMonsterZone() >= 0 && ctx.normalSummonCount(ctx.controller()) == 0)
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> plant(ctx, c) && ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (!ctx.source().zone().isOnField() || !ctx.isStillValidTarget(t)
                                    || !ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t))) return;
                            ctx.setCardCounter(t, "fertilized", ctx.source().uid + 1);
                            int turn = ctx.state().turnNumber();
                            ctx.banNormalSummons(ctx.controller(), turn, turn, true, false);
                        }),
                on("wilt", TRIGGER)
                        .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.from() == ZoneType.MONSTER_ZONE && !m.to().isOnField()
                                && ctx.source().isFaceUp() && ctx.state().card(m.uid()) != null
                                && ctx.previousCardCounter(ctx.state().card(m.uid()), "fertilized") == ctx.source().uid + 1)
                        .resolve(ctx -> { if (ctx.source().zone().isOnField()) ctx.destroy(ctx.source()); }));
        // Fragrance Storm
        add(r, 69584564L, on("activate", CARD_ACTIVATION).drawsCards().threatensMonsters()
                .target(Targeting.exactly(1, Filters.faceUpMonster().and((ctx, c) -> plant(ctx, c))))
                .resolve(CsocScriptsC::fragrance));
        // The World Tree
        add(r, 5973663L, on("activate", CARD_ACTIVATION),
                on("flowers", CONTINUOUS).onEvent(EffectParts.EventListener.batch((ctx, events) -> {
                    boolean plantDied = events.stream().anyMatch(e -> e instanceof DuelEvent.CardDestroyed d && ctx.state().card(d.uid()) != null
                            && plant(ctx, ctx.state().card(d.uid())) && ctx.wasFaceUpWhenItLeftTheField(ctx.state().card(d.uid()))
                            && events.stream().anyMatch(m -> m instanceof DuelEvent.CardMoved mv && mv.uid() == d.uid() && mv.from() == ZoneType.MONSTER_ZONE));
                    if (plantDied) ctx.setCardCounter(ctx.source(), FLOWER, ctx.cardCounter(ctx.source(), FLOWER) + 1);
                })),
                flowers("tree_boost", 1).target(Targeting.exactly(1, Filters.faceUpMonster().and((ctx, c) -> plant(ctx, c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && t.isFaceUp()) ctx.modifyStatsUntil(t, 400, 400, EffectContext.Until.END_OF_TURN);
                        }),
                flowers("tree_destroy", 2).threatensMonsters()
                        .destroysSpellTraps(ctx -> true)
                        .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField()))
                        .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.destroy(ctx.target(0)); }),
                flowers("tree_revive", 3).specialSummons()
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> plant(ctx, c) && ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));
        // Pollinosis
        add(r, 91078716L, on("activate", CARD_ACTIVATION)
                .condition(ctx -> !MrdScripts.summonToNegate(ctx).isEmpty() || MrdScripts.cardActivationBelow(ctx, true, true))
                .cost(tributePlant())
                .resolve(ctx -> {
                    if (ctx.respondingTo() != null) ctx.negateActivation(ctx.respondingTo());
                    else ctx.beingSummoned().forEach(ctx::negateSummon);
                }).threatensMonsters(MonsterThreat.NEGATED_MONSTER));
        // Bamboo Scrap
        add(r, 28062325L, on("activate", CARD_ACTIVATION).specialSummons()
                .condition(ctx -> foe(ctx).roomForMonster(-1) && foe(ctx).monsters().size() <= 3)
                .cost(tributePlant())
                .resolve(ctx -> {
                    for (int i = 0; i < 2; i++) ctx.specialSummonToken(PLANT_TOKEN, ctx.opponent(), BattlePosition.FACE_UP_DEFENSE);
                }));
        // Plant Food Chain
        add(r, 54451023L, on("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.controlledByYou()).and((ctx, c) -> plant(ctx, c))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp() && ctx.source().zone().isOnField()) ctx.equip(ctx.source(), t, 500, 0);
                }),
                on("revive", TRIGGER).optional().specialSummons()
                        .when((ctx, e) -> e instanceof DuelEvent.CardDestroyed d && d.uid() == ctx.source().uid && !d.byBattle()
                                && ctx.leftTheFieldEquipped(ctx.source()))
                        .target(Targeting.exactly(1, Filters.monsterInGraveyard().and(Filters.ownedByYou())
                                .and((ctx, c) -> plant(ctx, c) && ctx.canBeSpecialSummoned(c))))
                        .resolve(ctx -> {
                            CardInstance t = ctx.target(0);
                            if (ctx.isStillValidTarget(t) && me(ctx).freeMonsterZone() >= 0)
                                ctx.specialSummon(t, ctx.controller(), ctx.choosePosition(t));
                        }));
        // Botanical Lion
        add(r, 20546916L, on("atk", CONTINUOUS).scalingAura(Filters.self(), ctx -> 300 * mine(ctx, c -> plant(ctx, c)).size(), ctx -> 0),
                rule("loyal", RestrictionKind.CONTROL_LOCKED, Filters.self()));
        // Copy Plant
        add(r, 66457407L, on("copy", IGNITION).oncePerTurn()
                .target(Targeting.exactly(1, Filters.faceUpMonster().and(Filters.notSelf()).and((ctx, c) -> plant(ctx, c) && ctx.level(c) > 0)))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (ctx.isStillValidTarget(t) && t.isFaceUp() && ctx.source().zone() == ZoneType.MONSTER_ZONE)
                        ctx.setLevelThisTurn(ctx.source(), ctx.level(t));
                }));
    }

    private static boolean plant(EffectContext ctx, CardInstance c) { return c.data.isMonster() && ctx.race(c) == MonsterRace.PLANT; }

    /** « Tribute 1 (face-up) Plant monster » que ce joueur contrôle. */
    private static Cost tributePlant() {
        return Cost.choose("ygocraft.select.tribute",
                ctx -> mine(ctx, c -> plant(ctx, c)).stream().filter(ctx::canBeTributed).toList(), 1,
                (ctx, chosen) -> chosen.forEach(ctx::tribute));
    }

    private static List<CardInstance> girlTargets(EffectContext ctx) {
        return me(ctx).deck().stream().filter(c -> plant(ctx, c) && c.data.monster().def() <= 1000).toList();
    }

    private static List<CardInstance> seedlings(EffectContext ctx) {
        return me(ctx).hand().stream().filter(c -> plant(ctx, c) && c.data.monster().levelAtMost(2) && ctx.canBeSpecialSummoned(c)).toList();
    }

    private static void horseytailToken(EffectContext ctx) {
        if (!ctx.specialSummonToken(HORSEYTAIL_TOKEN, ctx.opponent(), BattlePosition.FACE_UP_DEFENSE)) return;
        CardInstance token = foe(ctx).monsters().stream().filter(c -> c.data.id() == HORSEYTAIL_TOKEN.id())
                .max(java.util.Comparator.comparingInt(c -> c.uid)).orElseThrow();
        ctx.whenDestroyedByBattle(token, watch -> {
            CardInstance other = watch.attacker() == token ? watch.attackTarget() : watch.attacker();
            if (other == null || !plant(watch, other)) return;
            int owner = watch.controllerWhenItLeftTheField(token);
            watch.applyOutsideChain(later -> {
                List<CardInstance> hand = later.state().player(owner).hand();
                if (!hand.isEmpty()) later.sendToGraveyard(later.select(owner, "ygocraft.select.send_to_graveyard", List.copyOf(hand), 1, 1).getFirst());
            });
        });
    }

    private static void curse(EffectContext ctx) {
        CardInstance fig = ctx.source();
        if (fig.zone() != ZoneType.GRAVEYARD) return;
        int incarnation = fig.incarnation();
        ctx.targets().stream().filter(t -> ctx.isStillValidTarget(t) && !t.isFaceUp())
                .forEach(t -> ctx.setCardCounter(t, "cursed_fig", fig.uid + 1));
        ctx.restrictUntilEndOfTurn(RestrictionKind.CARD_CANNOT_BE_ACTIVATED, (x, c) -> x.source().zone() == ZoneType.GRAVEYARD
                && x.source().incarnation() == incarnation && x.cardCounter(c, "cursed_fig") == x.source().uid + 1, Integer.MAX_VALUE);
    }

    private static boolean marked(EffectContext ctx, CardInstance c) {
        return monsterUp(c) && ctx.cardCounter(c, "black_garden") == ctx.source().uid + 1;
    }

    private static void wither(EffectContext ctx) {
        for (CardInstance m : ctx.state().monstersOnField().stream().filter(c -> marked(ctx, c)).toList()) {
            ctx.setCardCounter(m, "black_garden", 0);
            ctx.modifyStats(m, -(ctx.effectiveAtk(m) / 2), 0);
            ctx.specialSummonToken(ROSE_TOKEN, 1 - m.controller(), BattlePosition.FACE_UP_ATTACK);
        }
    }

    private static List<CardInstance> plants(EffectContext ctx) {
        return ctx.state().monstersOnField().stream().filter(c -> c.isFaceUp() && plant(ctx, c)).toList();
    }

    private static int plantAtk(EffectContext ctx) { return plants(ctx).stream().mapToInt(ctx::effectiveAtk).sum(); }

    private static void harvest(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (!ctx.source().zone().isOnField()) return;
        List<CardInstance> all = plants(ctx);
        BattlePosition position = ctx.isStillValidTarget(t) ? ctx.choosePosition(t) : null;
        ctx.destroy(ctx.source());
        ctx.destroyAll(all);
        if (position != null && all.stream().noneMatch(c -> c.zone() == ZoneType.MONSTER_ZONE)) {
            ctx.then();
            ctx.specialSummon(t, ctx.controller(), position);
        }
    }

    private static void fragrance(EffectContext ctx) {
        CardInstance t = ctx.target(0);
        if (!ctx.isStillValidTarget(t) || !ctx.destroy(t)) return;
        CardInstance drawn = me(ctx).deck().isEmpty() ? null : me(ctx).deck().getFirst();   // Deck vide : la pioche fait perdre
        ctx.then();
        ctx.draw(ctx.controller(), 1);
        ctx.andThen(next -> {
            if (drawn == null || drawn.zone() != ZoneType.HAND || !plant(next, drawn)
                    || next.chooseOption(next.controller(), "ygocraft.select.reveal_to_draw",
                    List.of("ygocraft.option.yes", "ygocraft.option.no")) != 0) return;
            next.reveal(drawn);
            next.draw(next.controller(), 1);
        });
    }

    /** Effet de L'Arbre du Monde : retire {@code n} Compteurs Fleur. */
    private static EffectDefinition.Builder flowers(String key, int n) {
        return on(key, IGNITION).condition(ctx -> ctx.source().isFaceUp())
                .cost(Cost.of(ctx -> ctx.cardCounter(ctx.source(), FLOWER) >= n,
                        ctx -> ctx.setCardCounter(ctx.source(), FLOWER, ctx.cardCounter(ctx.source(), FLOWER) - n)));
    }
}
