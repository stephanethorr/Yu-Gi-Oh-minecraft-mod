package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** Parties de bots sur les cartes du lot b-docs (Speedroid, Résonateurs, Red Dragon Archfiend). */
class HsrdBFuzzTest {
    private static final String[] MAIN = {"Speedroid Terrortop", "Speedroid Tri-Eyed Dice", "Speedroid Double Yoyo", "Speedroid Razorang",
            "Speedroid Menko", "Speedroid Taketomborg", "Speedroid Ohajikid", "Speedroid Red-Eyed Dice", "Speed Recovery", "Shock Surprise",
            "Dice Roll Battle", "Red Resonator", "Synkron Resonator", "Chain Resonator", "Mirror Resonator", "Red Cocoon"};
    private static final String[] EXTRA = {"Hi-Speedroid Chanbara", "Hot Red Dragon Archfiend Abyss", "Hot Red Dragon Archfiend Bane",
            "Scarlight Red Dragon Archfiend", "Stardust Dragon", "Hi-Speedroid Chanbara", "Scarlight Red Dragon Archfiend", "Stardust Spark Dragon"};
    private static final String[] FILLER = {"Monster Reborn", "Dark Hole", "Mystical Space Typhoon", "Sangan", "Kuriboh", "Red Dragon Archfiend",
            "Junk Synchron", "Summoned Skull", "Torrential Tribute", "Foolish Burial"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (String n : MAIN) { ids.add(RealDuel.card(n).id()); ids.add(RealDuel.card(n).id()); }
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        for (String n : EXTRA) if (extra.size() < 15) extra.add(RealDuel.card(n).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(Integer.getInteger("ygocraft.fuzz", 400), 977L, HsrdBFuzzTest::deck);
    }

    @Test
    void botsPlayTheLotInTagDuels() {
        FocusFuzzTest.run(Integer.getInteger("ygocraft.fuzz", 100), 4177L, HsrdBFuzzTest::deck, true);
    }
}
