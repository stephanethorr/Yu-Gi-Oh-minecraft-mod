package com.ygocraft.core.booster;

import com.ygocraft.core.catalog.CardCatalog;
import com.ygocraft.core.catalog.CardPrinting;
import com.ygocraft.core.rules.UnlockPolicy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.random.RandomGenerator;

/**
 * Ouverture de boosters.
 * <ol>
 *   <li>Pool = impressions des extensions du booster, filtrées par le déblocage (extension + carte).</li>
 *   <li>Pour chaque carte d'un slot : tirage pondéré d'une rareté de slot.</li>
 *   <li>Tirage pondéré d'une carte de cette rareté ({@link RarityDefinition#cardWeight()}).</li>
 *   <li>Si aucune carte débloquée n'a cette rareté : repli vers la rareté inférieure.</li>
 * </ol>
 */
public final class BoosterOpener {
    private final CardCatalog catalog;
    private final UnlockPolicy unlock;
    private final Map<String, RarityDefinition> rarities;
    private final double luck;

    public BoosterOpener(CardCatalog catalog, UnlockPolicy unlock, Map<String, RarityDefinition> rarities) {
        this(catalog, unlock, rarities, 0);
    }

    private BoosterOpener(CardCatalog catalog, UnlockPolicy unlock, Map<String, RarityDefinition> rarities, double luck) {
        this.catalog = catalog;
        this.unlock = unlock;
        this.rarities = Map.copyOf(rarities);
        this.luck = luck;
    }

    /**
     * Même ouvreur avec un bonus de chance (objets du Millénium) : dans un emplacement à plusieurs raretés, le poids
     * de chaque rareté au-dessus de la plus commune est multiplié par {@code 1 + luck}.
     */
    public BoosterOpener withLuck(double luck) {
        return luck <= 0 ? this : new BoosterOpener(catalog, unlock, rarities, luck);
    }

    /** Pool éligible, groupé par rareté de slot (triée de la plus commune à la plus rare). */
    public TreeMap<Integer, List<CardPrinting>> pool(BoosterDefinition def) { return pool(def, true); }

    /**
     * Pool complet du booster, débloqué ou non : la boutique s'en sert pour montrer (grisé, avec un cadenas) un
     * booster dont l'extension n'est pas encore sortie. Jamais utilisé pour un tirage.
     */
    public TreeMap<Integer, List<CardPrinting>> poolIgnoringUnlock(BoosterDefinition def) { return pool(def, false); }

    private static final int SMALL_PRODUCT = 6;   // cartes distinctes : promos et tins, pas les decks ni les boosters

    private java.util.Set<String> retired;

    /**
     * Produit spécial retiré de la vente (CLAUDE.md, règle 16) : toutes ses cartes s'obtiennent ailleurs, dans une
     * extension classique débloquée (même sortie après lui) ou un produit spécial sorti avant lui (une autre
     * illustration = la même carte). Un petit produit dont tout est en extension classique est retiré à toute date.
     * Ses boosters déjà possédés s'ouvrent toujours.
     */
    public boolean isRetired(BoosterDefinition def) {
        if (!def.isSpecial() || def.sets().isEmpty()) return false;
        if (retired == null) retired = retiredSets();
        return retired.containsAll(def.sets());
    }

    private java.util.Set<String> retiredSets() {
        java.util.Set<String> out = new java.util.HashSet<>();
        java.util.Set<Long> obtainable = new java.util.HashSet<>(), sameDay = new java.util.HashSet<>();
        java.util.Set<Long> classic = new java.util.HashSet<>();
        for (var set : catalog.sets())
            if (set.isClassic()) {
                classic.addAll(ruleIds(set.code()));
                if (unlock.isSetUnlocked(set)) obtainable.addAll(ruleIds(set.code()));
            }
        java.time.LocalDate day = null;
        // par date ; un spécial gardé ne compte qu'à partir du lendemain (un retiré n'apporte rien de plus)
        for (var set : catalog.sets().stream().filter(s -> s.category().equals(BoosterDefinition.SPECIAL))
                .sorted(Comparator.comparing(com.ygocraft.core.catalog.CardSetInfo::releaseDate)).toList()) {
            if (!set.releaseDate().equals(day)) { obtainable.addAll(sameDay); sameDay.clear(); day = set.releaseDate(); }
            List<Long> cards = ruleIds(set.code());
            // petit produit (promo, tin) dont tout est aussi en extension classique, même pas encore sortie : caché
            if (obtainable.containsAll(cards) || cards.size() <= SMALL_PRODUCT && classic.containsAll(cards)) out.add(set.code());
            else sameDay.addAll(cards);
        }
        return out;
    }

    private List<Long> ruleIds(String setCode) {
        return catalog.printingsInSet(setCode).stream().map(p -> catalog.ruleId(p.cardId())).toList();
    }

    /** Sortie de la plus ancienne extension du booster (ordre de la boutique). */
    java.time.LocalDate releaseDate(BoosterDefinition def) {
        return def.sets().stream().flatMap(c -> catalog.set(c).stream()).map(com.ygocraft.core.catalog.CardSetInfo::releaseDate)
                .min(java.util.Comparator.naturalOrder()).orElse(java.time.LocalDate.MAX);
    }

