package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots sur les cartes du lot D d'ABYR (CBLZ / SDOK). */
class AbyrDFuzzTest {
    private static final String F = "Brotherhood of the Fire Fist - ";

    private static final String[] FISTS = {F + "Hawk", F + "Raven", F + "Gorilla", F + "Bear", F + "Dragon", F + "Snake", F + "Swallow",
            F + "Spirit", "Fire Formation - Tensu", "Fire Formation - Tenki", "Fire Formation - Tensen", "Fire Formation - Tenken",
            "Ultimate Fire Formation - Seito", "Fire Formation - Tensu", "Fire Formation - Tenki", "Mystical Space Typhoon", "Dark Hole"};

    private static final String[] HAZY = {"Hazy Flame Cerbereus", "Hazy Flame Griffin", "Hazy Flame Sphynx", "Hazy Flame Peryton",
            "Hazy Flame Mantikor", "Hazy Flame Hyppogrif", "Hazy Pillar", "Hazy Glory", "Fire King High Avatar Garunix",
            "Fire King Avatar Barong", "Fire King Avatar Kirin", "Onslaught of the Fire Kings", "Circle of the Fire Kings",
            "Dark Hole", "Mirror Force", "Monster Reborn", F + "Spirit"};

    private static final String[] EXTRA = {F + "Tiger King", F + "Lion Emperor", F + "Horse Prince", "Hazy Flame Basiltrice"};

    private static DuelDeck deck(SplittableRandom rng) {
        String[] pool = rng.nextBoolean() ? FISTS : HAZY;
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(pool[rng.nextInt(pool.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(400, 61000, AbyrDFuzzTest::deck);
    }
}
