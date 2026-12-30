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

    /** Chaque carte une seule fois, même imprimée dans plusieurs extensions (ordre stable : par ID). */
    @Override default List<com.ygocraft.engine.card.CardData> all() {
        return sets().stream().flatMap(s -> printingsInSet(s.code()).stream()).map(CardPrinting::cardId).distinct().sorted()
                .map(this::find).flatMap(Optional::stream).filter(c -> c.art() == c.id()).toList();
    }

    /** Carte d'origine d'une version (illustration alternative) : limites de deck et banlist se comptent sur elle. */
    default long ruleId(long cardId) { return find(cardId).map(com.ygocraft.engine.card.CardData::id).orElse(cardId); }

    /** « (This card's name is always treated as "X".) » → X, sinon null. */
    static String treatedName(String englishText) {
        var m = java.util.regex.Pattern.compile("name is always treated as \"([^\"]+)\"").matcher(englishText);
        return m.find() ? m.group(1) : null;
    }

    /** Nom sous lequel la carte compte pour les limites de deck (le même qu'en duel : Harpie Lady 1 = « Harpie Lady »). */
    static String limitName(com.ygocraft.engine.card.CardData c) {
        String treated = treatedName(c.text());
        return treated != null ? treated : c.name();
    }

    /** Limite de la banlist par NOM (0 à 2) : une carte listée limite toutes celles qui portent son nom. */
    default java.util.Map<String, Integer> nameLimits(com.ygocraft.core.rules.Banlist banlist) {
        java.util.Map<String, Integer> out = new java.util.HashMap<>();
        for (var ids : List.of(banlist.forbidden(), banlist.limited(), banlist.semiLimited()))
            for (long id : ids) find(id).ifPresent(c -> out.merge(limitName(c), banlist.maxCopies(id, 3), Math::min));
        return out;
    }

    /** Noms de la carte dans toutes les langues connues (recherche du Classeur) ; par défaut le nom anglais. */
    /** Textes de la carte dans toutes les langues connues, pour la recherche. */
    default List<String> texts(long cardId) { return List.of(); }

    default List<String> names(long cardId) { return find(cardId).map(c -> List.of(c.name())).orElse(List.of()); }
}
