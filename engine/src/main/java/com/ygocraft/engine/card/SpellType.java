package com.ygocraft.engine.card;

public enum SpellType {
    NORMAL, QUICK_PLAY, CONTINUOUS, EQUIP, FIELD, RITUAL;

    /** Reste sur le terrain après résolution ? */
    public boolean staysOnField() { return this == CONTINUOUS || this == EQUIP || this == FIELD; }
}
