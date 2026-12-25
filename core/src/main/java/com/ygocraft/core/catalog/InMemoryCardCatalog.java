package com.ygocraft.core.catalog;

import com.ygocraft.engine.card.CardData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Implémentation immuable construite par le chargeur de datapacks (ou les tests).
 * ~10 000 cartes ≈ quelques Mo : tout tient en mémoire côté serveur ; les textes ne sont
 * parsés (PSCT) qu'à la demande.
 */
public final class InMemoryCardCatalog implements CardCatalog {
    private final Map<Long, CardData> cards;
    private final Map<String, CardSetInfo> sets;
    private final Map<Long, List<CardPrinting>> printingsByCard;
    private final Map<String, List<CardPrinting>> printingsBySet;
    private final Map<Long, List<String>> names;
    private final Map<Long, List<String>> texts;

    private InMemoryCardCatalog(Builder b) {
        this.cards = Map.copyOf(b.cards);
        // ordre stable (date de sortie, puis code) : Map.copyOf change d'ordre à chaque lancement de la JVM, ce qui
        // rendait les decks aléatoires (TestDecks) différents d'une exécution à l'autre pour une même graine
        Map<String, CardSetInfo> ordered = new java.util.LinkedHashMap<>();
        b.sets.values().stream().sorted(java.util.Comparator.comparing(CardSetInfo::releaseDate,
                        java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())).thenComparing(CardSetInfo::code))
                .forEach(si -> ordered.put(si.code(), si));
        this.sets = java.util.Collections.unmodifiableMap(ordered);
        Map<Long, List<CardPrinting>> byCard = new HashMap<>();
        Map<String, List<CardPrinting>> bySet = new HashMap<>();
        for (CardPrinting p : b.printings) {
            byCard.computeIfAbsent(p.cardId(), k -> new ArrayList<>()).add(p);
            bySet.computeIfAbsent(p.setCode(), k -> new ArrayList<>()).add(p);
        }
        byCard.replaceAll((k, v) -> List.copyOf(v));
        bySet.replaceAll((k, v) -> List.copyOf(v));
        this.printingsByCard = Map.copyOf(byCard);
        this.printingsBySet = Map.copyOf(bySet);
        this.names = Map.copyOf(b.names);
        this.texts = Map.copyOf(b.texts);
    }

    private volatile List<CardData> all;

    /** Calculé une seule fois (le catalogue est immuable) : des effets « déclarez un nom » le lisent à chaque résolution. */
    @Override public List<CardData> all() {
        List<CardData> a = all;
        if (a == null) all = a = CardCatalog.super.all();
        return a;
    }

    @Override public Optional<CardData> find(long id) { return Optional.ofNullable(cards.get(id)); }
    @Override public Optional<CardSetInfo> set(String code) { return Optional.ofNullable(sets.get(code)); }
    @Override public Collection<CardSetInfo> sets() { return sets.values(); }
    @Override public List<CardPrinting> printings(long id) { return printingsByCard.getOrDefault(id, List.of()); }
    @Override public List<CardPrinting> printingsInSet(String code) { return printingsBySet.getOrDefault(code, List.of()); }
    @Override public List<String> names(long id) {
        List<String> n = names.get(id);
        return n != null && !n.isEmpty() ? n : CardCatalog.super.names(id);
    }

    @Override public List<String> texts(long id) { return texts.getOrDefault(id, List.of()); }

    public int size() { return cards.size(); }

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private final Map<Long, CardData> cards = new HashMap<>();
        private final Map<String, CardSetInfo> sets = new HashMap<>();
        private final List<CardPrinting> printings = new ArrayList<>();
        private final Map<Long, List<String>> names = new HashMap<>();
        private final Map<Long, List<String>> texts = new HashMap<>();

        /** Conflit d'ID = erreur explicite (deux datapacks définissent la même carte différemment). */
        public Builder card(CardData data) {
            CardData prev = cards.putIfAbsent(data.art(), data);
            if (prev != null && !prev.equals(data))
                throw new IllegalStateException("Card id conflict: " + data.art() + " (" + prev.name() + " / " + data.name() + ")");
            return this;
        }

        public Builder set(CardSetInfo set) {
            if (sets.putIfAbsent(set.code(), set) != null) throw new IllegalStateException("Duplicate set " + set.code());
            return this;
        }

        public Builder printing(CardPrinting p) { printings.add(p); return this; }

        /** Noms de la carte dans toutes les langues (en, fr…), pour la recherche. */
        public Builder names(long cardId, List<String> all) { names.put(cardId, List.copyOf(all)); return this; }

        public Builder texts(long cardId, List<String> all) { texts.put(cardId, List.copyOf(all)); return this; }

        public InMemoryCardCatalog build() { return new InMemoryCardCatalog(this); }
    }
}
