package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur Core lot C. */
class CoreCFuzzTest {
    static final String[] CARDS = {"Retaliating \"C\"","Retaliating \"C\"","Risebell the Summoner","Ferret Flames","Balance of Judgment","Extinction on Schedule","Howling Insect","Monster Reborn","Call of the Haunted",
            "Gemini Elf", "Blue-Eyes White Dragon", "Man-Eater Bug", "Battle Ox", "Mirror Force", "Raigeki", "Dark Hole",
            "Mystical Space Typhoon", "Skill Drain"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, List.of());
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(300, 8200001, CoreCFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(40, 8210001, CoreCFuzzTest::deck, true); }
}
