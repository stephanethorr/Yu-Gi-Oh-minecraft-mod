package com.ygocraft.core.profile;

import com.ygocraft.core.catalog.CardCatalog;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.CardKind;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.SpellType;
import com.ygocraft.engine.card.TrapType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Recherche paginée dans une collection (côté serveur : le client ne reçoit qu'une page à la fois,
 * même avec des milliers de cartes).
 *
 * <p>Filtres cumulables : un critère vide n'impose rien ; <b>OU</b> entre les valeurs d'un même critère
 * (ex. Niv. 3 ou 4), <b>ET</b> entre critères différents (ex. TÉNÈBRES <i>et</i> Dragon). Les critères de
 * monstre (attribut, niveau, type) excluent donc les Magies/Pièges, et le critère de sous-type Magie/Piège
 * exclut les monstres.
 *
 * <p>Tri : par {@link SortKey}, croissant ou décroissant, puis par nom. Pour NIVEAU/ATK/DEF, les cartes sans
 * cette valeur (Magies/Pièges) restent toujours à la fin, quel que soit le sens.
 */
public final class CollectionQuery {
    private CollectionQuery() {}

    public static final int PAGE_SIZE = 40;
    public static final int MAX_SEARCH = 64;
    public static final int MAX_LEVEL = 13;

    public enum SortKey { TYPE, NAME, LEVEL, ATK, DEF, COUNT }

    /**
     * Critères de filtre et de tri. Ensembles vides = aucun filtre sur ce critère.
     * {@code spellTypes}/{@code trapTypes} forment ensemble le critère « sous-type de Magie/Piège ».
     */
    public record Filter(String search, Set<CardKind> kinds, Set<Attribute> attributes, Set<Integer> levels,
                         Set<MonsterRace> races, Set<SpellType> spellTypes, Set<TrapType> trapTypes,
                         SortKey sort, boolean descending) {
        public static final Filter ALL = new Filter("", Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), SortKey.TYPE, false);

        public Filter {
            search = search == null ? "" : search.substring(0, Math.min(MAX_SEARCH, search.length()));
            kinds = copy(kinds, CardKind.class);
            attributes = copy(attributes, Attribute.class);
            races = copy(races, MonsterRace.class);
            spellTypes = copy(spellTypes, SpellType.class);
            trapTypes = copy(trapTypes, TrapType.class);
            TreeSet<Integer> lv = new TreeSet<>();
            if (levels != null) for (Integer l : levels) if (l != null && l >= 0 && l <= MAX_LEVEL) lv.add(l);
            levels = Set.copyOf(lv);
            sort = sort == null ? SortKey.TYPE : sort;
        }

