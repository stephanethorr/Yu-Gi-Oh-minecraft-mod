package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur Drl2 lot C. */
class Drl2CFuzzTest {
    static final String[] CARDS = {"Prediction Princess Coinorma","Prediction Princess Petalelf","Prediction Princess Astromorrigan","Prediction Princess Arrowsylph","Prediction Princess Crystaldine","Prediction Princess Tarotrei","Prediction Ritual","Prediction Ritual","Black Cat-astrophe","Aquaactress Tetra","Aquaactress Guppy","Aquaactress Arowana","Aquarium Stage","Aquarium Set","Aquarium Lighting","Aqua Story - Urashima",
            "Gemini Elf", "Blue-Eyes White Dragon", "Man-Eater Bug", "Battle Ox", "Mirror Force", "Raigeki", "Dark Hole",
            "Mystical Space Typhoon", "Skill Drain"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, List.of());
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(300, 8100001, Drl2CFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(40, 8110001, Drl2CFuzzTest::deck, true); }
}
