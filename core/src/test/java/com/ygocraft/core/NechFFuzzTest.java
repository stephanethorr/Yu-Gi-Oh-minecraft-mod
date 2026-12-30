package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot F (NECH), dont des Duels en Équipe. */
class NechFFuzzTest {
    private static final String[] MAIN = {NechFTest.RUBIC, NechFTest.ALICH, NechFTest.CALCAB, NechFTest.LAKE, NechFTest.MID,
            NechFTest.KEEPER, NechFTest.JERSEY, NechFTest.CURSED, "Golden Bamboo Sword", "Broken Bamboo Sword", NechFTest.FAWN,
            "Nimble Momonga", NechFTest.SPIDER, NechFTest.SPIDER, "Basic Insect", NechFTest.SCOLD, NechFTest.DENKO, NechFTest.TACTICS,
            "U.A. Mighty Slugger", "Graff, Malebranche of the Burning Abyss", "Rank-Up-Magic Barian's Force", "Monster Reborn",
            "Dark Hole", "Mystical Space Typhoon", "Foolish Burial", "Mirror Force", "Trap Hole", "Beaver Warrior",
            "Celtic Guardian", "Jinzo"};
    private static final String[] EXTRA = {NechFTest.VIRGIL, NechFTest.BEYOND, NechFTest.HOPE, NechFTest.DRAGON, NechFTest.UTOPIA,
            "Number C101: Silent Honor DARK"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        for (String n : EXTRA) for (int i = 0; i < 2; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuels() { FocusFuzzTest.run(300, 960_101, NechFFuzzTest::deck); }

    @Test
    void teamDuels() { FocusFuzzTest.run(40, 960_951, NechFFuzzTest::deck, true); }
}
