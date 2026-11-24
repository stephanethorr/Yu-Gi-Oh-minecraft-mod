package com.ygocraft.engine.phase;

/** Les 6 phases d'un tour, dans l'ordre officiel. */
public enum Phase {
    DRAW, STANDBY, MAIN1, BATTLE, MAIN2, END;

    public boolean isMain() { return this == MAIN1 || this == MAIN2; }

    /** Phase suivante ; {@code skipBattle} = pas de Battle Phase (ex. 1er tour du 1er joueur). */
    public Phase next(boolean skipBattle) {
        return switch (this) {
            case DRAW -> STANDBY;
            case STANDBY -> MAIN1;
            case MAIN1 -> skipBattle ? END : BATTLE;
            case BATTLE -> MAIN2;
            case MAIN2, END -> END;
        };
    }
}
