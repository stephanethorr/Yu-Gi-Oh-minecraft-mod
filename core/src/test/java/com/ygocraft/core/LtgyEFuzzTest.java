package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur le lot E (LTGY, NUMH, YZ03, YS13P). */
class LtgyEFuzzTest {
    static final String[] EXTRA = {"Number 107: Galaxy-Eyes Tachyon Dragon", "Number 69: Heraldry Crest", "Number 22: Zombiestein",
            "Number C39: Utopia Ray V", "Number 54: Lion Heart", "Number 44: Sky Pegasus", "Number 49: Fortune Tune",
            "Number 57: Tri-Head Dust Dragon", "Number 63: Shamoji Soldier", "Number 74: Master of Blades", "Number 85: Crazy Box",
            "Number 87: Queen of the Night", "Number 39: Utopia", "Number 17: Leviathan Dragon", "Number C39: Utopia Ray"};
    /** Cartes du lot et ce qui nourrit leurs Xyz (Niveaux 1, 3, 4, 5, 7, 8). */
    static final String[] MAIN = {"Rank-Up-Magic Barian's Force", "Rank-Up-Magic Limited Barian's Force", "Number Wall", "ZW - Eagle Claw",
            "Chronomaly Aztec Mask Golem", "Chronomaly Cabrera Trebuchet", "Chronomaly Mud Golem", "Chronomaly Sol Monolith",
            "Chronomaly Pyramid Eye Tablet", "Chronomaly Colossal Head", "Chronomaly Crystal Skull", "Skull Servant", "Petit Moth",
            "Mammoth Graveyard", "Silver Fang", "Curse of Dragon", "Botanical Lion", "Gogogo Golem", "Beaver Warrior",
            "Blue-Eyes White Dragon", "Tri-Horned Dragon", "Dark Magician", "Dark Hole", "Jar of Greed", "Raigeki Break",
            "Book of Moon", "Monster Reborn", "Mirror Force", "Axe of Despair", "Call of the Haunted"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        List<String> x = new ArrayList<>(List.of(EXTRA));
        Collections.shuffle(x, new java.util.Random(rng.nextLong()));
        for (String name : x.subList(0, 7)) for (int i = 0; i < 2; i++) extra.add(RealDuel.card(name).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.ltgye", 500), 1_600_001, LtgyEFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Math.min(60, Integer.getInteger("ygocraft.ltgye", 500)), 1_610_001, LtgyEFuzzTest::deck, true); }
}
