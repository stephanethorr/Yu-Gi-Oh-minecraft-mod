package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot C (SHSP), dont des Duels en Équipe. */
class ShspCFuzzTest {
    private static final String[] MAIN = {"Malicevorous Spoon", "Malicevorous Fork", "Malicevorous Fork", "Malicevorous Knife",
            "Vampire Sorcerer", "Shadow Vampire", "Vampire Grace", "Vampire Hunter", "Vampire Takeover", "Vampire Duke", "Vampire Kingdom",
            "Archfiend Giant", "Archfiend Commander", "Blue Duston", "Swords at Dawn", "Chow Chow Chan", "Chain Ignition", "Burst Rebirth",
            "Axe of Despair", "United We Stand", "Dark Hole", "Mirror Force", "Torrential Tribute", "Raigeki Break", "Summoned Skull",
            "Gemini Elf", "Celtic Guardian", "Sakuretsu Armor", "Celestial Wolf Lord, Blue Sirius"};
    private static final String[] EXTRA = {"Crimson Knight Vampire Bram", "Celestial Wolf Lord, Blue Sirius", "Gagaga Cowboy"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) {
            String n = MAIN[rng.nextInt(MAIN.length)];
            if (!n.startsWith("Celestial")) ids.add(RealDuel.card(n).id());
        }
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        FocusFuzzTest.run(300, 640_301, ShspCFuzzTest::deck);
    }

    @Test
    void teamDuelsWithTheseCards() {
        FocusFuzzTest.run(40, 640_901, ShspCFuzzTest::deck, true);
    }
}
