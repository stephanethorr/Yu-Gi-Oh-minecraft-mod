package com.ygocraft.core.profile;

import com.ygocraft.core.catalog.CardCatalog;
import com.ygocraft.core.catalog.CardPrinting;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.CardKind;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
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
    /** Plus grande page qu'un écran peut demander (le client choisit selon la place). */
    public static final int MAX_PAGE_SIZE = 120;
    public static final int MAX_SEARCH = 64;
    public static final int MAX_LEVEL = 13;

    public enum SortKey { TYPE, NAME, LEVEL, ATK, DEF, COUNT, DATE }

    /**
     * Critères de filtre et de tri. Ensembles vides = aucun filtre sur ce critère.
     * {@code spellTypes}/{@code trapTypes} forment ensemble le critère « sous-type de Magie/Piège ».
     */
    public record Filter(String search, Set<CardKind> kinds, Set<Attribute> attributes, Set<Integer> levels,
                         Set<MonsterRace> races, Set<SpellType> spellTypes, Set<TrapType> trapTypes,
                         SortKey sort, boolean descending, More more) {
        public static final Filter ALL = new Filter("", Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), SortKey.TYPE, false);

        public Filter(String search, Set<CardKind> kinds, Set<Attribute> attributes, Set<Integer> levels,
                      Set<MonsterRace> races, Set<SpellType> spellTypes, Set<TrapType> trapTypes, SortKey sort, boolean descending) {
            this(search, kinds, attributes, levels, races, spellTypes, trapTypes, sort, descending, More.NONE);
        }

        public Filter {
            more = more == null ? More.NONE : more;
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

        public Filter withSearch(String s) { return new Filter(s, kinds, attributes, levels, races, spellTypes, trapTypes, sort, descending, more); }
        public Filter withKinds(Set<CardKind> k) { return new Filter(search, k, attributes, levels, races, spellTypes, trapTypes, sort, descending, more); }
        public Filter withAttributes(Set<Attribute> a) { return new Filter(search, kinds, a, levels, races, spellTypes, trapTypes, sort, descending, more); }
        public Filter withLevels(Set<Integer> l) { return new Filter(search, kinds, attributes, l, races, spellTypes, trapTypes, sort, descending, more); }
        public Filter withRaces(Set<MonsterRace> r) { return new Filter(search, kinds, attributes, levels, r, spellTypes, trapTypes, sort, descending, more); }
        public Filter withSpellTypes(Set<SpellType> s) { return new Filter(search, kinds, attributes, levels, races, s, trapTypes, sort, descending, more); }
        public Filter withTrapTypes(Set<TrapType> t) { return new Filter(search, kinds, attributes, levels, races, spellTypes, t, sort, descending, more); }
        public Filter withSort(SortKey key, boolean desc) { return new Filter(search, kinds, attributes, levels, races, spellTypes, trapTypes, key, desc, more); }

        /** Remet tous les critères à zéro en gardant la recherche et le tri. */
        public Filter cleared() { return ALL.withSearch(search).withSort(sort, descending).withMore(More.NONE.withInText(more.inText())); }

        public Filter withMore(More m) { return new Filter(search, kinds, attributes, levels, races, spellTypes, trapTypes, sort, descending, m); }

        /** Nombre de critères actifs (hors recherche et tri), pour l'affichage. */
        public int activeCriteria() {
            return (kinds.isEmpty() ? 0 : 1) + (attributes.isEmpty() ? 0 : 1) + (levels.isEmpty() ? 0 : 1)
                    + (races.isEmpty() ? 0 : 1) + (spellTypes.isEmpty() && trapTypes.isEmpty() ? 0 : 1) + more.activeCriteria();
        }

        /** Filtre sans catalogue ni collection : les critères d'extension, de rareté et de doublons sont ignorés. */
        public boolean matches(CardData c) { return matches(c, null, Integer.MAX_VALUE); }

        /** @param catalog pour l'extension et la rareté (null = ignorés) ; @param owned nombre d'exemplaires possédés */
        public boolean matches(CardData c, CardCatalog catalog, int owned) {
            if (!kinds.isEmpty() && !kinds.contains(c.kind())) return false;
            if (!more.matches(c, catalog, owned)) return false;
            MonsterData m = c.monster();
            if (!attributes.isEmpty() && (m == null || !attributes.contains(m.attribute()))) return false;
            if (!levels.isEmpty() && (m == null || !levels.contains(m.level()))) return false;
            if (!races.isEmpty() && (m == null || !races.contains(m.race()))) return false;
            if (!spellTypes.isEmpty() || !trapTypes.isEmpty()) {
                boolean ok = (c.isSpell() && spellTypes.contains(c.spellType())) || (c.isTrap() && trapTypes.contains(c.trapType()));
                if (!ok) return false;
            }
            if (nameMatches(c, catalog)) return true;
            if (!more.inText()) return false;
            String q = fold(search.trim());
            if (catalog != null) for (String t : catalog.texts(c.id())) if (fold(t).contains(q)) return true;
            return c.text() != null && fold(c.text()).contains(q);
        }

        /** La recherche est vide, ou trouve la carte par son nom (toutes langues) ou son numéro. */
        public boolean nameMatches(CardData c, CardCatalog catalog) {
            String q = fold(search.trim());
            if (q.isEmpty() || Long.toString(c.id()).equals(q) || fold(c.name()).contains(q)) return true;
            if (catalog != null) for (String n : catalog.names(c.id())) if (fold(n).contains(q)) return true;
            return false;
        }

        /**
         * Texte de recherche normalisé : minuscules, sans accents ni ligatures, apostrophes et tirets unifiés —
         * « dragon a trois cornes » trouve « Dragon à Trois Cornes », « oeil » trouve « Œil ».
         */
        public static String fold(String s) {
            String lower = s.toLowerCase(Locale.ROOT).replace("œ", "oe").replace("æ", "ae")
                    .replace('’', '\'').replace('‘', '\'').replace('‐', '-').replace('–', '-');
            return MARKS.matcher(java.text.Normalizer.normalize(lower, java.text.Normalizer.Form.NFD)).replaceAll("");
        }

        private static final java.util.regex.Pattern MARKS = java.util.regex.Pattern.compile("\\p{M}+");
    }

    /**
     * Critères avancés (tous cumulables, vides / -1 = aucun) : bornes d'ATK et de DEF (« ? » ne passe que sans borne),
     * cadre (Normal, Effet, Fusion…), capacités (Syntoniseur, Flip…), Note Lien, Échelle Pendule, extension, rareté
     * d'impression, et nombre minimal d'exemplaires possédés (doublons : 2 ou 3).
     */
    public record More(int atkMin, int atkMax, int defMin, int defMax, Set<MonsterFrame> frames, Set<MonsterAbility> abilities,
                       Set<Integer> linkRatings, Set<Integer> scales, Set<String> sets, Set<String> rarities, int minCopies,
                       boolean inText) {
        public static final More NONE = new More(-1, -1, -1, -1, Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), 0, false);
        public static final int MAX_STAT = 10_000, MAX_SETS = 64;

        public More {
            atkMin = bound(atkMin); atkMax = bound(atkMax); defMin = bound(defMin); defMax = bound(defMax);
            frames = frames == null || frames.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(frames));
            abilities = abilities == null || abilities.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(abilities));
            linkRatings = ints(linkRatings, 1, 8);
            scales = ints(scales, 0, 13);
            sets = strings(sets);
            rarities = strings(rarities);
            minCopies = Math.clamp(minCopies, 0, 3);
        }

        private static int bound(int v) { return v < 0 ? -1 : Math.min(v, MAX_STAT); }

        private static Set<Integer> ints(Set<Integer> s, int min, int max) {
            TreeSet<Integer> out = new TreeSet<>();
            if (s != null) for (Integer i : s) if (i != null && i >= min && i <= max) out.add(i);
            return Set.copyOf(out);
        }

        private static Set<String> strings(Set<String> s) {
            if (s == null) return Set.of();
            return Set.copyOf(s.stream().filter(x -> x != null && !x.isBlank() && x.length() <= 32).limit(MAX_SETS).toList());
        }

        public More withAtk(int min, int max) { return new More(min, max, defMin, defMax, frames, abilities, linkRatings, scales, sets, rarities, minCopies, inText); }
        public More withDef(int min, int max) { return new More(atkMin, atkMax, min, max, frames, abilities, linkRatings, scales, sets, rarities, minCopies, inText); }
        public More withFrames(Set<MonsterFrame> f) { return new More(atkMin, atkMax, defMin, defMax, f, abilities, linkRatings, scales, sets, rarities, minCopies, inText); }
        public More withAbilities(Set<MonsterAbility> a) { return new More(atkMin, atkMax, defMin, defMax, frames, a, linkRatings, scales, sets, rarities, minCopies, inText); }
        public More withLinkRatings(Set<Integer> l) { return new More(atkMin, atkMax, defMin, defMax, frames, abilities, l, scales, sets, rarities, minCopies, inText); }
        public More withScales(Set<Integer> s) { return new More(atkMin, atkMax, defMin, defMax, frames, abilities, linkRatings, s, sets, rarities, minCopies, inText); }
        public More withSets(Set<String> s) { return new More(atkMin, atkMax, defMin, defMax, frames, abilities, linkRatings, scales, s, rarities, minCopies, inText); }
        public More withRarities(Set<String> r) { return new More(atkMin, atkMax, defMin, defMax, frames, abilities, linkRatings, scales, sets, r, minCopies, inText); }
        public More withMinCopies(int n) { return new More(atkMin, atkMax, defMin, defMax, frames, abilities, linkRatings, scales, sets, rarities, n, inText); }

        /** Chercher aussi dans le texte de la carte (bouton « desc » du Classeur). */
        public More withInText(boolean t) { return new More(atkMin, atkMax, defMin, defMax, frames, abilities, linkRatings, scales, sets, rarities, minCopies, t); }

        public int activeCriteria() {
            return (atkMin >= 0 || atkMax >= 0 ? 1 : 0) + (defMin >= 0 || defMax >= 0 ? 1 : 0) + (frames.isEmpty() ? 0 : 1)
                    + (abilities.isEmpty() ? 0 : 1) + (linkRatings.isEmpty() ? 0 : 1) + (scales.isEmpty() ? 0 : 1)
                    + (sets.isEmpty() ? 0 : 1) + (rarities.isEmpty() ? 0 : 1) + (minCopies > 1 ? 1 : 0);
        }

        boolean matches(CardData c, CardCatalog catalog, int owned) {
            if (minCopies > 1 && owned < minCopies) return false;
            MonsterData m = c.monster();
            boolean monsterOnly = atkMin >= 0 || atkMax >= 0 || defMin >= 0 || defMax >= 0 || !frames.isEmpty()
                    || !abilities.isEmpty() || !linkRatings.isEmpty() || !scales.isEmpty();
            if (monsterOnly && m == null) return false;
            if (m != null) {
                if (!inRange(m.atk(), atkMin, atkMax)) return false;
                boolean noDef = m.frame() == MonsterFrame.LINK;
                if ((defMin >= 0 || defMax >= 0) && (noDef || !inRange(m.def(), defMin, defMax))) return false;
                if (!frames.isEmpty() && !frames.contains(m.frame())
                        && !(frames.contains(MonsterFrame.PENDULUM) && m.isPendulum())) return false;
                if (!abilities.isEmpty() && abilities.stream().noneMatch(m::has)
                        && !(abilities.contains(MonsterAbility.PENDULUM) && m.isPendulum())) return false;
                if (!linkRatings.isEmpty() && (m.frame() != MonsterFrame.LINK || !linkRatings.contains(m.linkRating()))) return false;
                if (!scales.isEmpty() && (!m.isPendulum() || !scales.contains(m.pendulumScale()))) return false;
            }
            if (catalog != null && (!sets.isEmpty() || !rarities.isEmpty())) {
                boolean ok = false;
                for (CardPrinting p : catalog.printings(c.art()))
                    if ((sets.isEmpty() || sets.contains(p.setCode())) && (rarities.isEmpty() || rarities.contains(p.rarity()))) ok = true;
                if (!ok) return false;
            }
            return true;
        }

        private static boolean inRange(int v, int min, int max) {
            if (min < 0 && max < 0) return true;
            if (v < 0) return false;                                         // « ? » : hors de toute borne
            return (min < 0 || v >= min) && (max < 0 || v <= max);
        }
    }

    public record Entry(long cardId, int count) {}

    /**
     * Une page de résultats. {@code available*} décrivent toute la collection (pas seulement la page) :
     * l'écran ne propose que les attributs / types / niveaux que le joueur possède vraiment.
     */
    public record Page(int page, int pageCount, int matching, int totalCards, int uniqueCards, List<Entry> entries,
                       Set<Attribute> availableAttributes, Set<MonsterRace> availableRaces, Set<Integer> availableLevels,
                       Set<String> availableSets, Set<String> availableRarities) {
        public Page(int page, int pageCount, int matching, int totalCards, int uniqueCards, List<Entry> entries,
                    Set<Attribute> availableAttributes, Set<MonsterRace> availableRaces, Set<Integer> availableLevels) {
            this(page, pageCount, matching, totalCards, uniqueCards, entries, availableAttributes, availableRaces, availableLevels, Set.of(), Set.of());
        }
    }

    public static Page query(Map<Long, Integer> collection, CardCatalog catalog, Filter filter, int page) {
        return query(collection, catalog, filter, page, PAGE_SIZE);
    }

    public static Page query(Map<Long, Integer> collection, CardCatalog catalog, Filter filter, int page, int pageSize) {
        int size = Math.clamp(pageSize, PAGE_SIZE, MAX_PAGE_SIZE);
        List<CardData> matching = new ArrayList<>();
        EnumSet<Attribute> attrs = EnumSet.noneOf(Attribute.class);
        EnumSet<MonsterRace> races = EnumSet.noneOf(MonsterRace.class);
        TreeSet<Integer> levels = new TreeSet<>();
        TreeSet<String> sets = new TreeSet<>(), rarities = new TreeSet<>();
        for (Map.Entry<Long, Integer> e : collection.entrySet()) {
            if (e.getValue() <= 0) continue;
            Optional<CardData> c = catalog.find(e.getKey());
            if (c.isEmpty()) continue;
            if (c.get().isMonster()) {
                attrs.add(c.get().monster().attribute());
                races.add(c.get().monster().race());
                levels.add(c.get().monster().level());
            }
            for (CardPrinting p : catalog.printings(c.get().art())) { sets.add(p.setCode()); rarities.add(p.rarity()); }
            if (filter.matches(c.get(), catalog, e.getValue())) matching.add(c.get());
        }
        Comparator<CardData> order = comparator(filter.sort(), filter.descending(), collection, catalog);
        if (filter.more().inText()) {                        // le mot dans le nom d'abord, puis seulement dans le texte
            Set<CardData> byName = matching.stream().filter(c -> filter.nameMatches(c, catalog)).collect(java.util.stream.Collectors.toSet());
            order = Comparator.<CardData>comparingInt(c -> byName.contains(c) ? 0 : 1).thenComparing(order);
        }
        matching.sort(order);
        int pageCount = Math.max(1, (matching.size() + size - 1) / size);
        int p = Math.clamp(page, 0, pageCount - 1);
        List<Entry> entries = matching.subList(p * size, Math.min(matching.size(), (p + 1) * size)).stream()
                .map(c -> new Entry(c.art(), collection.get(c.art()))).toList();
        int total = collection.values().stream().mapToInt(Integer::intValue).sum();
        return new Page(p, pageCount, matching.size(), total, collection.size(), entries,
                Set.copyOf(attrs), Set.copyOf(races), Set.copyOf(levels), Set.copyOf(sets), Set.copyOf(rarities));
    }

    static Comparator<CardData> comparator(SortKey key, boolean desc, Map<Long, Integer> collection, CardCatalog catalog) {
        Comparator<CardData> byName = Comparator.comparing(CardData::name, String.CASE_INSENSITIVE_ORDER)
                .thenComparingLong(CardData::art);
        Comparator<CardData> primary = switch (key) {
            case TYPE -> Comparator.comparingInt(CollectionQuery::typeRank);
            case NAME -> byName;
            case COUNT -> Comparator.comparingInt(c -> collection.getOrDefault(c.art(), 0));
            case LEVEL -> Comparator.comparingInt(c -> c.monster().level());
            case ATK -> Comparator.comparingInt(c -> c.monster().atk());
            case DEF -> Comparator.comparingInt(c -> c.monster().def());
            case DATE -> Comparator.comparing(c -> released(catalog, c));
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

    /** Première sortie de cette version de la carte (extensions et produits spéciaux). */
    private static java.time.LocalDate released(CardCatalog catalog, CardData c) {
        return catalog.printings(c.art()).stream().flatMap(p -> catalog.set(p.setCode()).stream()).map(x -> x.releaseDate())
                .min(Comparator.naturalOrder()).orElse(java.time.LocalDate.MAX);
    }

    private static int typeRank(CardData c) { return c.isMonster() ? 0 : c.isSpell() ? 1 : 2; }
}
