package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur le lot D de BP01 (Chevaliers-Gemmes, Laval, Lightray Madoor, Turnabout, Cold Feet). */
class Bp01DFuzzTest {
    static final String[] CARDS = {"Gem-Knight Obsidian", "Gem-Knight Iolite", "Gem-Knight Amber", "Gem-Knight Sardonyx", "Gem-Knight Garnet",
            "Gem-Knight Sapphire", "Gem-Knight Tourmaline", "Gem-Knight Fusion", "Particle Fusion", "Fragment Fusion", "Laval Lakeside Lady",
            "Laval Coatl", "Laval Blaster", "Laval Phlogis", "Laval Miller", "Laval Burner", "Laval Warrior", "Molten Conduction Field",
            "Dustflame Blast", "Lightray Madoor", "Cyber Dragon", "Effect Veiler", "Turnabout", "Cold Feet", "Shine Knight",
            "Mystical Space Typhoon", "Smashing Ground", "Dark Hole", "Book of Moon", "Change of Heart", "Macro Cosmos", "Skill Drain"};
    static final String[] EXTRA = {"Gem-Knight Amethyst", "Gem-Knight Zirconia", "Gem-Knight Pearl", "Lavalval Dragun", "Lavalval Ignis",
            "Lavalval Chain", "Kachi Kochi Dragon"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        for (String x : EXTRA) for (int i = 0; i < 2; i++) extra.add(RealDuel.card(x).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.bp01d", 400), 2_300_001, Bp01DFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Math.min(60, Integer.getInteger("ygocraft.bp01d", 400)), 2_310_001, Bp01DFuzzTest::deck, true); }
}
