package com.ygocraft.engine.state;

/** Positions d'un monstre sur le terrain. Il n'existe pas de « Verso ATK ». */
public enum BattlePosition {
    FACE_UP_ATTACK, FACE_UP_DEFENSE, FACE_DOWN_DEFENSE;

    public boolean isFaceUp() { return this != FACE_DOWN_DEFENSE; }
    public boolean isAttack() { return this == FACE_UP_ATTACK; }
    public boolean isDefense() { return this != FACE_UP_ATTACK; }
}
