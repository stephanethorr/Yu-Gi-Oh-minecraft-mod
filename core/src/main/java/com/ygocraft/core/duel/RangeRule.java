package com.ygocraft.core.duel;

/**
 * Règle de proximité des duels au Duel Disk : les deux duellistes doivent rester à moins de {@code maxRange}
 * blocs. Hors de portée → avertissement ; toujours hors de portée après {@code graceTicks} → abandon du joueur
 * qui s'est le plus éloigné du point de départ du duel.
 */
public final class RangeRule {
    private RangeRule() {}

    public enum Verdict { OK, WARN, FORFEIT }

    /**
     * @param distance       distance actuelle entre les duellistes (blocs) ; {@code Double.POSITIVE_INFINITY}
     *                       s'ils ne sont plus dans la même dimension
     * @param outOfRangeSince tick où ils sont sortis de portée, ou -1 s'ils étaient à portée
     */
    public static Verdict evaluate(double distance, int maxRange, long outOfRangeSince, long now, int graceTicks) {
        if (distance <= maxRange) return Verdict.OK;
        if (outOfRangeSince < 0) return Verdict.WARN;
        return now - outOfRangeSince >= graceTicks ? Verdict.FORFEIT : Verdict.WARN;
    }

    /** Secondes restantes avant l'abandon (pour le message d'avertissement). */
    public static int secondsLeft(long outOfRangeSince, long now, int graceTicks) {
        if (outOfRangeSince < 0) return graceTicks / 20;
        return (int) Math.max(0, (graceTicks - (now - outOfRangeSince) + 19) / 20);
    }

    /** Siège (0/1) de celui qui abandonne : le plus éloigné du point de départ du duel. */
    public static int whoLeaves(double distance0FromStart, double distance1FromStart) {
        return distance0FromStart >= distance1FromStart ? 0 : 1;
    }
}
