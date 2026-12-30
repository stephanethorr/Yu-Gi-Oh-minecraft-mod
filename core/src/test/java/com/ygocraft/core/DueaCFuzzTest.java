package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot C (DUEA), dont des Duels en Équipe. */
class DueaCFuzzTest {
    private static final String[] MAIN = {"Suanni, Fire of the Yang Zing", "Bi'an, Earth of the Yang Zing", "Bixi, Water of the Yang Zing",
            "Pulao, Wind of the Yang Zing", "Chiwen, Light of the Yang Zing", "Chiwen, Light of the Yang Zing", "Yang Zing Path",
            "Yang Zing Prana", "Yang Zing Creation", "Yang Zing Unleashed", "Unbreakable Spirit", "Inspiration", "Pop-Up",
            "Sogen", "Ancient Forest", "Dark Hole", "Raigeki Break", "Mirror Force", "Beaver Warrior", "Gemini Elf", "Trap Hole", "Foolish Burial"};
    private static final String[] EXTRA = {"Baxia, Brightness of the Yang Zing", "Cloudcastle", "Pilgrim Reaper", "Stardust Dragon", "Formula Synchron"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        FocusFuzzTest.run(200, 930_301, DueaCFuzzTest::deck);
    }

    @Test
    void teamDuelsWithTheseCards() {
        FocusFuzzTest.run(30, 930_901, DueaCFuzzTest::deck, true);
    }
}
