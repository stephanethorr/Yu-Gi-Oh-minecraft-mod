package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Des bots jouent les 20 cartes du lot B BOSH : aucune erreur moteur. */
class BoshBFuzzTest {
    static final String[] FOCUS = {BoshBTest.EHTHER, BoshBTest.EREBUS, BoshBTest.EIDOS, BoshBTest.EDEA, BoshBTest.LUCIUS,
            BoshBTest.MITHRA, BoshBTest.LANDROBE, BoshBTest.BERLINETH, BoshBTest.GARUM, BoshBTest.PANTHEISM, BoshBTest.DOMAIN,
            BoshBTest.PRIME, BoshBTest.TENACITY, BoshBTest.STORM, BoshBTest.NEPTA, BoshBTest.DRAGOONS, "Atlantean Heavy Infantry",
            BoshBTest.PULSE, BoshBTest.WING, BoshBTest.DORIADO, BoshBTest.RENEWAL, BoshBTest.PROVIDENCE, BoshBTest.BOOBY,
            BoshBTest.RELEVEL, "Speedroid Terrortop", "Skill Drain"};
    static final String[] FILLER = {"Beaver Warrior", "Summoned Skull", "Dark Magician", "Mystic Horseman", "7 Colored Fish",
            "Flame Cerebrus", "Harpie Lady", "Dark Hole", "Monster Reborn", "Mystical Space Typhoon", "Call of the Haunted", "Macro Cosmos"};
    static final String[] EXTRA = {"Junk Warrior", "Flame Swordsman"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 30) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayBoshB() {
        FocusFuzzTest.run(500, 61000, BoshBFuzzTest::deck);
    }

    @Test
    void botsPlayBoshBInTagDuels() {
        FocusFuzzTest.run(100, 62000, BoshBFuzzTest::deck, true);
    }
}
