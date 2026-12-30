package com.ygocraft.core.economy;

import com.ygocraft.core.config.ServerConfig;
import com.ygocraft.core.duel.BotDifficulty;
import com.ygocraft.core.profile.PlayerProfile;

import java.time.LocalDate;

/**
 * Récompenses d'une victoire contre un DUELLISTE ERRANT (étape 23c) ; les bots d'entraînement ne rapportent rien.
 * Toute victoire compte, même très courte (demandé le 2026-11-26) : le bot n'abandonne jamais, il n'y a donc pas de
 * « victoire arrangée » à craindre ; l'anti-farm est le plafond de victoires récompensées par joueur et par jour,
 * enregistré dans le profil. Une défaite ou un abandon du joueur ne rapporte rien.
 */
public final class BotRewards {
    private BotRewards() {}

    /** Multiplicateur de {@code win_reward} par niveau : Débutant ¼, Confirmé ½, Expert 1, Maître 1,5, Légende 2. */
    static final double[] POINTS = {0.25, 0.5, 1.0, 1.5, 2.0};
    /** Probabilité de gagner aussi un booster scellé. */
    static final double[] BOOSTER = {0.0, 0.05, 0.15, 0.35, 0.5};

    public record Reward(long points, boolean booster) {
        public static final Reward NONE = new Reward(0, false);
        public boolean isNone() { return points == 0 && !booster; }
    }

    /** Ce que rapporte le duel (sans tenir compte du plafond quotidien). @param roll tirage ∈ [0, 1) pour le booster */
    public static Reward forDuel(ServerConfig.Economy eco, BotDifficulty level, boolean won, int turns, boolean surrendered, double roll) {
        if (!won || surrendered) return Reward.NONE;
        int i = level.ordinal();
        return new Reward(Math.round(eco.winReward() * POINTS[i]), roll < BOOSTER[i]);
    }

    public static double boosterChance(BotDifficulty level) { return BOOSTER[level.ordinal()]; }

    /**
     * Réserve une victoire récompensée pour aujourd'hui (sous le verrou du profil). @return false si le plafond
     * quotidien est atteint (rien n'est modifié)
     */
    public static boolean claim(PlayerProfile p, LocalDate today, int dailyCap) {
        long day = today.toEpochDay();
        p.lock().lock();
        try {
            int used = p.botRewardDay() == day ? p.botRewardsToday() : 0;
            if (used >= dailyCap) return false;
            p.setBotRewards(day, used + 1);
            return true;
        } finally {
            p.lock().unlock();
        }
    }
}
