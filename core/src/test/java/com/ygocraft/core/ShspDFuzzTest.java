package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur le lot D (SHSP). */
class ShspDFuzzTest {
    static final String[] EXTRA = {"Battlin' Boxer Cheat Commissioner", "Ignoble Knight of High Laundsallyn",
            "Sacred Noble Knight of King Artorigus", "Artorigus, King of the Noble Knights", "Armored Kappa", "Meliae of the Trees",
            "Stardust Dragon"};
    static final String[] MAIN = {"Battlin' Boxer Rib Gardna", "Battlin' Boxer Rabbit Puncher", "Battlin' Boxing Spirits",
            "Battlin' Boxer Headgeared", "Battlin' Boxer Switchitter", "Battlin' Boxer Glassjaw", "Lady of the Lake",
            "Noble Knight Borz", "Noble Knight Artorigus", "Noble Knight Medraut", "Noble Arms - Excaliburn", "Noble Arms - Gallatin",
            "Noble Arms - Caliburn", "Noble Arms - Arfeudutyr", "Noble Arms of Destiny", "Soul Drain Dragon",
            "Marina, Princess of Sunflowers", "Terrene Toothed Tsuchinoko", "Oh Tokenbaum!", "Armed Protector Dragon",
            "Mystic Tomato", "Dandylion", "Scapegoat", "Kuriboh", "Monster Reborn", "Call of the Haunted", "Dark Hole",
            "Heavy Storm", "Mirror Force", "Axe of Despair", "Book of Moon", "Pot of Greed"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        for (String name : EXTRA) for (int i = 0; i < 2; i++) extra.add(RealDuel.card(name).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.shspd", 500), 2_200_001, ShspDFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Math.min(60, Integer.getInteger("ygocraft.shspd", 500)), 2_210_001, ShspDFuzzTest::deck, true); }
}
