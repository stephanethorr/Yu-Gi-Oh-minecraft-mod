package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur YS11 : Invocations Xyz, détachements, contrôle volé, Duel en Équipe. */
class Ys11FuzzTest {
    static final String[] FOCUS = {"Number 39: Utopia", "Gachi Gachi Gantetsu", "Grenosaurus"};
    static final String[] CARDS = {"Xyz Energy", "Xyz Effect", "Reinforced Space", "Blustering Winds", "Harmonic Waves", "Zubaba Knight",
            "Ganbara Knight", "Feedback Warrior", "Speed Bird", "Key Man the Key Warrior", "Tenshin", "Shine Knight", "Marauding Captain",
            "Trident Warrior", "Gene-Warped Warwolf", "Change of Heart", "Snatch Steal", "Dark Hole", "Compulsory Evacuation Device",
            "Book of Moon", "Solemn Judgment", "Skill Drain", "Macro Cosmos", "Creature Swap", "Gene-Warped Warwolf", "Dark Blade"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        for (String x : FOCUS) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(x).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.ys11", 400), 1_100_001, Ys11FuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Math.min(60, Integer.getInteger("ygocraft.ys11", 400)), 1_110_001, Ys11FuzzTest::deck, true); }
}