        private static <E extends Enum<E>> Set<E> copy(Set<E> s, Class<E> type) {
            return s == null || s.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(s));
        }

        /** Raccourci : seulement une recherche texte et un type de carte ("all", "monster", "spell", "trap"). */
        public static Filter of(String search, String kind) {
            Set<CardKind> k = switch (kind == null ? "all" : kind) {
                case "monster" -> Set.of(CardKind.MONSTER);
                case "spell" -> Set.of(CardKind.SPELL);
                case "trap" -> Set.of(CardKind.TRAP);
                default -> Set.of();
            };
            return ALL.withSearch(search).withKinds(k);
        }

        public Filter withSearch(String s) { return new Filter(s, kinds, attributes, levels, races, spellTypes, trapTypes, sort, descending); }
        public Filter withKinds(Set<CardKind> k) { return new Filter(search, k, attributes, levels, races, spellTypes, trapTypes, sort, descending); }
        public Filter withAttributes(Set<Attribute> a) { return new Filter(search, kinds, a, levels, races, spellTypes, trapTypes, sort, descending); }
        public Filter withLevels(Set<Integer> l) { return new Filter(search, kinds, attributes, l, races, spellTypes, trapTypes, sort, descending); }
        public Filter withRaces(Set<MonsterRace> r) { return new Filter(search, kinds, attributes, levels, r, spellTypes, trapTypes, sort, descending); }
        public Filter withSpellTypes(Set<SpellType> s) { return new Filter(search, kinds, attributes, levels, races, s, trapTypes, sort, descending); }
        public Filter withTrapTypes(Set<TrapType> t) { return new Filter(search, kinds, attributes, levels, races, spellTypes, t, sort, descending); }
        public Filter withSort(SortKey key, boolean desc) { return new Filter(search, kinds, attributes, levels, races, spellTypes, trapTypes, key, desc); }

        /** Remet tous les critères à zéro en gardant la recherche et le tri. */
        public Filter cleared() { return ALL.withSearch(search).withSort(sort, descending); }

        /** Nombre de critères actifs (hors recherche et tri), pour l'affichage. */
        public int activeCriteria() {
            return (kinds.isEmpty() ? 0 : 1) + (attributes.isEmpty() ? 0 : 1) + (levels.isEmpty() ? 0 : 1)
                    + (races.isEmpty() ? 0 : 1) + (spellTypes.isEmpty() && trapTypes.isEmpty() ? 0 : 1);
        }

        public boolean matches(CardData c) {
            if (!kinds.isEmpty() && !kinds.contains(c.kind())) return false;
            MonsterData m = c.monster();
            if (!attributes.isEmpty() && (m == null || !attributes.contains(m.attribute()))) return false;
            if (!levels.isEmpty() && (m == null || !levels.contains(m.level()))) return false;
            if (!races.isEmpty() && (m == null || !races.contains(m.race()))) return false;
            if (!spellTypes.isEmpty() || !trapTypes.isEmpty()) {
                boolean ok = (c.isSpell() && spellTypes.contains(c.spellType())) || (c.isTrap() && trapTypes.contains(c.trapType()));
                if (!ok) return false;
            }
            String q = search.trim().toLowerCase(Locale.ROOT);
            return q.isEmpty() || c.name().toLowerCase(Locale.ROOT).contains(q) || Long.toString(c.id()).equals(q);
        }
    }

    public record Entry(long cardId, int count) {}

    /**
     * Une page de résultats. {@code available*} décrivent toute la collection (pas seulement la page) :
     * l'écran ne propose que les attributs / types / niveaux que le joueur possède vraiment.
     */
    public record Page(int page, int pageCount, int matching, int totalCards, int uniqueCards, List<Entry> entries,
                       Set<Attribute> availableAttributes, Set<MonsterRace> availableRaces, Set<Integer> availableLevels) {}

    public static Page query(Map<Long, Integer> collection, CardCatalog catalog, Filter filter, int page) {
        List<CardData> matching = new ArrayList<>();
        EnumSet<Attribute> attrs = EnumSet.noneOf(Attribute.class);
        EnumSet<MonsterRace> races = EnumSet.noneOf(MonsterRace.class);
        TreeSet<Integer> levels = new TreeSet<>();
        for (Map.Entry<Long, Integer> e : collection.entrySet()) {
            if (e.getValue() <= 0) continue;
            Optional<CardData> c = catalog.find(e.getKey());
            if (c.isEmpty()) continue;
            if (c.get().isMonster()) {
                attrs.add(c.get().monster().attribute());
                races.add(c.get().monster().race());
                levels.add(c.get().monster().level());
            }
            if (filter.matches(c.get())) matching.add(c.get());
        }
        matching.sort(comparator(filter.sort(), filter.descending(), collection));
        int pageCount = Math.max(1, (matching.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int p = Math.clamp(page, 0, pageCount - 1);
        List<Entry> entries = matching.subList(p * PAGE_SIZE, Math.min(matching.size(), (p + 1) * PAGE_SIZE)).stream()
                .map(c -> new Entry(c.id(), collection.get(c.id()))).toList();
        int total = collection.values().stream().mapToInt(Integer::intValue).sum();
        return new Page(p, pageCount, matching.size(), total, collection.size(), entries,
                Set.copyOf(attrs), Set.copyOf(races), Set.copyOf(levels));
    }

    static Comparator<CardData> comparator(SortKey key, boolean desc, Map<Long, Integer> collection) {
        Comparator<CardData> byName = Comparator.comparing(CardData::name, String.CASE_INSENSITIVE_ORDER)
                .thenComparingLong(CardData::id);
        Comparator<CardData> primary = switch (key) {
            case TYPE -> Comparator.comparingInt(CollectionQuery::typeRank);
            case NAME -> byName;
            case COUNT -> Comparator.comparingInt(c -> collection.getOrDefault(c.id(), 0));
            case LEVEL -> Comparator.comparingInt(c -> c.monster().level());
            case ATK -> Comparator.comparingInt(c -> c.monster().atk());
            case DEF -> Comparator.comparingInt(c -> c.monster().def());
        };
        if (desc) primary = primary.reversed();
        if (key == SortKey.LEVEL || key == SortKey.ATK || key == SortKey.DEF) {
            // les cartes sans statistique (Magies/Pièges) restent à la fin, dans l'ordre Magie puis Piège
            Comparator<CardData> stat = primary;
            primary = Comparator.<CardData>comparingInt(c -> c.isMonster() ? 0 : 1)
                    .thenComparing((a, b) -> a.isMonster() && b.isMonster() ? stat.compare(a, b) : 0)
                    .thenComparingInt(CollectionQuery::typeRank);
        }
        return primary.thenComparing(byName);
    }

    private static int typeRank(CardData c) { return c.isMonster() ? 0 : c.isSpell() ? 1 : 2; }
}
