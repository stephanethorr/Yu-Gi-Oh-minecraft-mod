package com.ygocraft.engine;

/** Paramètres d'un duel (venant de la config serveur). */
public record DuelConfig(int startingLp, int startingHand, boolean firstPlayerDraws) {
    public static final DuelConfig STANDARD = new DuelConfig(8000, 5, false);
}
