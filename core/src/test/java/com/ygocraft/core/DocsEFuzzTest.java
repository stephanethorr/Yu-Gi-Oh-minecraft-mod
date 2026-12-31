package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot E (DOCS, HSRD), dont des Duels en Équipe. */
class DocsEFuzzTest {
    private static final String[] MAIN = {"Majespecter Cat - Nekomata", "Majespecter Raccoon - Bunbuku", "Majespecter Crow - Yata",
            "Majespecter Fox - Kyubi", "Majespecter Unicorn - Kirin", "Majesty's Pegasus", "Majespecter Storm", "Majespecter Cyclone",
            "Majespecter Tornado", "Majespecter Tempest", "Graydle Slime", "Graydle Alligator", "Graydle Cobra", "Graydle Eagle",
            "Graydle Impact", "Graydle Parasite", "Graydle Split", "Igknight Reload", "Graydle Slime", "Graydle Alligator"};
    private static final String[] FILLER = {"Gruesome Goo", "Water Spirit", "Summoned Skull", "Raigeki Break", "Dark Hole", "Mirror Force",
            "Monster Reborn", "Mystical Space Typhoon", "Celtic Guardian", "Man-Eater Bug", "Pot of Greed", "Book of Moon"};
    private static final String[] EXTRA = {"Graydle Dragon", "Red Wyvern", "Stardust Dragon", "Number 39: Utopia"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 30) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayLotE() {
        FocusFuzzTest.run(400, 963_100, DocsEFuzzTest::deck);
    }

    @Test
    void botsPlayLotEInTagDuels() {
        FocusFuzzTest.run(60, 963_900, DocsEFuzzTest::deck, true);
    }
}
