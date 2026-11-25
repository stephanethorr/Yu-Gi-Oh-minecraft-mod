package com.ygocraft.engine.summon;

/**
 * Types d'invocation. NORMAL/TRIBUTE/SET consomment l'Invocation Normale du tour ;
 * FLIP et les autres non. FUSION, RITUAL, SYNCHRO, XYZ, PENDULUM et LINK sont des Invocations Spéciales.
 */
public enum SummonType {
    NORMAL, TRIBUTE, SET, FLIP, SPECIAL, FUSION, RITUAL, SYNCHRO, XYZ, PENDULUM, LINK;

    public boolean usesNormalSummon() { return this == NORMAL || this == TRIBUTE || this == SET; }
    public boolean isSpecial() { return !usesNormalSummon() && this != FLIP; }
}
