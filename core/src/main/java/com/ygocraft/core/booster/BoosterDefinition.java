package com.ygocraft.core.booster;

import java.util.List;
import java.util.Map;

/**
 * Booster ({@code boosters/*.json}). Seule la catégorie "classic" est vendue en boutique standard.
 *
 * @param sets  extensions composant le pool
 * @param slots composition ; chaque slot a soit une rareté fixe, soit des poids par rareté
 */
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

    public boolean isClassic() { return "classic".equals(category); }

    /**
     * @param weights rareté de slot → poids (plus le poids est faible, plus c'est rare)
     */
    public record Slot(int count, Map<String, Integer> weights) {
        public Slot { weights = Map.copyOf(weights); }

        public static Slot fixed(int count, String rarity) { return new Slot(count, Map.of(rarity, 1)); }
    }
}
