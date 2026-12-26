package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur le lot E (JOTL). */
class JotlEFuzzTest {
    static final String[] EXTRA = {"Number C39: Utopia Ray Victory", "Number 102: Star Seraph Sentry", "Number 66: Master Key Beetle",
            "Number 104: Masquerade", "Number C104: Umbral Horror Masquerade", "Number 106: Giant Hand", "Number C39: Utopia Ray V",
            "Number 39: Utopia", "Number C39: Utopia Ray", "Number 17: Leviathan Dragon"};
    static final String[] MAIN = {"DZW - Chimera Clad", "DZW - Chimera Clad", "V Salamander", "V Salamander", "Xyz Agent",
            "Rank-Up-Magic Numeron Force", "Xyz Reception", "Xyz Revenge Shuffle", "Xyz Reversal", "Xyz Encore", "Fencing Fire Ferret",
            "Talaya, Princess of Cherry Blossoms", "The Calibrator", "Reverse Glasses", "Botanical Lion", "Gogogo Golem",
            "Beaver Warrior", "Curse of Dragon", "Petit Moth", "Skull Servant", "Mammoth Graveyard", "Dark Hole", "Heavy Storm",
            "Raigeki Break", "Book of Moon", "Monster Reborn", "Mirror Force", "Call of the Haunted", "Jar of Greed"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        List<String> x = new ArrayList<>(List.of(EXTRA));
        Collections.shuffle(x, new java.util.Random(rng.nextLong()));
        for (String name : x.subList(0, 7)) for (int i = 0; i < 2; i++) extra.add(RealDuel.card(name).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.jotle", 500), 1_700_001, JotlEFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Math.min(60, Integer.getInteger("ygocraft.jotle", 500)), 1_710_001, JotlEFuzzTest::deck, true); }
}
