package com.ygocraft.engine.card;

import java.util.Optional;

/**
 * Accès en lecture aux données de cartes. Le moteur ne lit jamais de fichiers : le mod
 * (ou les tests) fournissent l'implémentation (index en mémoire alimenté par les datapacks).
 */
public interface CardRepository {
    Optional<CardData> find(long id);

    default CardData get(long id) {
        return find(id).orElseThrow(() -> new IllegalArgumentException("Unknown card id " + id));
    }
}
