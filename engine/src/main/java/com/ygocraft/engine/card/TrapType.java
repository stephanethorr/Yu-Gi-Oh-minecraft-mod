package com.ygocraft.engine.card;

public enum TrapType {
    NORMAL, CONTINUOUS, COUNTER;

    public boolean staysOnField() { return this == CONTINUOUS; }
}
