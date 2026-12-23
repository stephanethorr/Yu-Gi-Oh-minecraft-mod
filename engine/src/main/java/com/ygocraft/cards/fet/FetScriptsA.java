package com.ygocraft.cards.fet;

import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.MonsterThreat;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.Targeting;
import com.ygocraft.engine.effect.Filters;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static com.ygocraft.cards.fet.FetScripts.add;
import static com.ygocraft.cards.rds.RdsScriptsB.DISCARD_1;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** FET, lot A : Magies / Pièges ponctuels (défausse en coût, dommages, verrous du tour, retour au Deck). */
final class FetScriptsA {
    private FetScriptsA() {}

    private static final Set<Attribute> BURST = EnumSet.of(Attribute.WIND, Attribute.WATER, Attribute.FIRE, Attribute.EARTH);

    static boolean faceUpBeast(EffectContext ctx, CardInstance c) {
        return c.zone() == ZoneType.MONSTER_ZONE && c.isFaceUp() && ctx.race(c) == MonsterRace.BEAST;
    }

    static List<CardInstance> fieldOf(EffectContext ctx, int p) {
        return ctx.state().allCards().stream().filter(c -> c.controller() == p && c.zone().isOnField()).toList();
    }

    private static List<CardInstance> handBeastsOfLevel(EffectContext ctx, int level) {
        return ctx.state().player(ctx.controller()).hand().stream()
                .filter(c -> c.data.isMonster() && ctx.race(c) == MonsterRace.BEAST && ctx.level(c) == level && ctx.canBeSpecialSummoned(c)).toList();
    }

