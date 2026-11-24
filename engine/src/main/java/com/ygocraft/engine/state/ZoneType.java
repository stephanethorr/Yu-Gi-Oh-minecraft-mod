package com.ygocraft.engine.state;

public enum ZoneType {
    DECK, HAND, EXTRA_DECK, MONSTER_ZONE, SPELL_TRAP_ZONE, FIELD_ZONE, GRAVEYARD, BANISHED;

    public boolean isOnField() { return this == MONSTER_ZONE || this == SPELL_TRAP_ZONE || this == FIELD_ZONE; }

    /** Zones dont le contenu face recto est public pour tous (y compris spectateurs). */
    public boolean isPublic() { return this == GRAVEYARD || this == BANISHED; }
}
