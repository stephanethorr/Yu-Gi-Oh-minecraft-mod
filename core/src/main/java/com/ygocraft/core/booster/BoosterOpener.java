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

    public BoosterOpener(CardCatalog catalog, UnlockPolicy unlock, Map<String, RarityDefinition> rarities) {
        this.catalog = catalog;
        this.unlock = unlock;
        this.rarities = Map.copyOf(rarities);
    }

    /** Pool éligible, groupé par rareté de slot (triée de la plus commune à la plus rare). */
    public TreeMap<Integer, List<CardPrinting>> pool(BoosterDefinition def) { return pool(def, true); }

    /**
     * Pool complet du booster, débloqué ou non : la boutique s'en sert pour montrer (grisé, avec un cadenas) un
     * booster dont l'extension n'est pas encore sortie. Jamais utilisé pour un tirage.
     */
    public TreeMap<Integer, List<CardPrinting>> poolIgnoringUnlock(BoosterDefinition def) { return pool(def, false); }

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
        for (BoosterDefinition.Slot slot : def.slots()) {
            for (int i = 0; i < slot.count(); i++) {
                RarityDefinition r = rarity(pickWeighted(slot.weights(), rng));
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
