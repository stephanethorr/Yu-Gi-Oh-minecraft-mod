package com.ygocraft.core.trade;

import com.ygocraft.core.deck.DeckReconciler;
import com.ygocraft.core.deck.DeckReconciler.Adjustment;
import com.ygocraft.core.profile.PlayerProfile;

import java.util.List;
import java.util.Map;

/**
 * Échange atomique entre deux joueurs.
 * <ol>
 *   <li>Verrouillage des deux profils dans l'ordre des UUID (aucun interblocage possible).</li>
 *   <li>Re-vérification complète de la possession (cartes + monnaie) SOUS verrou.</li>
 *   <li>Application des débits/crédits : tout ou rien (aucune exception possible après validation).</li>
 *   <li>Réconciliation des decks des deux joueurs (jamais plus d'exemplaires que possédés).</li>
 * </ol>
 * Les écritures disque sont faites ensuite, en asynchrone, par le {@code ProfileStore}.
 */
public final class TradeService {
    public static final String E_SAME_PLAYER = "ygocraft.trade.error.same_player";
    public static final String E_EMPTY = "ygocraft.trade.error.empty";
    public static final String E_NOT_OWNED = "ygocraft.trade.error.not_owned";
    public static final String E_FUNDS = "ygocraft.trade.error.insufficient_funds";

    public record Result(boolean success, String errorKey, long problemCardId,
                         List<Adjustment> adjustmentsA, List<Adjustment> adjustmentsB) {
        static Result fail(String key, long cardId) { return new Result(false, key, cardId, List.of(), List.of()); }
    }

    public Result execute(PlayerProfile a, TradeOffer fromA, PlayerProfile b, TradeOffer fromB) {
        if (a.uuid().equals(b.uuid())) return Result.fail(E_SAME_PLAYER, 0);
        if (fromA.isEmpty() && fromB.isEmpty()) return Result.fail(E_EMPTY, 0);

        PlayerProfile first = a.uuid().compareTo(b.uuid()) < 0 ? a : b;
        PlayerProfile second = first == a ? b : a;
        first.lock().lock();
        try {
            second.lock().lock();
            try {
                Result check = verify(a, fromA);
                if (check == null) check = verify(b, fromB);
                if (check != null) return check;

                transfer(a, b, fromA);
                transfer(b, a, fromB);
                return new Result(true, null, 0, DeckReconciler.reconcile(a), DeckReconciler.reconcile(b));
            } finally {
                second.lock().unlock();
            }
        } finally {
            first.lock().unlock();
        }
    }

    private static Result verify(PlayerProfile p, TradeOffer offer) {
        for (Map.Entry<Long, Integer> e : offer.cards().entrySet())
            if (p.count(e.getKey()) < e.getValue()) return Result.fail(E_NOT_OWNED, e.getKey());
        if (p.wallet() < offer.currency()) return Result.fail(E_FUNDS, 0);
        return null;
    }

    /** Appelé uniquement après {@link #verify} sous les deux verrous : ne peut pas échouer. */
    private static void transfer(PlayerProfile from, PlayerProfile to, TradeOffer offer) {
        for (Map.Entry<Long, Integer> e : offer.cards().entrySet()) {
            from.removeCards(e.getKey(), e.getValue());
            to.addCards(e.getKey(), e.getValue());
        }
        if (offer.currency() > 0) {
            from.setWallet(from.wallet() - offer.currency());
            to.setWallet(Math.addExact(to.wallet(), offer.currency()));
        }
    }
}
