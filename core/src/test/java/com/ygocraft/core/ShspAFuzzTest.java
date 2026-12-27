package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Shadow Specters, lot A : bots avec les cartes du lot et leurs partenaires. */
class ShspAFuzzTest {
    static final String[] FOCUS = {"Ghostrick Ghoul", "Ghostrick Lantern", "Ghostrick Specter", "Ghostrick Witch",
            "Ghostrick Yuki-onna", "Ghostrick Jiangshi", "Ghostrick Stein", "Ghostrick Mansion", "Ghostrick Vanish",
            "Ghostrick Scare", "Dragard", "Kidmodo Dragon", "Yellow-Bellied Oni", "Sinister Yorishiro", "Pot of Dichotomy"};
    static final String[] FILLER = {"Summoned Skull", "Petit Dragon", "Kuriboh", "Junk Synchron", "Beaver Warrior", "Celtic Guardian",
            "Dark Hole", "Raigeki", "Book of Moon", "Mystical Space Typhoon", "Monster Reborn", "Mirror Force", "Fissure"};
    static final String[] EXTRA = {"Ghostrick Alucard", "Ghostrick Alucard", "Ghostrick Alucard", "Giganticastle", "Giganticastle"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 30) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
    }

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(400, 27000, ShspAFuzzTest::deck);
    }

    @Test
    void botsPlayTheLotInTeams() {
        FocusFuzzTest.run(100, 27500, ShspAFuzzTest::deck, true);
    }
}
