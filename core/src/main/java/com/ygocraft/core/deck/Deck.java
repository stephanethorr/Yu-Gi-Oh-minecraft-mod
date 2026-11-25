package com.ygocraft.core.deck;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Deck immuable (les modifications produisent une nouvelle instance). */
/**
 * @param coverCardId carte de couverture choisie par le joueur (0 = aucune : une carte du deck est montrée)
 */
public record Deck(String id, String name, List<Long> main, List<Long> extra, List<Long> side, long coverCardId) {
    public Deck {
        main = List.copyOf(main);
        extra = List.copyOf(extra);
        side = List.copyOf(side);
    }

    public Deck(String id, String name, List<Long> main, List<Long> extra, List<Long> side) {
        this(id, name, main, extra, side, 0L);
    }

    public Deck withCover(long cardId) { return new Deck(id, name, main, extra, side, cardId); }

    /**
     * Couverture affichée : celle choisie si elle est encore dans le deck, sinon une carte du deck tirée de façon
     * stable (même carte à chaque affichage), sinon 0 (deck vide).
     */
    public long displayedCover() {
        if (coverCardId != 0 && copiesById().containsKey(coverCardId)) return coverCardId;
        List<Long> pool = !main.isEmpty() ? main : !extra.isEmpty() ? extra : side;
        if (pool.isEmpty()) return 0;
        return pool.get(Math.floorMod(id.hashCode(), pool.size()));
    }

    public static Deck empty(String id, String name) { return new Deck(id, name, List.of(), List.of(), List.of()); }

    /** Exemplaires de chaque carte, toutes sections confondues. */
    public Map<Long, Integer> copiesById() {
        Map<Long, Integer> m = new HashMap<>();
        for (List<Long> section : List.of(main, extra, side))
            for (long id : section) m.merge(id, 1, Integer::sum);
        return m;
    }

    public Deck withName(String newName) { return new Deck(id, newName, main, extra, side, coverCardId); }

    public Deck withSections(List<Long> main, List<Long> extra, List<Long> side) {
        return new Deck(id, name, main, extra, side, coverCardId);
    }

    /** Retire jusqu'à {@code n} exemplaires de {@code cardId} : Side d'abord, puis Extra, puis Main. */
    public Deck removeCopies(long cardId, int n) {
        List<Long> s = new ArrayList<>(side), e = new ArrayList<>(extra), m = new ArrayList<>(main);
        int left = n;
        for (List<Long> section : List.of(s, e, m)) {
            while (left > 0 && section.remove(Long.valueOf(cardId))) left--;
        }
        return new Deck(id, name, m, e, s, coverCardId);
    }
}
