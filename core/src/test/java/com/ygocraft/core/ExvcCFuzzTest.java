package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz du lot C de EXVC : ses cartes, des Synchros et de quoi les détruire / cibler. */
class ExvcCFuzzTest {
    private static final String[] MINE = {"Force Resonator", "Clock Resonator", "Blackwing - Hillen the Tengu-wind",
            "Blackwing - Kogarashi the Wanderer", "Elder of the Six Samurai", "Shien's Advisor", "Gladiator Beast Tygerius",
            "Scarlet Security", "Red Dragon Vase", "Resonator Call", "Resonant Destruction", "Shien's Dojo", "Red Carpet",
            "Six Style - Dual Wield", "Gladiator Taming", "Blackwing - Jin the Rain Shadow", "Blue Rose Dragon",
            "Blackwing - Kochi the Daybreak", "Blackwing - Jetstream the Blue Sky", "Blackwing - Zephyros the Elite",
            "Black Feather Beacon", "Black Return", "Axe Dragonute", "Localized Tornado"};
    private static final String[] MATES = {"Dark Resonator", "Plaguespreader Zombie", "The Six Samurai - Irou", "The Six Samurai - Yaichi",
            "Gladiator Beast Laquari", "Gladiator Beast Bestiari", "Blackwing - Bora the Spear", "Blackwing - Gale the Whirlwind",
            "Monster Reborn", "Dark Hole", "Hinotama", "Raigeki Break", "Mirror Force", "Torrential Tribute", "Smashing Ground",
            "Mystical Space Typhoon", "Gemini Elf", "Beaver Warrior"};
    private static final String[] EXTRA = {"Gladiator Beast Essedarii", "Gladiator Beast Gyzarus", "Red Dragon Archfiend",
            "Black Rose Dragon", "Stardust Dragon", "Junk Warrior", "Magical Android", "Gaia Knight, the Force of Earth"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> main = new ArrayList<>(), extra = new ArrayList<>();
        for (String n : MINE) main.add(RealDuel.card(n).id());
        while (main.size() < 40) main.add(RealDuel.card(MATES[rng.nextInt(MATES.length)]).id());
        Collections.shuffle(main, new java.util.Random(rng.nextLong()));
        for (String n : EXTRA) extra.add(RealDuel.card(n).id());
        return new DuelDeck(main, extra);
    }

    @Test
    void randomDuelsWithExvcLotC() {
        FocusFuzzTest.run(Integer.getInteger("ygocraft.fuzz", 400), 90_000L, ExvcCFuzzTest::deck);
    }
}
