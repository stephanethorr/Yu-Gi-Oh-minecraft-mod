package com.ygocraft.engine.summon;

import com.ygocraft.engine.card.CardData;

/** Règles d'Invocation/Pose Normale indépendantes de l'état. */
public final class SummonRules {
    private SummonRules() {}

    /** Niveau 1-4 : 0 sacrifice ; 5-6 : 1 ; 7+ : 2. */
    public static int tributesRequired(int level) {
        if (level <= 4) return 0;
        if (level <= 6) return 1;
        return 2;
    }

    /**
     * Un monstre peut-il être Invoqué Normalement / Posé depuis la main ?
     * Les monstres Fusion/Rituel/Extra Deck ne peuvent pas l'être.
     */
    public static boolean canBeNormalSummoned(CardData card) {
        if (!card.isMonster()) return false;
        return switch (card.monster().frame()) {
            case NORMAL, EFFECT, PENDULUM -> true;
            default -> false;
        };
    }
}