    private TreeMap<Integer, List<CardPrinting>> pool(BoosterDefinition def, boolean respectUnlock) {
        TreeMap<Integer, List<CardPrinting>> bySlot = new TreeMap<>();
        for (String setCode : def.sets()) {
            if (respectUnlock && !catalog.set(setCode).map(unlock::isSetUnlocked).orElse(false)) continue;
            for (CardPrinting p : catalog.printingsInSet(setCode)) {
                if (respectUnlock && !unlock.isCardUnlocked(p.cardId(), catalog)) continue;
                RarityDefinition slot = slotRarity(p.rarity());
                bySlot.computeIfAbsent(slot.sortOrder(), k -> new ArrayList<>()).add(p);
            }
        }
        return bySlot;
    }

    public List<CardPrinting> open(BoosterDefinition def, RandomGenerator rng) {
        TreeMap<Integer, List<CardPrinting>> pool = pool(def);
        if (pool.isEmpty()) throw new IllegalStateException("Booster " + def.id() + " has no unlocked card");
        List<CardPrinting> out = new ArrayList<>();
        if (def.isFixed()) { pool.values().forEach(out::addAll); return out; }   // deck de démarrage : toute la liste
        for (BoosterDefinition.Slot slot : def.slots()) {
            for (int i = 0; i < slot.count(); i++) {
                RarityDefinition r = rarity(luck > 0 ? pickLucky(slot.weights(), rng) : pickWeighted(slot.weights(), rng));
                Map.Entry<Integer, List<CardPrinting>> bucket = pool.floorEntry(r.sortOrder());
                if (bucket == null) bucket = pool.firstEntry();              // repli vers le bas, sinon le plus commun
                out.add(pickCard(bucket.getValue(), rng));
            }
        }
        return out;
    }

    private CardPrinting pickCard(List<CardPrinting> cards, RandomGenerator rng) {
        double total = 0;
        for (CardPrinting p : cards) total += rarity(p.rarity()).cardWeight();
        double roll = rng.nextDouble() * total;
        for (CardPrinting p : cards) {
            roll -= rarity(p.rarity()).cardWeight();
            if (roll < 0) return p;
        }
        return cards.getLast();
    }

    private static String pickWeighted(Map<String, Integer> weights, RandomGenerator rng) {
        List<Map.Entry<String, Integer>> entries = weights.entrySet().stream()
                .sorted(Map.Entry.comparingByKey()).toList();               // ordre stable → tirages reproductibles
        int total = entries.stream().mapToInt(Map.Entry::getValue).sum();
        int roll = rng.nextInt(total);
        for (Map.Entry<String, Integer> e : entries) {
            roll -= e.getValue();
            if (roll < 0) return e.getKey();
        }
        return entries.getLast().getKey();
    }

    private String pickLucky(Map<String, Integer> weights, RandomGenerator rng) {
        Map<String, Double> w = luckyWeights(weights);
        double total = w.values().stream().mapToDouble(Double::doubleValue).sum();
        double roll = rng.nextDouble() * total;
        String last = null;
        for (Map.Entry<String, Double> e : w.entrySet()) {
            roll -= e.getValue();
            last = e.getKey();
            if (roll < 0) return last;
        }
        return last;
    }

    /** Poids avec la chance : la rareté la plus commune de l'emplacement garde son poids, les autres × (1 + luck). */
    Map<String, Double> luckyWeights(Map<String, Integer> weights) {
        String base = weights.keySet().stream().min(Comparator.comparingInt((String k) -> rarity(k).sortOrder())
                .thenComparing(Comparator.naturalOrder())).orElseThrow();
        Map<String, Double> out = new TreeMap<>();
        weights.forEach((k, v) -> out.put(k, k.equals(base) ? v : v * (1 + luck)));
        return out;
    }

    /** Probabilités d'un emplacement avec ce bonus de chance (affichage, tests). */
    public Map<String, Double> slotOddsWithLuck(BoosterDefinition.Slot slot) {
        Map<String, Double> w = luck > 0 ? luckyWeights(slot.weights()) : new TreeMap<>();
        if (luck <= 0) slot.weights().forEach((k, v) -> w.put(k, v.doubleValue()));
        double total = w.values().stream().mapToDouble(Double::doubleValue).sum();
        Map<String, Double> odds = new TreeMap<>();
        w.forEach((k, v) -> odds.put(k, v / total));
        return odds;
    }

    private RarityDefinition rarity(String id) {
        RarityDefinition r = rarities.get(id);
        if (r == null) throw new IllegalArgumentException("Unknown rarity " + id);
        return r;
    }

    private RarityDefinition slotRarity(String id) { return rarity(rarity(id).slotRarity()); }

    /** Probabilités affichables en boutique (transparence pour les joueurs). */
    public static Map<String, Double> slotOdds(BoosterDefinition.Slot slot) {
        int total = slot.weights().values().stream().mapToInt(Integer::intValue).sum();
        Map<String, Double> odds = new TreeMap<>(Comparator.naturalOrder());
        slot.weights().forEach((k, v) -> odds.put(k, v / (double) total));
        return odds;
    }
}
