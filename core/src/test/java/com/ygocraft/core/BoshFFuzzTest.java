package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur le lot F (BOSH + WIRA). */
class BoshFFuzzTest {
    static final String[] XYZ = {"Super Quantal Mech Beast Grampulse", "Super Quantal Mech Beast Aeroboros", "Super Quantal Mech Beast Magnaliger",
            "Super Quantal Mech King Great Magnus", "Superheavy Samurai Beast Kyubi"};
    static final String[] LOT = {"Superheavy Samurai Magnet", "Superheavy Samurai Prepped Defense", "Superheavy Samurai General Jade",
            "Superheavy Samurai General Coral", "Twilight Ninja Shingetsu", "Twilight Ninja Nichirin, the Chunin",
            "Twilight Ninja Getsuga, the Shogun", "Super Quantum Red Layer", "Super Quantum Green Layer", "Super Quantum Blue Layer",
            "Super Quantal Fairy Alphan", "Super Quantal Mech Ship Magnacarrier", "Super Quantal Mech Sword - Magnaslayer",
            "Solemn Strike", "Twin Twisters"};
    static final String[] HELPERS = {"Superheavy Samurai Flutist", "Superheavy Samurai Kabuto", "Strike Ninja", "White Ninja",
            "Gemini Elf", "Dark Hole", "Mystical Space Typhoon", "Book of Moon", "Monster Reborn", "Skill Drain", "Pot of Greed",
            "Call of the Haunted", "Cyber Dragon", "Creature Swap", "Macro Cosmos"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        while (ids.size() < 28) ids.add(RealDuel.card(LOT[rng.nextInt(LOT.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(HELPERS[rng.nextInt(HELPERS.length)]).id());
        for (int i = 0; i < 12; i++) extra.add(RealDuel.card(XYZ[rng.nextInt(XYZ.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.boshf", 500), 6_200_001, BoshFFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Math.min(60, Integer.getInteger("ygocraft.boshf", 500)), 6_210_001, BoshFFuzzTest::deck, true); }
}
