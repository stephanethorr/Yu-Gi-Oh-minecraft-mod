package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur LTGY + NUMH lot B (Battlin' Boxers, Gimmick Puppets, Xyz, détachements, Duel en Équipe). */
class LtgyBFuzzTest {
    static final String[] XYZ = {"Battlin' Boxer Lead Yoke", "Number 105: Battlin' Boxer Star Cestus", "Number C105: Battlin' Boxer Comet Cestus",
            "Number 15: Gimmick Puppet Giant Grinder", "Princess Cologne"};
    static final String[] CARDS = {"Battlin' Boxer Headgeared", "Battlin' Boxer Glassjaw", "Battlin' Boxer Sparrer",
            "Battlin' Boxer Switchitter", "Battlin' Boxer Counterpunch", "Battlin' Boxer Headgeared", "Battlin' Boxer Glassjaw",
            "Battlin' Boxer Switchitter", "Gimmick Puppet Egg Head", "Gimmick Puppet Gear Changer", "Gimmick Puppet Twilight Joker",
            "Gimmick Puppet Scissor Arms", "Gimmick Puppet Nightmare", "Box of Friends", "Puppet Ritual", "Sacred Sword of Seven Stars",
            "Xyz Block", "Little Fairy", "Labyrinth Wall", "Soul Tiger", "Dark Hole", "Monster Reborn", "Raigeki", "Snatch Steal",
            "Skill Drain", "Macro Cosmos", "Fissure", "Call of the Haunted", "Summoned Skull", "Mystical Elf"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        for (String x : XYZ) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(x).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.ltgyb", 400), 4_200_001, LtgyBFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(60, 4_210_001, LtgyBFuzzTest::deck, true); }
}
