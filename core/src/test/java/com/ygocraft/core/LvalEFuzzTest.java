package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur LVAL lot E (Sylvan, Chronomaly, Gimmick Puppet). */
class LvalEFuzzTest {
    static final String[] XYZ = {"Alsei, the Sylvan High Protector", "Number 15: Gimmick Puppet Giant Grinder", "Naturia Barkion", "Scrap Dragon"};
    static final String[] CARDS = {"Sylvan Peaskeeper", "Sylvan Komushroomo", "Sylvan Marshalleaf", "Sylvan Flowerknight", "Sylvan Guardioak",
            "Sylvan Hermitree", "Sylvan Cherubsprout", "Sylvan Mikorange", "Sylvan Peaskeeper", "Sylvan Marshalleaf", "Sylvan Hermitree",
            "Mount Sylvania", "Sylvan Blessing", "Mystic Macrocarpa Seed", "Chronomaly Moai Carrier", "Chronomaly Winged Sphinx",
            "Chronomaly Tula Guardian", "Chronomaly City Babylon", "Chronomaly Gordian Knot", "Gimmick Puppet Dreary Doll",
            "Gimmick Puppet Magnet Doll", "Gimmick Puppet Egg Head", "Junk Puppet", "Monster Reborn", "Dark Hole", "Raigeki", "Snatch Steal",
            "Skill Drain", "Macro Cosmos", "Call of the Haunted", "Beaver Warrior"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        for (String x : XYZ) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(x).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.lvale", 400), 5_200_001, LvalEFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(60, 5_210_001, LvalEFuzzTest::deck, true); }
}
