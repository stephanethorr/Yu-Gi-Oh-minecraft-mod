package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;

import java.util.ArrayList;
import java.util.List;

/** Duels au hasard avec des decks tirés des cartes données. */
final class LotCFuzz {
    private LotCFuzz() {}

    static void run(int duels, int seed, String[] cards, String... extra) {
        FocusFuzzTest.run(duels, seed, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new DuelDeck(ids, java.util.Arrays.stream(extra).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
