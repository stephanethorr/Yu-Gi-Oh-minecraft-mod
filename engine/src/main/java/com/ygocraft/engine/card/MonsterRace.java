package com.ygocraft.engine.card;

import java.util.Locale;

/** Type de monstre (Dragon, Guerrier…). */
public enum MonsterRace {
    AQUA, BEAST, BEAST_WARRIOR, CREATOR_GOD, CYBERSE, DINOSAUR, DIVINE_BEAST, DRAGON, FAIRY, FIEND,
    FISH, ILLUSION, INSECT, MACHINE, PLANT, PSYCHIC, PYRO, REPTILE, ROCK, SEA_SERPENT, SPELLCASTER,
    THUNDER, WARRIOR, WINGED_BEAST, WYRM, ZOMBIE;

    /** Accepte "Beast-Warrior", "beast_warrior", "Winged Beast"… */
    public static MonsterRace parse(String raw) {
        return valueOf(raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_'));
    }
}
