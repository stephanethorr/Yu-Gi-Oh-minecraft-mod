package com.ygocraft.engine.summon;

/**
 * Types d'invocation. NORMAL/TRIBUTE/SET consomment l'Invocation Normale du tour ;
 * FLIP et SPECIAL non. FUSION et RITUAL sont des sous-types d'Invocation Spéciale.
 */
public enum SummonType {
    NORMAL, TRIBUTE, SET, FLIP, SPECIAL, FUSION, RITUAL;

    public boolean usesNormalSummon() { return this == NORMAL || this == TRIBUTE || this == SET; }
    public boolean isSpecial() { return this == SPECIAL || this == FUSION || this == RITUAL; }
}
