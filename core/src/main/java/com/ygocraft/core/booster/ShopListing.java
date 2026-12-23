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
 * Ce que la boutique affiche : les boosters des catégories autorisées (par défaut « classic ») et non désactivés.
 * Ceux dont l'extension n'est pas encore débloquée sont listés avec {@code locked} (grisés, cadenas, pas achetables).
 * Les produits spéciaux (deuxième onglet, {@code special}) viennent après les extensions, quelles que soient les
 * catégories autorisées. En tête : le Booster aléatoire (toutes les extensions débloquées mélangées), à moitié prix.
 * Calcul pur (testable sans Minecraft).
 */
public final class ShopListing {
    private ShopListing() {}

    public static List<Message.ShopItem> items(Collection<BoosterDefinition> boosters, BoosterOpener opener,
                                                Set<String> allowedCategories, Set<String> disabled) {
        List<Message.ShopItem> out = new ArrayList<>();
        for (BoosterDefinition def : boosters) {
            if (!def.isSoldWith(allowedCategories) || disabled.contains(def.id()) || opener.isRetired(def)) continue;
            TreeMap<Integer, List<CardPrinting>> pool = opener.pool(def);
            boolean locked = pool.isEmpty();                            // extension pas encore débloquée : grisé + cadenas
            if (locked) pool = opener.poolIgnoringUnlock(def);
            if (pool.isEmpty()) continue;                              // aucune carte connue : rien à montrer
            long cover = pool.lastEntry().getValue().getFirst().cardId();   // une carte de la plus haute rareté
            int perPack = def.isFixed() ? pool.values().stream().mapToInt(List::size).sum()
                    : def.slots().stream().mapToInt(BoosterDefinition.Slot::count).sum();
            out.add(new Message.ShopItem(def.id(), def.name(), def.price(), cover, perPack, odds(def), def.imageUrl(),
                    def.sets().isEmpty() ? "" : def.sets().getFirst(), locked, def.isSpecial()));
        }
        Map<String, java.time.LocalDate> released = new java.util.HashMap<>();
        for (BoosterDefinition def : boosters) released.put(def.id(), opener.releaseDate(def));
        out.sort(Comparator.comparing(Message.ShopItem::special).thenComparing(i -> released.get(i.id())).thenComparing(Message.ShopItem::name));  // ordre de sortie
        randomBooster(boosters, opener, allowedCategories, disabled).ifPresent(random -> {   // en tête, à moitié prix
            TreeMap<Integer, List<CardPrinting>> pool = opener.pool(random);
            if (pool.isEmpty()) return;
            out.addFirst(new Message.ShopItem(random.id(), random.name(), random.price(), pool.lastEntry().getValue().getFirst().cardId(),
                    random.slots().stream().mapToInt(BoosterDefinition.Slot::count).sum(), odds(random), "", "???", false));
        });
        return out;
    }

    /**
     * Boosters en vente et débloqués (catégorie autorisée, non désactivés, au moins une carte débloquée) : ce que
     * mélange le Booster aléatoire de la boutique. Recalculé à chaque appel (suit la date de déblocage du serveur).
     */
    public static List<BoosterDefinition> forSale(Collection<BoosterDefinition> boosters, BoosterOpener opener,
                                                  Set<String> allowedCategories, Set<String> disabled) {
        return SealedBoosters.available(boosters.stream().filter(d -> d.isSoldWith(allowedCategories)).toList(),
                opener, disabled);
    }

    /** Le Booster aléatoire vendu par la boutique (moitié prix), s'il y a au moins un booster débloqué en vente. */
    public static java.util.Optional<BoosterDefinition> randomBooster(Collection<BoosterDefinition> boosters, BoosterOpener opener,
                                                                     Set<String> allowedCategories, Set<String> disabled) {
        if (disabled.contains(SealedBoosters.RANDOM_ID)) return java.util.Optional.empty();
        return SealedBoosters.randomBooster(forSale(boosters, opener, allowedCategories, disabled));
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
