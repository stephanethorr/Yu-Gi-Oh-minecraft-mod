package com.ygocraft.core.profile;

import com.ygocraft.core.economy.EconomyRules;

import java.util.Map;
import java.util.function.LongPredicate;
import java.util.function.Predicate;

/**
 * Don à numéro unique : tout est appliqué (monnaie, cartes, boosters dus, numéro) sous un seul verrou, donc dans la
 * même sauvegarde, ou rien. Les boosters dus sont remis en objets par le mod, qui compte ce qu'il a déjà remis.
 */
public final class ProfileGrants {
    private ProfileGrants() {}

    /** Au-delà, le don est refusé (des millions d'objets feraient tomber le serveur). */
    public static final int MAX_BOOSTERS_PER_GRANT = 10_000;

    public enum Status { APPLIED, ALREADY_APPLIED, REFUSED }

    public static Status apply(PlayerProfile p, String grantId, long currency, Map<Long, Integer> cards,
                               Map<String, Integer> boosters, long maxBalance,
                               LongPredicate knownCard, Predicate<String> knownBooster) {
        if (grantId == null || grantId.isBlank()) return Status.REFUSED;
        cards = cards == null ? Map.of() : cards;
        boosters = boosters == null ? Map.of() : boosters;
        p.lock().lock();
        try {
            if (p.grants().contains(grantId)) return Status.ALREADY_APPLIED;
            for (var e : cards.entrySet()) {
                Integer n = e.getValue();
                if (e.getKey() == null || n == null || n <= 0 || !knownCard.test(e.getKey())
                        || (long) p.count(e.getKey()) + n > Integer.MAX_VALUE) return Status.REFUSED;
            }
            long total = 0;
            for (var e : boosters.entrySet()) {
                Integer n = e.getValue();
                if (e.getKey() == null || n == null || n <= 0 || !knownBooster.test(e.getKey())
                        || (long) p.boostersOwed().getOrDefault(e.getKey(), 0) + n > Integer.MAX_VALUE) return Status.REFUSED;
                total += n;
            }
            if (total > MAX_BOOSTERS_PER_GRANT) return Status.REFUSED;

            if (currency > 0) EconomyRules.credit(p, currency, maxBalance);
            else if (currency < 0) p.setWallet(Math.max(0, p.wallet() + Math.max(currency, -p.wallet())));
            cards.forEach(p::addCards);
            boosters.forEach(p::addBoostersOwed);
            p.addGrant(grantId);
            return Status.APPLIED;
        } finally {
            p.lock().unlock();
        }
    }
}
