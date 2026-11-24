package com.ygocraft.core.catalog;

import com.ygocraft.engine.card.CardRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Index des cartes ET des extensions (alimenté par les datapacks côté mod).
 * Lecture seule et thread-safe : remplacé atomiquement à chaque /reload.
 */
public interface CardCatalog extends CardRepository {
    Optional<CardSetInfo> set(String setCode);

    Collection<CardSetInfo> sets();

    /** Impressions d'une carte (une carte peut apparaître dans plusieurs extensions). */
    List<CardPrinting> printings(long cardId);

    /** Toutes les impressions d'une extension (pour les boosters). */
    List<CardPrinting> printingsInSet(String setCode);
}
