package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur le lot B (JOTL). */
class JotlBFuzzTest {
    static final String[] MAIN = {"World of Prophecy", "Noble Knight Drystan", "Madolche Chickolates", "The Atmosphere",
            "Super Defense Robot Elephan", "Masked Chameleon", "Coach Captain Bearman", "Corrupted Keys", "Traptrix Nepenthes",
            "Cockadoodledoo", "Traptrix Myrmeleo", "Confronting the \"C\"", "Traptrix Atrax", "Sixth Sense",
            "Sargasso the D.D. Battlefield", "Traptrix Trap Hole Nightmare", "Junk Blader", "Bottomless Trap Hole", "Trap Hole",
            "Spellbook of Life", "Spellbook of Secrets", "Spellbook of Power", "Spellbook of Fate", "Spellbook Magician of Prophecy",
            "Noble Arms of Destiny", "Noble Knight Gwalchavad", "Madolche Mewfeuille", "Madolche Messengelato", "Junk Synchron",
            "Gogogo Golem", "Sangan", "Kuriboh", "Battle Fader", "Monster Reborn", "Dark Hole", "Mystical Space Typhoon",
            "Seven Tools of the Bandit", "Jinzo", "Man-Eater Bug", "Gene-Warped Warwolf"};
    static final String[] EXTRA = {"Herald of Pure Light", "Number 39: Utopia", "Gear Gigant X", "Kamionwizard"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        for (String name : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(name).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.jotlb", 300), 5_200_001, JotlBFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Math.min(40, Integer.getInteger("ygocraft.jotlb", 300)), 5_210_001, JotlBFuzzTest::deck, true); }
}
