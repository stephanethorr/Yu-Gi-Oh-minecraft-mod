package com.ygocraft.core.economy;

import com.ygocraft.core.config.ServerConfig;
import com.ygocraft.core.profile.PlayerProfile;

import java.time.LocalDate;

/**
 * Règles de la monnaie (Java pur, testé) : toute modification du solde passe par ici, sous le verrou du profil.
 * Le solde est plafonné à {@code max_balance} ; les récompenses de duel ont des garde-fous anti-« farm ».
 */
public final class EconomyRules {
    private EconomyRules() {}

    /** Un duel doit atteindre ce tour pour rapporter quelque chose (deux amis qui abandonnent en boucle : rien). */
    public static final int MIN_TURNS_FOR_REWARD = 3;

    public enum Reason { WIN, LOSS, DAILY, API }

    /** Crédit plafonné. @return montant réellement ajouté (0 si déjà au plafond). */
    public static long credit(PlayerProfile p, long amount, long maxBalance) {
        if (amount <= 0) return 0;
        p.lock().lock();
        try {
            long room = Math.max(0, maxBalance - p.wallet());
            long added = Math.min(amount, room);
            if (added > 0) p.setWallet(p.wallet() + added);
            return added;
        } finally {
            p.lock().unlock();
        }
    }

    /** Débit tout-ou-rien. @return false si le solde est insuffisant (rien n'est modifié). */
    public static boolean debit(PlayerProfile p, long amount) {
        if (amount < 0) return false;
        p.lock().lock();
        try {
            if (p.wallet() < amount) return false;
            p.setWallet(p.wallet() - amount);
            return true;
        } finally {
            p.lock().unlock();
        }
    }

    /**
     * Récompense de fin de duel pour un joueur.
     * <ul>
     *   <li>contre le bot : rien (le bot sert à s'entraîner) ;</li>
     *   <li>duel terminé avant le tour {@link #MIN_TURNS_FOR_REWARD} : rien ;</li>
     *   <li>le perdant qui a abandonné : rien ; match nul : récompense de défaite pour les deux.</li>
     * </ul>
     */
    public static long duelReward(ServerConfig.Economy cfg, boolean won, boolean draw, boolean vsBot, int turns, boolean surrendered) {
        if (vsBot || turns < MIN_TURNS_FOR_REWARD) return 0;
        if (draw) return cfg.lossReward();
        if (won) return cfg.winReward();
        return surrendered ? 0 : cfg.lossReward();
    }

    /** Récompense quotidienne (une fois par jour calendaire du serveur). @return montant crédité (0 si déjà reçue). */
    public static long daily(PlayerProfile p, ServerConfig.Economy cfg, LocalDate today) {
        long day = today.toEpochDay();
        p.lock().lock();
        try {
            if (p.lastDailyRewardDay() == day || cfg.dailyLoginReward() <= 0) return 0;
            p.setLastDailyRewardDay(day);
        } finally {
            p.lock().unlock();
        }
        return credit(p, cfg.dailyLoginReward(), cfg.maxBalance());
    }
}
