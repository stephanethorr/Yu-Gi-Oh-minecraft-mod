package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot C (LTGY / NUMH), dont des Duels en Équipe. */
class LtgyCFuzzTest {
    private static final String[] MAIN = {"Brotherhood of the Fire Fist - Wolf", "Brotherhood of the Fire Fist - Leopard",
            "Brotherhood of the Fire Fist - Rhino", "Brotherhood of the Fire Fist - Buffalo", "Brotherhood of the Fire Fist - Coyote",
            "Brotherhood of the Fire Fist - Bear", "Brotherhood of the Fire Fist - Bear", "Brotherhood of the Fire Fist - Snake",
            "Fire Formation - Gyokkou", "Fire Formation - Kaiyo", "Fire Formation - Tenki", "Fire Formation - Tensu", "Fire Formation - Tensen",
            "Fire King Avatar Garunix", "Fire King Avatar Barong", "Torrential Reborn", "Xyz Revenge", "Aurora Wing", "Big Whale",
            "Root Water", "Mad Lobster", "Bite Bug", "Stoic Challenge", "Overlay Capture", "Blue Mountain Butterspy", "Celtic Guardian",
            "Gaia The Fierce Knight", "Chakra", "Resurrection of Chakra", "Dark Hole", "Gemini Elf", "Mirror Force", "Raigeki Break"};
    private static final String[] EXTRA = {"Brotherhood of the Fire Fist - Cardinal", "CXyz Coach Lord Ultimatrainer", "Unformed Void",
            "Gagaga Cowboy", "Number 17: Leviathan Dragon"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        FocusFuzzTest.run(300, 920_301, LtgyCFuzzTest::deck);
    }

    @Test
    void teamDuelsWithTheseCards() {
        FocusFuzzTest.run(40, 920_901, LtgyCFuzzTest::deck, true);
    }
}
