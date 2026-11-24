package com.ygocraft.engine.card;

import java.util.Set;

/**
 * Statistiques imprimées d'un monstre. {@code atk/def = -1} représente « ? ».
 */
public record MonsterData(MonsterFrame frame, Set<MonsterAbility> abilities, Attribute attribute,
                          MonsterRace race, int level, int atk, int def) {
    public static final int UNKNOWN_STAT = -1;

    public MonsterData {
        abilities = Set.copyOf(abilities);
        if (level < 0 || level > 13) throw new IllegalArgumentException("level " + level);
    }

    public boolean has(MonsterAbility ability) { return abilities.contains(ability); }
}
