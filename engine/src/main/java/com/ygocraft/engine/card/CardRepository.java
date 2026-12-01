package com.ygocraft.engine.card;

import java.util.Optional;

/**
 * Accès en lecture aux données de cartes. Le moteur ne lit jamais de fichiers : le mod
 * (ou les tests) fournissent l'implémentation (index en mémoire alimenté par les datapacks).
 */
public interface CardRepository {
    Optional<CardData> find(long id);

    /** Toutes les cartes connues (pour « déclarez un nom de carte ») ; vide si l'implémentation ne sait pas les lister. */
    default java.util.List<CardData> all() { return java.util.List.of(); }

    default CardData get(long id) {
        return find(id).orElseThrow(() -> new IllegalArgumentException("Unknown card id " + id));
    }
}
