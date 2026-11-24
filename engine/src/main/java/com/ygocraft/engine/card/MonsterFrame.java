package com.ygocraft.engine.card;

/** Cadre (frame) d'un monstre. Les cadres « Extra Deck » ne vont jamais dans le Main Deck. */
public enum MonsterFrame {
    NORMAL, EFFECT, RITUAL, FUSION, SYNCHRO, XYZ, PENDULUM, LINK;

    public boolean isExtraDeck() {
        return this == FUSION || this == SYNCHRO || this == XYZ || this == LINK;
    }
}
