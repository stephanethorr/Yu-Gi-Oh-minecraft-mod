package com.ygocraft.cards.rds;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.SummonType;

import java.util.List;

import static com.ygocraft.cards.rds.RdsScripts.add;
import static com.ygocraft.cards.sod.SodScriptsA.faceUp;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** RDS, lot D : main, pioche et Deck (Dekoichi, Fruits of Kozaky's Studies, Thestalos, Lighten the Load, Roc, Mind Haxorz). */
final class RdsScriptsD {
    private RdsScriptsD() {}

    private static List<CardInstance> highLevelInHand(EffectContext ctx) {
        return ctx.state().player(ctx.controller()).hand().stream().filter(c -> c.data.isMonster() && ctx.level(c) >= 7).toList();
    }

    static void register(CardScriptRegistry r) {
        // Dekoichi the Battlechanted Locomotive — FLIP: Draw 1 card, then draw 1 additional card for each face-up "Bokoichi the
        // Freightening Car" you control.
        add(r, SimpleScript.of(87621407L, EffectDefinition.builder("flip", EffectType.FLIP).drawsCards()
                .resolve(ctx -> ctx.draw(ctx.controller(), 1 + (int) ctx.state().player(ctx.controller()).monsters().stream()
                        .filter(m -> faceUp(m) && m.data.name().equals("Bokoichi the Freightening Car")).count())).build()));

        // Fruits of Kozaky's Studies — Look at the top 3 cards of your Deck and return those cards to the top of the Deck in any
        // order. (Modèle : Spellbook Organization.)
        add(r, SimpleScript.of(49998907L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> ctx.state().player(ctx.controller()).deck().size() >= 3)
                .resolve(ctx -> {
                    List<CardInstance> deck = ctx.state().player(ctx.controller()).deck();
                    if (deck.size() < 3) return;
                    ctx.reorderDeckTop(ctx.controller(), ctx.selectRevealed("ygocraft.select.big_eye", deck.subList(0, 3), 3, 3));
                }).build()));

        // Thestalos the Firestorm Monarch — If this card is Tribute Summoned: Discard 1 random card from your opponent's hand,
        // then, if it was a Monster Card, inflict damage to your opponent equal to its original Level x 100.
        add(r, SimpleScript.of(26205777L, EffectDefinition.builder("discard", EffectType.TRIGGER).makesDiscard()
                .inflictsDamage(EffectParts.DamageThreat.OPPONENT)
                .when((ctx, e) -> e instanceof DuelEvent.Summoned s && s.uid() == ctx.source().uid && s.type() == SummonType.TRIBUTE)
                .resolve(ctx -> {
                    List<CardInstance> hand = ctx.state().player(ctx.opponent()).hand();
                    if (hand.isEmpty()) return;
                    CardInstance c = hand.get(ctx.randomIndex(hand.size()));
                    ctx.discard(c);
                    if (c.data.isMonster()) ctx.inflictDamage(ctx.opponent(), c.data.monster().level() * 100);
                }).build()));

        // Lighten the Load — Once per turn, you can add 1 Level 7 or higher monster from your hand to your Deck and shuffle it,
        // then draw 1 card.
        add(r, new SimpleScript(37231841L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("lighten", EffectType.IGNITION).oncePerTurn().drawsCards()
                        .condition(ctx -> !highLevelInHand(ctx).isEmpty())
                        .resolve(ctx -> {
                            List<CardInstance> options = highLevelInHand(ctx);
                            if (options.isEmpty()) return;
                            CardInstance c = ctx.select("ygocraft.select.shuffle_into_deck", options, 1, 1).getFirst();
                            ctx.sendToDeckTop(c);
                            ctx.shuffleDeck(ctx.controller());
                            ctx.then();
                            ctx.draw(ctx.controller(), 1);
                        }).build())));

        // Roc from the Valley of Haze — When this card is sent directly from your hand to the Graveyard, add this card to the
        // Deck and shuffle it.
        add(r, SimpleScript.of(28143906L, EffectDefinition.builder("return", EffectType.TRIGGER)
                .when((ctx, e) -> e instanceof DuelEvent.CardMoved m && m.uid() == ctx.source().uid && m.from() == ZoneType.HAND
                        && m.to() == ZoneType.GRAVEYARD && ctx.source().zone() == ZoneType.GRAVEYARD)
                .resolve(ctx -> {
                    if (ctx.source().zone() != ZoneType.GRAVEYARD) return;
                    ctx.sendToDeckTop(ctx.source());
                    ctx.shuffleDeck(ctx.source().owner);
                }).build()));

        // Mind Haxorz — Pay 500 Life Points. Look at your opponent's hand and all Set cards on their side of the field.
        // (Ce sont les cartes de l'adversaire : les lui montrer aussi ne révèle rien.)
        add(r, SimpleScript.of(75392615L, EffectDefinition.builder("activate", CARD_ACTIVATION).cost(EffectParts.Cost.payLp(500))
                .resolve(ctx -> {
                    var p = ctx.state().player(ctx.opponent());
                    p.hand().forEach(ctx::reveal);
                    ctx.state().allCards().stream().filter(c -> c.controller() == ctx.opponent() && c.zone().isOnField() && !c.isFaceUp())
                            .forEach(ctx::reveal);
                }).build()));
    }
}
