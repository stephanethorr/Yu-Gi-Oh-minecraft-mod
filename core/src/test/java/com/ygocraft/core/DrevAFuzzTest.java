package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Bots sur les cartes de DREV, lot A. */
class DrevAFuzzTest {
    private static final String[] MAIN = {"Naturia Mosquito", "Naturia Beans", "Naturia Bamboo Shoot", "Naturia Forest",
            "Landoise's Luminous Moss", "Naturia Pineapple", "Naturia Beetle", "Naturia Rock", "Naturia Guardian", "Naturia Vein",
            "Naturia Antjaw", "Naturia Spiderfang", "Naturia Rosewhip", "Naturia Cosmobeet", "Naturia Dragonfly", "Naturia Sunflower",
            "Naturia Cliff", "Naturia Tulip", "Naturia Horneedle", "Naturia Fruitfly", "Naturia Hydrangea", "Mist Valley Baby Roc",
            "Mist Valley Executor", "Mist Valley Falcon", "Mist Valley Apex Avian", "Miracle's Wake"};
    private static final String[] EXTRA = {"Naturia Beast", "Naturia Barkion", "Naturia Leodrake", "Mist Valley Thunder Lord"};
    private static final String[] OTHER = {"Pot of Greed", "Jar of Greed", "Monster Reborn", "Mystical Space Typhoon", "Raigeki Break",
            "Magic Jammer", "Dark Hole", "Sangan", "Cannon Soldier", "Gemini Elf", "Krebons", "Junk Synchron", "Plaguespreader Zombie"};

    @Test
    void botsPlayNaturiaAndMistValley() {
        FocusFuzzTest.run(100, 990_101, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 28) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
            while (ids.size() < 40) ids.add(RealDuel.card(OTHER[rng.nextInt(OTHER.length)]).id());
            Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
            List<Long> extra = new ArrayList<>();
            for (String n : EXTRA) extra.add(RealDuel.card(n).id());
            return new DuelDeck(ids, extra);
        });
    }
}
