package com.ygocraft.cards.sod;

import com.ygocraft.cards.mfc.MfcScripts;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectParts;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectType;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.sod.SodScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** SOD, lot D : main et pioche (mélanger la main, Greed, Mind Crush, limite de main, main révélée). */
final class SodScriptsD {
    private SodScriptsD() {}

    private static int handSize(EffectContext ctx, int p) { return ctx.state().player(p).hand().size(); }

    /** L'adversaire mélange toute sa main dans le Deck, puis pioche {@code draw} cartes (-1 : autant que remises). */
    private static void reshuffleHand(EffectContext ctx, int draw) {
        int p = ctx.opponent();
        List<CardInstance> hand = List.copyOf(ctx.state().player(p).hand());
        if (hand.isEmpty()) return;
        int returned = 0;
        for (CardInstance c : hand) {
            ctx.sendToDeckTop(c);
            if (c.zone() == ZoneType.DECK) returned++;
        }
        ctx.shuffleDeck(p);
        ctx.then();
        ctx.draw(p, draw < 0 ? returned : draw);
    }

    /** Pioches par effet de {@code p} ce tour, comptées depuis l'activation de Greed si elle a eu lieu ce tour. */
    private static int greedDraws(EffectContext ctx, int p) {
        int base = ctx.cardCounter(ctx.source(), "greed_turn") == ctx.state().turnNumber() ? ctx.cardCounter(ctx.source(), "greed" + p) : 0;
        return Math.max(0, ctx.cardsDrawnByEffectThisTurn(p) - base);
    }

    static void register(CardScriptRegistry r) {
        // Mind Wipe — Activate only if your opponent has 3 or less cards in their hand. Your opponent adds their hand to the
        // Deck and shuffles it, then draws the same number of cards they added to the Deck.
        add(r, SimpleScript.of(52817046L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> handSize(ctx, ctx.opponent()) > 0 && handSize(ctx, ctx.opponent()) <= 3)
                .drawsCards().resolve(ctx -> reshuffleHand(ctx, -1)).build()));

        // Heavy Slump — If your opponent has 8 or more cards in their hand: They shuffle their entire hand into the Deck,
        // then draw 2 cards.
        add(r, SimpleScript.of(52417194L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .condition(ctx -> handSize(ctx, ctx.opponent()) >= 8)
                .drawsCards().resolve(ctx -> reshuffleHand(ctx, 2)).build()));

        // Greed — Each time a player draws cards because of a card effect, they take 500 damage during the End Phase for
        // each card drawn by the card effect.
        add(r, new SimpleScript(89405199L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).resolve(ctx -> {
                    ctx.setCardCounter(ctx.source(), "greed_turn", ctx.state().turnNumber());
                    for (int p = 0; p < 2; p++) ctx.setCardCounter(ctx.source(), "greed" + p, ctx.cardsDrawnByEffectThisTurn(p));
                }).build(),
                EffectDefinition.builder("greed", EffectType.TRIGGER).inflictsDamage(EffectParts.DamageThreat.BOTH)
                        .when((ctx, e) -> e instanceof DuelEvent.PhaseChanged ph && ph.phase() == Phase.END && ctx.source().zone().isOnField() && ctx.source().isFaceUp()
                                && greedDraws(ctx, 0) + greedDraws(ctx, 1) > 0)
                        .resolve(ctx -> {
                            int turnPlayer = ctx.state().turnPlayer();
                            for (int p : new int[]{turnPlayer, 1 - turnPlayer}) ctx.inflictDamage(p, 500 * greedDraws(ctx, p));
                        }).build())));

        // Mind Crush — Declare 1 card name; if that card is in your opponent's hand, they must discard all copies of it,
        // otherwise you discard 1 random card.
        add(r, SimpleScript.of(15800838L, EffectDefinition.builder("activate", CARD_ACTIVATION).makesDiscard()
                .condition(ctx -> handSize(ctx, ctx.opponent()) > 0 && !ctx.allCardNames().isEmpty())
                .cost(MfcScripts.declareName(EffectParts.Cost.NONE))
                .resolve(ctx -> {
                    String name = ctx.allCardNames().get(ctx.costValue()).name();
                    List<CardInstance> copies = ctx.state().player(ctx.opponent()).hand().stream()
                            .filter(c -> c.data.name().equals(name)).toList();
                    if (copies.isEmpty()) ctx.discardRandom(ctx.controller(), 1);
                    else copies.forEach(ctx::discard);
                }).build()));

        // Enervating Mist — Your opponent's hand size limit becomes 5.
        add(r, new SimpleScript(26022485L, List.of(
                EffectDefinition.builder("activate", CARD_ACTIVATION).build(),
                EffectDefinition.builder("mist", EffectType.CONTINUOUS).restriction(RestrictionKind.OPPONENT_HAND_LIMIT_FIVE, (ctx, c) -> false).build())));

        // Mind on Air — Your opponent must play with their hand revealed.
        add(r, SimpleScript.of(66690411L, EffectDefinition.builder("air", EffectType.CONTINUOUS)
                .restriction(RestrictionKind.HANDS_REVEALED, (ctx, c) -> c.controller() == ctx.opponent()).build()));
    }
}
