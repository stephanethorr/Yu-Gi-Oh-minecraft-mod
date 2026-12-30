package com.ygocraft.engine.card;

public enum SpellType {
    NORMAL, QUICK_PLAY, CONTINUOUS, EQUIP, FIELD, RITUAL,
    /** Monstre Pendule en zone Pendule : carte Magie d'aucun autre genre (état de jeu seulement, jamais dans les données). */
    PENDULUM;

    /** Reste sur le terrain après résolution ? */
    public boolean staysOnField() { return this == CONTINUOUS || this == EQUIP || this == FIELD || this == PENDULUM; }
}
