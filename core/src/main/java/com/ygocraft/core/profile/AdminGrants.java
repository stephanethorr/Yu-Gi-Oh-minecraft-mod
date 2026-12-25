package com.ygocraft.core.profile;

import com.ygocraft.core.catalog.CardCatalog;
import com.ygocraft.core.catalog.CardPrinting;
import com.ygocraft.core.rules.UnlockPolicy;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Dons des commandes d'administration ({@code /ygo admin …}, opérateurs seulement). Calcul pur, testable sans Minecraft.
 */
public final class AdminGrants {
    private AdminGrants() {}

    /** Nombre d'exemplaires visé par {@code /ygo admin cards} (le maximum autorisé dans un Deck). */
    public static final int COPIES = 3;

    /** Montant maximal d'un seul {@code /ygo admin points} (le solde reste aussi plafonné par la config). */
    public static final long MAX_POINTS = 1_000_000_000L;

    /**
     * Cartes visées : tout le catalogue, ou une seule extension ({@code setCode}, insensible à la casse) — débloquée
     * ou non. Chaque carte une seule fois. @return vide si l'extension est inconnue
     */
    public static Set<Long> cards(CardCatalog catalog, String setCode) {
        Set<Long> ids = new LinkedHashSet<>();
        if (setCode == null || setCode.isBlank()) {
            catalog.sets().forEach(e -> catalog.printingsInSet(e.code()).forEach(p -> ids.add(p.cardId())));   // toutes les illustrations
            return ids;
        }
        catalog.sets().stream().filter(s -> s.code().equalsIgnoreCase(setCode.trim())).findFirst()
                .ifPresent(s -> catalog.printingsInSet(s.code()).stream().map(CardPrinting::cardId).forEach(ids::add));
        return ids;
    }

    /**
     * Comme {@link #cards(CardCatalog, String)}, mais sans les extensions pas encore entièrement scriptées
     * ({@code incompleteSets}) : aucune de leurs cartes, sauf celles réimprimées dans une extension finie. Seules les
     * cartes débloquées sur le serveur ({@code unlock} : date et force_*) sont données.
     * @return vide si l'extension demandée est incomplète ou n'a encore aucune carte débloquée
     */
    public static Set<Long> cards(CardCatalog catalog, String setCode, Set<String> incompleteSets, UnlockPolicy unlock) {
        boolean one = setCode != null && !setCode.isBlank();
        Set<Long> ids = new LinkedHashSet<>();
        for (var s : catalog.sets()) {
            if (incompleteSets.contains(s.code()) || (one && !s.code().equalsIgnoreCase(setCode.trim()))) continue;
            catalog.printingsInSet(s.code()).stream().map(CardPrinting::cardId).forEach(ids::add);
        }
        ids.removeIf(id -> !unlock.isCardUnlocked(id, catalog));
        return ids;
    }

    /** Codes des extensions (auto-complétion de la commande), en majuscules. */
    public static java.util.List<String> setCodes(CardCatalog catalog) {
        return catalog.sets().stream().map(s -> s.code().toUpperCase(Locale.ROOT)).sorted().distinct().toList();
    }

    /**
     * Complète la collection pour que chaque carte de {@code cardIds} ait au moins {@code copies} exemplaires (les
     * cartes déjà possédées en plus grand nombre ne bougent pas). Sous le verrou du profil.
     * @return nombre d'exemplaires ajoutés
     */
    public static int topUp(PlayerProfile profile, Collection<Long> cardIds, int copies) {
        int added = 0;
        profile.lock().lock();
        try {
            for (long id : cardIds) {
                int missing = copies - profile.count(id);
                if (missing <= 0) continue;
                profile.addCards(id, missing);
                added += missing;
            }
        } finally {
            profile.lock().unlock();
        }
        return added;
    }
}
