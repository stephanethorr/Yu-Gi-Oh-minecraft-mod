package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Duels aléatoires centrés sur les cartes du lot F (SHSP). */
class ShspFFuzzTest {
    static final String[] MAIN = {"Secret Sect Druid Wid", "Secret Sect Druid Dru", "Baby Raccoon Ponpoko", "Baby Raccoon Tantan",
            "Return of the Monarchs", "Sacred Serpent's Wake", "Genomix Fighter", "Sylvan Snapdrassinagon", "Sylvan Bladefender",
            "Pumprincess the Princess of Ghosts", "Secret Sanctuary of the Spellcasters", "Granmarg the Mega Monarch",
            "Survival of the Fittest", "Grisaille Prison", "Intrigue Shield", "Zaborg the Thunder Monarch", "Caius the Shadow Monarch",
            "Summoned Skull", "Two-Headed King Rex", "Dark Magician", "Junk Synchron", "Debris Dragon", "Dark Hole", "Monster Reborn",
            "Mystical Space Typhoon", "Card Destruction", "Mirror Force", "Pot of Greed", "Beaver Warrior", "Kuriboh"};
    static final String[] EXTRA = {"Puralis, the Purple Pyrotile", "Exploder Dragonwing", "Goyo Guardian", "Junk Warrior", "Norito the Moral Leader"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        for (String name : EXTRA) for (int i = 0; i < 2; i++) extra.add(RealDuel.card(name).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.shspf", 400), 5_600_001, ShspFFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Math.min(40, Integer.getInteger("ygocraft.shspf", 400)), 5_610_001, ShspFFuzzTest::deck, true); }
}
