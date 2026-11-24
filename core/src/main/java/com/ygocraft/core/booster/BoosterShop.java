package com.ygocraft.core.booster;

import com.ygocraft.core.catalog.CardPrinting;
import com.ygocraft.core.profile.PlayerProfile;

import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * Achat atomique d'un booster : vérification catégorie + solde, débit, tirage, ajout à la
 * collection — tout sous le verrou du profil. Les cartes bannies peuvent tomber (elles sont
 * seulement interdites en duel).
 */
public final class BoosterShop {
    public static final String E_NOT_FOR_SALE = "ygocraft.shop.error.not_for_sale";
    public static final String E_FUNDS = "ygocraft.shop.error.insufficient_funds";

    public record Purchase(boolean success, String errorKey, List<CardPrinting> cards) {}

    private final BoosterOpener opener;
    private final Set<String> allowedCategories;

    public BoosterShop(BoosterOpener opener, Set<String> allowedCategories) {
        this.opener = opener;
        this.allowedCategories = Set.copyOf(allowedCategories);
    }

    public Purchase buy(PlayerProfile profile, BoosterDefinition def, RandomGenerator rng) {
        if (!allowedCategories.contains(def.category())) return new Purchase(false, E_NOT_FOR_SALE, List.of());
        profile.lock().lock();
        try {
            if (profile.wallet() < def.price()) return new Purchase(false, E_FUNDS, List.of());
            List<CardPrinting> cards = opener.open(def, rng);          // tirage AVANT tout débit : si exception, rien n'est modifié
            profile.setWallet(profile.wallet() - def.price());
            for (CardPrinting p : cards) profile.addCards(p.cardId(), 1);
            return new Purchase(true, null, cards);
        } finally {
            profile.lock().unlock();
        }
    }
}