    static void register(CardScriptRegistry r) {
        // Lightning Vortex — Discard 1 card; destroy all face-up monsters your opponent controls.
        add(r, SimpleScript.of(69162969L, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(DISCARD_1)
                .condition(ctx -> ctx.state().player(ctx.opponent()).monsters().stream().anyMatch(CardInstance::isFaceUp))
                .threatensMonsters(MonsterThreat.ANY_MONSTER)
                .resolve(ctx -> ctx.state().player(ctx.opponent()).monsters().stream().filter(CardInstance::isFaceUp).toList()
                        .forEach(ctx::destroy)).build()));

        // Meteor of Destruction — If your opponent's Life Points are higher than 3000: Inflict 1000 damage to your opponent.
        add(r, SimpleScript.of(33767325L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.opponent()).lifePoints() > 3000)
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 1000)).build()));

        // A Feather of the Phoenix — Discard 1 card, then target 1 card in your GY; return that target to the top of your Deck.
        // (cible choisie après le coût : la carte défaussée peut être ciblée, comme dans EDOPro)
        add(r, SimpleScript.of(49140998L, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(DISCARD_1)
                .target(Targeting.exactly(1, Filters.cardInGraveyard().and(Filters.ownedByYou())).chosenAfterCost())
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToDeckTop(ctx.target(0)); }).build()));

        // Phoenix Wing Wind Blast — Discard 1 card, then target 1 card your opponent controls; place that target on the top of the Deck.
        add(r, SimpleScript.of(63356631L, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(DISCARD_1)
                .target(Targeting.exactly(1, (ctx, c) -> c.zone().isOnField() && c.controller() == ctx.opponent()))
                .resolve(ctx -> { if (ctx.isStillValidTarget(ctx.target(0))) ctx.sendToDeckTop(ctx.target(0)); }).build()));

        // Threatening Roar — Your opponent cannot declare an attack this turn.
        add(r, SimpleScript.of(36361633L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CANNOT_ATTACK, Filters.controlledByOpponent())).build()));

        // D.D. Dynamite — Inflict 300 damage to your opponent for each of their removed from play cards.
        add(r, SimpleScript.of(8628798L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> !ctx.state().player(ctx.opponent()).banished().isEmpty())
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .resolve(ctx -> ctx.inflictDamage(ctx.opponent(), 300 * ctx.state().player(ctx.opponent()).banished().size())).build()));

        // Assault on GHQ — Target 1 monster you control; destroy it, then send 2 cards from the top of your opponent's Deck to the GY.
        add(r, SimpleScript.of(62633180L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .target(Targeting.exactly(1, Filters.monsterOnField().and(Filters.controlledByYou())))
                .threatensMonsters(MonsterThreat.TARGETED_MONSTER)
                .resolve(ctx -> {
                    if (!ctx.isStillValidTarget(ctx.target(0)) || !ctx.destroy(ctx.target(0))) return;
                    ctx.then();
                    ctx.sendTopOfDeckToGraveyard(ctx.opponent(), 2);
                }).build()));

        // Elemental Burst — Tribute 1 each of WIND, WATER, FIRE, and EARTH monsters to activate this card. Destroy all cards on
        // your opponent's side of the field.
        add(r, SimpleScript.of(61411502L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .cost(EffectParts.Cost.chooseSet("ygocraft.select.tribute",
                        ctx -> ctx.state().player(ctx.controller()).monsters().stream().filter(c -> BURST.contains(ctx.attribute(c))).toList(), 4,
                        ctx -> BURST.stream().allMatch(a -> ctx.state().player(ctx.controller()).monsters().stream()
                                .anyMatch(c -> ctx.hasAttribute(c, a) && ctx.canBeTributed(c))),
                        (ctx, chosen) -> chosen.stream().map(ctx::attribute).distinct().count() == 4,
                        (ctx, chosen) -> chosen.forEach(ctx::tribute)))
                .threatensMonsters(MonsterThreat.ANY_MONSTER).threatensTraps((ctx, p) -> p == ctx.opponent())
                .destroysSpellTraps(ctx -> !ctx.state().player(ctx.opponent()).spellTraps().isEmpty())
                .resolve(ctx -> fieldOf(ctx, ctx.opponent()).forEach(ctx::destroy)).build()));

        // Forced Ceasefire — Discard 1 card from your hand. No Trap Cards can be activated until the end of this turn.
        add(r, SimpleScript.of(97806240L, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(DISCARD_1)
                .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED, (c2, c) -> c.data.isTrap())).build()));

        // Good Goblin Housekeeping — Draw cards equal to the number of "Good Goblin Housekeeping" cards in your Graveyard +1,
        // then select 1 card from your hand and return it to the bottom of your Deck.
        add(r, SimpleScript.of(9744376L, EffectDefinition.builder("activate", CARD_ACTIVATION).drawsCards()
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().size() >= goblins(ctx) + 1)
                .resolve(ctx -> {
                    ctx.draw(ctx.controller(), goblins(ctx) + 1);
                    ctx.andThen(c2 -> {
                        List<CardInstance> hand = List.copyOf(c2.state().player(c2.controller()).hand());
                        if (!hand.isEmpty()) c2.sendToDeckBottom(c2.select("ygocraft.select.to_deck_bottom", hand, 1, 1).getFirst());
                    });
                }).build()));

        // The Big March of Animals — Until the end of this turn, all face-up Beast-Type monsters on your side of the field gain
        // 200 ATK for each Beast-Type monster on your side of the field.
        add(r, SimpleScript.of(1689516L, EffectDefinition.builder("activate", CARD_ACTIVATION).allowedInDamageStep()
                .condition(ctx -> !beasts(ctx).isEmpty())
                .resolve(ctx -> {
                    List<CardInstance> beasts = beasts(ctx);
                    beasts.forEach(c -> ctx.modifyStatsUntil(c, 200 * beasts.size(), 0, EffectContext.Until.END_OF_TURN));
                }).build()));

        // Penalty Game! — When your opponent has 4 cards in their hand: Activate 1 of these effects.
        // ● Your opponent cannot draw during their next Draw Phase. ● Your opponent cannot activate Spell/Trap Cards this turn.
        add(r, new SimpleScript(967928L, List.of(
                EffectDefinition.builder("pgame#nodraw", CARD_ACTIVATION).condition(FetScriptsA::fourInOpponentHand)
                        .resolve(ctx -> ctx.beforeNextDraw(ctx.opponent(), EffectContext::skipNormalDraw)).build(),
                EffectDefinition.builder("pgame#nospell", CARD_ACTIVATION).condition(FetScriptsA::fourInOpponentHand)
                        .resolve(ctx -> ctx.restrictThisTurn(RestrictionKind.CANNOT_BE_ACTIVATED,
                                (c2, c) -> c.controller() == c2.opponent() && (c.data.isSpell() || c.data.isTrap()))).build())));

        // Beast Soul Swap — Target 1 Beast-Type monster you control; return it to the hand, and if you do, Special Summon 1
        // Beast-Type monster from your hand with the same Level as the monster that was returned to the hand.
        add(r, SimpleScript.of(35149085L, EffectDefinition.builder("activate", CARD_ACTIVATION).specialSummons()
                .target(Targeting.exactly(1, (ctx, c) -> faceUpBeast(ctx, c) && c.controller() == ctx.controller()
                        && (!handBeastsOfLevel(ctx, ctx.level(c)).isEmpty() || ctx.canBeSpecialSummoned(c))))
                .resolve(ctx -> {
                    CardInstance t = ctx.target(0);
                    if (!ctx.isStillValidTarget(t)) return;
                    int level = ctx.level(t);
                    ctx.returnToHand(t);
                    if (ctx.state().card(t.uid).zone() != ZoneType.HAND) return;
                    ctx.andThen(c2 -> {
                        List<CardInstance> options = handBeastsOfLevel(c2, level);
                        if (options.isEmpty() || c2.state().player(c2.controller()).freeMonsterZone() < 0) return;
                        CardInstance m = c2.select("ygocraft.select.special_summon", options, 1, 1).getFirst();
                        c2.specialSummon(m, c2.controller(), c2.choosePosition(m));
                    });
                }).build()));
    }

    private static boolean fourInOpponentHand(EffectContext ctx) { return ctx.state().player(ctx.opponent()).hand().size() == 4; }

    private static int goblins(EffectContext ctx) {
        return (int) ctx.state().player(ctx.controller()).graveyard().stream().filter(c -> Filters.hasName(c, "Good Goblin Housekeeping")).count();
    }

    private static List<CardInstance> beasts(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).monsters().stream().filter(c -> faceUpBeast(ctx, c)).toList();
    }
}
