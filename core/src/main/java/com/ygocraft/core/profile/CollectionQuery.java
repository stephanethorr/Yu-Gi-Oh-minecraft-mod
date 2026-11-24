package com.ygocraft.core.profile;

import com.ygocraft.core.catalog.CardCatalog;
import com.ygocraft.engine.card.CardData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Recherche paginée dans une collection (côté serveur : le client ne reçoit qu'une page à la fois,
 * même avec des milliers de cartes). Tri : monstres, puis magies, puis pièges ; puis par nom.
 */
public final class CollectionQuery {
    private CollectionQuery() {}

    public static final int PAGE_SIZE = 40;

    /** Filtre par type : "all", "monster", "spell", "trap". */
    public record Filter(String search, String kind) {
        public static final Filter ALL = new Filter("", "all");

        boolean matches(CardData c) {
            boolean kindOk = switch (kind == null ? "all" : kind) {
                case "monster" -> c.isMonster();
                case "spell" -> c.isSpell();
                case "trap" -> c.isTrap();
                default -> true;
            };
            if (!kindOk) return false;
            String q = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
            return q.isEmpty() || c.name().toLowerCase(Locale.ROOT).contains(q) || Long.toString(c.id()).equals(q);
        }
    }

    public record Entry(long cardId, int count) {}

    public record Page(int page, int pageCount, int matching, int totalCards, int uniqueCards, List<Entry> entries) {}

    public static Page query(Map<Long, Integer> collection, CardCatalog catalog, Filter filter, int page) {
        List<CardData> matching = new ArrayList<>();
        for (Map.Entry<Long, Integer> e : collection.entrySet()) {
            if (e.getValue() <= 0) continue;
            Optional<CardData> c = catalog.find(e.getKey());
            if (c.isPresent() && filter.matches(c.get())) matching.add(c.get());
        }
        matching.sort(Comparator.comparingInt((CardData c) -> c.isMonster() ? 0 : c.isSpell() ? 1 : 2)
                .thenComparing(CardData::name, String.CASE_INSENSITIVE_ORDER));
        int pageCount = Math.max(1, (matching.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int p = Math.clamp(page, 0, pageCount - 1);
        List<Entry> entries = matching.subList(p * PAGE_SIZE, Math.min(matching.size(), (p + 1) * PAGE_SIZE)).stream()
                .map(c -> new Entry(c.id(), collection.get(c.id()))).toList();
        int total = collection.values().stream().mapToInt(Integer::intValue).sum();
        return new Page(p, pageCount, matching.size(), total, collection.size(), entries);
    }
}
