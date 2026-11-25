package com.ygocraft.core.booster;

import com.ygocraft.core.catalog.CardPrinting;
import com.ygocraft.core.protocol.Message;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Ce que la boutique affiche : uniquement les boosters des catégories autorisées (par défaut « classic »),
 * non désactivés, et contenant au moins une carte débloquée. Calcul pur (testable sans Minecraft).
 */
public final class ShopListing {
    private ShopListing() {}

    public static List<Message.ShopItem> items(Collection<BoosterDefinition> boosters, BoosterOpener opener,
                                                Set<String> allowedCategories, Set<String> disabled) {
        List<Message.ShopItem> out = new ArrayList<>();
        for (BoosterDefinition def : boosters) {
            if (!allowedCategories.contains(def.category()) || disabled.contains(def.id())) continue;
            TreeMap<Integer, List<CardPrinting>> pool = opener.pool(def);
            if (pool.isEmpty()) continue;                              // extension pas encore débloquée
            long cover = pool.lastEntry().getValue().getFirst().cardId();   // une carte de la plus haute rareté
            int perPack = def.slots().stream().mapToInt(BoosterDefinition.Slot::count).sum();
            out.add(new Message.ShopItem(def.id(), def.name(), def.price(), cover, perPack, odds(def), def.imageUrl(),
                    def.sets().isEmpty() ? "" : def.sets().getFirst()));
        }
        out.sort(Comparator.comparing(Message.ShopItem::name));
        return out;
    }

    /**
     * Aperçu du contenu d'un booster : chaque carte débloquée du pool une seule fois (avec sa rareté la plus haute
     * dans ce paquet), de la plus rare à la plus commune puis par numéro d'impression, et le nombre possédé.
     */
    public static List<Message.ContentCard> contents(BoosterDefinition def, BoosterOpener opener, Map<Long, Integer> owned) {
        List<Message.ContentCard> out = new ArrayList<>();
        Set<Long> seen = new java.util.HashSet<>();
        for (List<CardPrinting> bucket : opener.pool(def).descendingMap().values()) {
            List<CardPrinting> sorted = new ArrayList<>(bucket);
            sorted.sort(Comparator.comparing(CardPrinting::setNumber));
            for (CardPrinting p : sorted)
                if (seen.add(p.cardId())) out.add(new Message.ContentCard(p.cardId(), p.rarity(), owned.getOrDefault(p.cardId(), 0)));
        }
        return out;
    }

    /** Probabilités du slot le plus varié (le slot « rare »), en pour mille, de la plus courante à la plus rare. */
    static List<Message.RarityOdds> odds(BoosterDefinition def) {
        BoosterDefinition.Slot best = def.slots().stream()
                .max(Comparator.comparingInt(s -> s.weights().size())).orElse(null);
        if (best == null) return List.of();
        List<Message.RarityOdds> out = new ArrayList<>();
        for (Map.Entry<String, Double> e : BoosterOpener.slotOdds(best).entrySet())
            out.add(new Message.RarityOdds(e.getKey(), (int) Math.round(e.getValue() * 1000)));
        out.sort(Comparator.comparingInt(Message.RarityOdds::permille).reversed());
        return out;
    }
}
