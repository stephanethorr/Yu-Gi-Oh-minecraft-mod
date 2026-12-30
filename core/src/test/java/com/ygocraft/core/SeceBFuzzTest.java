package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur le lot B de SECE (Ritual Beast, Rune-Eyes, Caius, compteurs, niveaux, Pendules). */
class SeceBFuzzTest {
    static final String[] EXTRA = {"Ritual Beast Ulti-Apelio", "Ritual Beast Ulti-Pettlephin", "Ritual Beast Ulti-Cannahawk",
            "Ritual Beast Ulti-Apelio", "Ritual Beast Ulti-Cannahawk", "Rune-Eyes Pendulum Dragon", "Number 39: Utopia"};
    static final String[] CARDS = {"Spiritual Beast Rampengu", "Ritual Beast Ambush", "Ritual Beast Tamer Lara", "Ritual Beast Tamer Elder",
            "Ritual Beast Tamer Wen", "Spiritual Beast Apelio", "Spiritual Beast Pettlephin", "Spiritual Beast Cannahawk",
            "Ritual Beast's Bond", "Ritual Beast Steeds", "Ritual Beast Tamer Lara", "Spiritual Beast Apelio", "Ritual Beast Tamer Wen",
            "Spiritual Beast Pettlephin", "Caius the Mega Monarch", "Skilled Blue Magician", "Dragoons of Draconia", "Doggy Diver",
            "Soul Strike", "Mischief of the Gnomes", "Thunderclap Skywolf", "Odd-Eyes Pendulum Dragon", "Gaia The Fierce Knight",
            "Stargazer Magician", "Timegazer Magician", "Gemini Elf", "Summoned Skull", "Dark Magician", "Beaver Warrior",
            "Polymerization", "Polymerization", "Monster Reborn", "Foolish Burial", "Pot of Greed", "Dark Hole", "Mirror Force",
            "Macro Cosmos", "Skill Drain", "Book of Moon", "Snatch Steal", "Royal Magical Library", "Sakuretsu Armor"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        for (String x : EXTRA) for (int i = 0; i < 2; i++) extra.add(RealDuel.card(x).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra.subList(0, Math.min(15, extra.size())));
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(250, 6_200_001, SeceBFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(30, 6_210_001, SeceBFuzzTest::deck, true); }
}
