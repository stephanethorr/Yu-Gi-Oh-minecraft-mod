package com.ygocraft.core.deck;

import com.ygocraft.core.profile.PlayerProfile;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Garantit l'invariant : un deck ne contient JAMAIS plus d'exemplaires que ceux possédés.
 * Appelé après chaque échange (et à la connexion, par sécurité). Doit être appelé sous le
 * verrou du profil.
 */
public final class DeckReconciler {
    private DeckReconciler() {}

    /** Exemplaires retirés d'un deck (pour informer le joueur). */
    public record Adjustment(String deckId, String deckName, long cardId, int removed) {}

    public static List<Adjustment> reconcile(PlayerProfile profile) {
        List<Adjustment> out = new ArrayList<>();
        for (Deck deck : List.copyOf(profile.decks().values())) {
            Deck updated = deck;
            for (Map.Entry<Long, Integer> e : deck.copiesById().entrySet()) {
                int excess = e.getValue() - profile.count(e.getKey());
                if (excess > 0) {
                    updated = updated.removeCopies(e.getKey(), excess);
                    out.add(new Adjustment(deck.id(), deck.name(), e.getKey(), excess));
                }
            }
            if (updated != deck) profile.putDeck(updated);
        }
        return out;
    }
}
