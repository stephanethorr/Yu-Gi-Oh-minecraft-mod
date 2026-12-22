package com.ygocraft.core.booster;

import java.util.List;
import java.util.Map;

/**
 * Booster ({@code boosters/*.json}). La catégorie "special" (decks de démarrage, packs de tournoi, promos…) est toujours
 * vendue ; les autres suivent {@code allowed_categories} ("classic" par défaut).
 *
 * @param sets  extensions composant le pool
 * @param slots composition ; chaque slot a soit une rareté fixe, soit des poids par rareté. Vide = contenu fixe : le
 *              produit donne une fois chaque carte de ses extensions (deck de démarrage / de structure)
 */
// shortcut: un exemplaire de chaque carte, ajouter des quantités si un deck de structure doit donner ses doubles
public record BoosterDefinition(String id, String name, String category, long price,
                                List<String> sets, List<Slot> slots, String imageUrl) {
    public BoosterDefinition {
        sets = List.copyOf(sets);
        slots = List.copyOf(slots);
        imageUrl = imageUrl != null && imageUrl.startsWith("https://") ? imageUrl : "";   // image du paquet (https seulement)
    }

    public BoosterDefinition(String id, String name, String category, long price, List<String> sets, List<Slot> slots) {
        this(id, name, category, price, sets, slots, "");
    }

    public static final String SPECIAL = "special";

    public boolean isClassic() { return "classic".equals(category); }

    public boolean isSpecial() { return SPECIAL.equals(category); }

    /** Contenu fixe : on reçoit toute la liste, sans tirage. */
    public boolean isFixed() { return slots.isEmpty(); }

    /** En vente avec ces catégories autorisées ? Les produits spéciaux le sont toujours ({@code disabled} les retire un par un). */
    public boolean isSoldWith(java.util.Set<String> allowedCategories) { return isSpecial() || allowedCategories.contains(category); }

    /**
     * @param weights rareté de slot → poids (plus le poids est faible, plus c'est rare)
     */
    public record Slot(int count, Map<String, Integer> weights) {
        public Slot { weights = Map.copyOf(weights); }

        public static Slot fixed(int count, String rarity) { return new Slot(count, Map.of(rarity, 1)); }
    }
}
