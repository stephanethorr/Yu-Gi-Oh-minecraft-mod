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

    /**
     * Statut affiché à côté de la carte (icône du Classeur, comme dans le vrai jeu) : 0 = interdite, 1 = limitée,
     * 2 = semi-limitée, -1 = absente de la liste.
     */
    public int listedLimit(long cardId) {
        if (forbidden.contains(cardId)) return 0;
        if (limited.contains(cardId)) return 1;
        if (semiLimited.contains(cardId)) return 2;
        return -1;
    }

    public boolean isEmpty() { return forbidden.isEmpty() && limited.isEmpty() && semiLimited.isEmpty(); }

    /** Les deux listes réunies ; pour une carte présente dans les deux, le statut le plus strict l'emporte. */
    public Banlist merge(Banlist other) {
        Set<Long> f = new java.util.HashSet<>(forbidden); f.addAll(other.forbidden);
        Set<Long> l = new java.util.HashSet<>(limited); l.addAll(other.limited); l.removeAll(f);
        Set<Long> s = new java.util.HashSet<>(semiLimited); s.addAll(other.semiLimited); s.removeAll(f); s.removeAll(l);
        return new Banlist(f, l, s);
    }
}
