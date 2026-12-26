package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur le lot B (Prophétie, « Spellbook », Madolche, CBLZ) : activations en chaîne, coûts, Xyz, Équipe. */
class AbyrBFuzzTest {
    static final String[] FOCUS = {"Stoic of Prophecy", "Hermit of Prophecy", "Justice of Prophecy", "Emperor of Prophecy", "Fool of Prophecy",
            "Reaper of Prophecy", "Spellbook of Eternity", "Spellbook of Fate", "Spellbook of the Master", "Spellbook of Secrets",
            "Spellbook of Power", "Spellbook Library of the Heliosphere", "Spellbook Library of the Crescent", "Spellbook Star Hall",
            "The Grand Spellbook Tower", "Madolche Cruffssant", "Madolche Marmalmaide", "Madolche Messengelato", "Madolche Ticket",
            "Madolchepalooza", "Madolche Chateau", "Madolche Mewfeuille", "Madolche Puddingcess", "Brushfire Knight", "UFO Turtle",
            "Xyz Double Back", "Quick Booster", "Rush Recklessly", "Spikeshield with Chain", "Unification", "Nimble Angler", "Nimble Manta",
            "Nimble Momonga", "Tannhauser Gate", "Mind Pollutant", "Iron Call", "Cyber Dragon", "Cannon Soldier", "Gearspring Spirit",
            "Chachaka Archer", "Mystical Space Typhoon", "Magic Jammer", "Book of Moon", "Card Destruction", "Change of Heart",
            "Mirror Force", "Kuriboh", "Skill Drain"};
    static final String[] EXTRA = {"Empress of Prophecy", "Madolche Queen Tiaramisu", "Slacker Magician", "Crimson Blader", "Number 39: Utopia"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        for (String x : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(x).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.abyrb", 500), 2_100_001, AbyrBFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Math.min(60, Integer.getInteger("ygocraft.abyrb", 500)), 2_110_001, AbyrBFuzzTest::deck, true); }
}
