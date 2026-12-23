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
    public static final String E_BULK = "ygocraft.shop.error.bulk_limit";
    /** Extension pas encore débloquée : le booster est visible dans la boutique (cadenas) mais pas achetable. */
    public static final String E_LOCKED = "ygocraft.shop.error.locked";

    /** Nombre maximal de boosters achetés en un seul lot (bouton « x Max »). */
    public static final int MAX_BULK = 50;

    /** @param packs nombre de paquets ouverts */
    public record Purchase(boolean success, String errorKey, List<CardPrinting> cards, int packs) {
        public Purchase(boolean success, String errorKey, List<CardPrinting> cards) { this(success, errorKey, cards, success ? 1 : 0); }
    }

    /** Combien de boosters à {@code price} ce solde permet d'acheter (0 à {@link #MAX_BULK}). */
    public static int maxAffordable(long wallet, long price) {
        if (wallet < 0) return 0;
        if (price <= 0) return MAX_BULK;
        return (int) Math.min(MAX_BULK, wallet / price);
    }

    private final BoosterOpener opener;
    private final Set<String> allowedCategories;

    public BoosterShop(BoosterOpener opener, Set<String> allowedCategories) {
        this.opener = opener;
        this.allowedCategories = Set.copyOf(allowedCategories);
    }

    public Purchase buy(PlayerProfile profile, BoosterDefinition def, RandomGenerator rng) { return buy(profile, def, 1, rng); }

    /**
     * Achat groupé tout-ou-rien : le solde doit couvrir les {@code count} boosters, sinon rien n'est débité ni tiré.
     * {@code count} = 0 : autant que le solde le permet ({@link #maxAffordable}) ; au-delà de {@link #MAX_BULK} : refusé.
     */
    public Purchase buy(PlayerProfile profile, BoosterDefinition def, int count, RandomGenerator rng) {
        if (!SealedBoosters.RANDOM_ID.equals(def.id()) && (!def.isSoldWith(allowedCategories) || opener.isRetired(def)))
            return new Purchase(false, E_NOT_FOR_SALE, List.of(), 0);
        if (count < 0 || count > MAX_BULK) return new Purchase(false, E_BULK, List.of(), 0);
        if (opener.pool(def).isEmpty()) return new Purchase(false, E_LOCKED, List.of(), 0);
        profile.lock().lock();
        try {
            int n = count == 0 ? maxAffordable(profile.wallet(), def.price()) : count;
            if (n == 0 || profile.wallet() < def.price() * n) return new Purchase(false, E_FUNDS, List.of(), 0);
            List<CardPrinting> cards = new java.util.ArrayList<>();
            for (int i = 0; i < n; i++) cards.addAll(opener.open(def, rng));   // tirages AVANT tout débit
            profile.setWallet(profile.wallet() - def.price() * n);
            for (CardPrinting p : cards) profile.addCards(p.cardId(), 1);
            return new Purchase(true, null, List.copyOf(cards), n);
        } finally {
            profile.lock().unlock();
        }
    }
}
