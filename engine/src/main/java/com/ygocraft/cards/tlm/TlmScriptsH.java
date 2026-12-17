package com.ygocraft.cards.tlm;

import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.SimpleScript;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

import static com.ygocraft.cards.tlm.TlmScripts.add;
import static com.ygocraft.engine.effect.EffectType.CARD_ACTIVATION;

/** TLM, lot H : pioche adverse surveillée (Grave Lure, Pikeru's Second Sight), sur {@code ctx.watchDraws}. */
final class TlmScriptsH {
    private TlmScriptsH() {}

    static void register(CardScriptRegistry r) {
        // Grave Lure — Turn the top card of your opponent's Deck face-up, then your opponent shuffles their Deck. When your
        // opponent draws the face-up card, immediately send it to the Graveyard.
        // shortcut: la carte est montrée puis mélangée (pas gardée face recto dans le Deck) : sa place n'est plus visible.
        add(r, SimpleScript.of(57270476L, EffectDefinition.builder("activate", CARD_ACTIVATION).makesDiscard()
                .condition(ctx -> !ctx.state().player(ctx.opponent()).deck().isEmpty())
                .resolve(ctx -> {
                    int foe = ctx.opponent();
                    List<CardInstance> deck = ctx.state().player(foe).deck();
                    if (deck.isEmpty()) return;
                    int lure = deck.getFirst().uid;
                    ctx.reveal(deck.getFirst());
                    ctx.shuffleDeck(foe);
                    ctx.watchDraws(foe, Integer.MAX_VALUE, (c2, drawn) -> {
                        if (drawn.uid == lure && drawn.zone() == ZoneType.HAND) c2.sendToGraveyard(drawn);
                    });
                }).build()));

        // Pikeru's Second Sight — Until your opponent's second End Phase, your opponent shows you all cards that they draw
        // before adding them to their hand.
        add(r, SimpleScript.of(58015506L, EffectDefinition.builder("activate", CARD_ACTIVATION)
                .resolve(ctx -> {
                    int foe = ctx.opponent(), t = ctx.state().turnNumber();
                    ctx.watchDraws(foe, ctx.state().turnPlayer() == foe ? t + 2 : t + 3, (c2, drawn) -> c2.reveal(drawn));
                }).build()));
    }
}
