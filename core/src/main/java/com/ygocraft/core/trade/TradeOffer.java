package com.ygocraft.core.trade;

import java.util.Map;

/** Ce qu'un joueur donne dans un échange : cartes (ID → exemplaires) + monnaie. */
public record TradeOffer(Map<Long, Integer> cards, long currency) {
    public static final TradeOffer NOTHING = new TradeOffer(Map.of(), 0);

    public TradeOffer {
        cards = Map.copyOf(cards);
        if (currency < 0) throw new IllegalArgumentException("negative currency");
        for (int n : cards.values()) if (n <= 0) throw new IllegalArgumentException("non-positive count");
    }

    public boolean isEmpty() { return cards.isEmpty() && currency == 0; }
}
