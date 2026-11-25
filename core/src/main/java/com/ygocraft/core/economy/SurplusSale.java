package com.ygocraft.core.economy;

import com.ygocraft.core.profile.PlayerProfile;

import java.util.Map;
import java.util.function.LongPredicate;

/**
 * Vente des exemplaires en trop : 3 exemplaires suffisent pour tous les decks, chaque exemplaire au-delà peut être
 * échangé (au choix du joueur, jamais automatiquement) contre {@link #POINTS_PER_CARD} point de monnaie.
 * Tout se fait sous le verrou du profil ; le solde reste plafonné (on ne vend que ce qui rentre).
 */
public final class SurplusSale {
    private SurplusSale() {}

    /** Exemplaires toujours conservés. */
    public static final int KEPT = 3;
    public static final long POINTS_PER_CARD = 1;

    /** @param sold exemplaires retirés ; {@code credited} points ajoutés ; {@code errorKey} clé de refus ou null */
    public record Result(int sold, long credited, String errorKey) {
        static Result refused(String key) { return new Result(0, 0, key); }
    }

    /** Exemplaires vendables de cette carte (0 si 3 ou moins). */
    public static int surplus(int owned) { return Math.max(0, owned - KEPT); }

    /** Total des exemplaires vendables de la collection. */
    public static int totalSurplus(Map<Long, Integer> collection) {
        int n = 0;
        for (int c : collection.values()) n += surplus(c);
        return n;
    }

    /**
     * Vend 1 exemplaire de {@code cardId} (ou tout son surplus si {@code wholeCard}).
     * @param locked cartes à ne pas toucher (proposées dans un échange en cours)
     */
    public static Result sell(PlayerProfile p, long cardId, boolean wholeCard, LongPredicate locked, long maxBalance) {
        p.lock().lock();
        try {
            if (locked.test(cardId)) return Result.refused("ygocraft.binder.sell.in_trade");
            int extra = surplus(p.count(cardId));
            if (extra == 0) return Result.refused("ygocraft.binder.sell.not_surplus");
            int n = sellable(p, wholeCard ? extra : 1, maxBalance);
            if (n == 0) return Result.refused("ygocraft.binder.sell.cap");
            return apply(p, cardId, n);
        } finally {
            p.lock().unlock();
        }
    }

    /** Vend tout le surplus de la collection (3 exemplaires de chaque carte sont gardés). */
    public static Result sellAll(PlayerProfile p, LongPredicate locked, long maxBalance) {
        p.lock().lock();
        try {
            int sold = 0;
            long credited = 0;
            boolean capped = false;
            for (var e : Map.copyOf(p.collectionView()).entrySet()) {
                if (locked.test(e.getKey())) continue;
                int extra = surplus(e.getValue());
                if (extra == 0) continue;
                int n = sellable(p, extra, maxBalance);
                if (n == 0) { capped = true; break; }
                Result r = apply(p, e.getKey(), n);
                sold += r.sold();
                credited += r.credited();
                if (n < extra) { capped = true; break; }
            }
            if (sold == 0) return Result.refused(capped ? "ygocraft.binder.sell.cap" : "ygocraft.binder.sell.nothing");
            return new Result(sold, credited, null);
        } finally {
            p.lock().unlock();
        }
    }

    /** Combien d'exemplaires (au plus {@code wanted}) peuvent être payés sans dépasser le plafond. */
    private static int sellable(PlayerProfile p, int wanted, long maxBalance) {
        long room = Math.max(0, maxBalance - p.wallet());
        return (int) Math.min(wanted, room / POINTS_PER_CARD);
    }

    private static Result apply(PlayerProfile p, long cardId, int n) {
        p.removeCards(cardId, n);
        long credited = n * POINTS_PER_CARD;
        p.setWallet(p.wallet() + credited);
        return new Result(n, credited, null);
    }
}
