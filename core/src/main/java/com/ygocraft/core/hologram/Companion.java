package com.ygocraft.core.hologram;

import com.ygocraft.core.deck.Deck;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.CardRepository;

import java.util.Comparator;
import java.util.stream.Stream;

/** Monstre compagnon d'un deck : sa couverture choisie si c'est un monstre, sinon son monstre le plus fort. */
public final class Companion {
    private Companion() {}

    /** @return l'identifiant d'illustration à afficher, ou 0 (pas de deck, ou aucun monstre dans Main et Extra). */
    public static long of(Deck deck, CardRepository cards) {
        if (deck == null) return 0;
        long cover = deck.coverCardId();
        if (cover != 0 && deck.copiesById().containsKey(cover)) {
            var chosen = cards.find(cover).filter(CardData::isMonster);
            if (chosen.isPresent()) return chosen.get().art();
        }
        return Stream.concat(deck.main().stream(), deck.extra().stream())
                .flatMap(id -> cards.find(id).stream()).filter(CardData::isMonster)
                .max(Comparator.<CardData>comparingInt(c -> c.monster().atk())
                        .thenComparingInt(c -> c.monster().level()).thenComparingLong(CardData::id))
                .map(CardData::art).orElse(0L);
    }
}
