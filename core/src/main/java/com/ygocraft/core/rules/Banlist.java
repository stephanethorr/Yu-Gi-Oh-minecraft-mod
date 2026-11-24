package com.ygocraft.core.rules;

import java.util.Set;

/**
 * Banlist serveur. Les cartes restent possédables/obtenables ; seules la validation de deck
 * et l'entrée en duel les refusent.
 */
public record Banlist(Set<Long> forbidden, Set<Long> limited, Set<Long> semiLimited) {
    public static final Banlist NONE = new Banlist(Set.of(), Set.of(), Set.of());

    public Banlist {
        forbidden = Set.copyOf(forbidden);
        limited = Set.copyOf(limited);
        semiLimited = Set.copyOf(semiLimited);
    }

    /** Nombre max d'exemplaires autorisés (0 = interdite). */
    public int maxCopies(long cardId, int defaultMax) {
        if (forbidden.contains(cardId)) return 0;
        if (limited.contains(cardId)) return Math.min(1, defaultMax);
        if (semiLimited.contains(cardId)) return Math.min(2, defaultMax);
        return defaultMax;
    }
}
