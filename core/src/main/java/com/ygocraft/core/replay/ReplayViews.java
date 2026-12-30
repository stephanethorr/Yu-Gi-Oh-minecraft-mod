package com.ygocraft.core.replay;

import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Relecture d'un duel TERMINÉ : le joueur peut voir les deux mains et les deux Extra Decks (choix du propriétaire).
 * Tout vient de {@code viewFor} de chaque camp ; les cartes posées face verso et les Decks restent cachés.
 */
public final class ReplayViews {
    private ReplayViews() {}

    /** La vue {@code mine}, complétée par la main et l'Extra Deck que l'adversaire voit ({@code theirs}). */
    public static DuelView reveal(DuelView mine, DuelView theirs) {
        int opp = theirs.viewer();
        Map<Integer, CardView> own = theirs.cards().stream().filter(c -> c.controller() == opp && c.sequence() != CardView.PARTNER_HAND
                && (c.zone() == ZoneType.HAND || c.zone() == ZoneType.EXTRA_DECK)).collect(Collectors.toMap(CardView::uid, c -> c));
        List<CardView> cards = new ArrayList<>();
        for (CardView c : mine.cards()) {
            CardView known = own.remove(c.uid());
            cards.add(known != null ? known : c);
        }
        own.values().stream().filter(c -> c.zone() == ZoneType.EXTRA_DECK)
                .sorted(java.util.Comparator.comparingInt(CardView::uid)).forEach(cards::add);
        return with(mine, cards);
    }

    /** Retourne (dos visible) la main d'un joueur ou des deux ; {@code me} = le camp du joueur. */
    public static DuelView hide(DuelView view, int me, boolean showMine, boolean showTheirs) {
        if (showMine && showTheirs) return view;
        return with(view, view.cards().stream().map(c -> c.zone() == ZoneType.HAND && !(c.controller() == me ? showMine : showTheirs)
                ? new CardView(c.uid(), CardView.HIDDEN, c.controller(), c.zone(), c.sequence(), c.position(), c.faceUp(), 0, 0)
                : c).toList());
    }

    private static DuelView with(DuelView v, List<CardView> cards) {
        return new DuelView(v.viewer(), v.turnNumber(), v.turnPlayer(), v.phase(), v.lifePoints(), v.handSizes(), v.deckSizes(),
                v.extraSizes(), cards, v.chain(), v.markers(), v.activeSeats(), v.partnerHandSizes());
    }
}
