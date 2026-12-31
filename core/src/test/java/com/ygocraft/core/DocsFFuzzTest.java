package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Dimension of Chaos, lot F : duels de bots avec les 18 cartes et leurs partenaires. */
class DocsFFuzzTest {
    private static final String[] MINE = {"Kozmo Strawman", "Kozmoll Wickedwitch", "Kozmo DOG Fighter", "Kozmo Dark Destroyer",
            "Kozmo Lightsword", "Radian, the Multidimensional Kaiju", "Gameciel, the Sea Turtle Kaiju", "Kaiju Capture Mission",
            "The Legendary Fisherman III", "Performage Mirror Conductor", "First-Aid Squad", "Shuffle Reborn", "Toon Barrel Dragon",
            "Red Sprinter", "Painful Escape"};
    private static final String[] PARTNERS = {"The Legendary Fisherman", "Toon World", "Dark Resonator", "Kyoutou Waterfront",
            "Dogoran, the Mad Flame Kaiju", "Kozmo Farmgirl", "Kozmo Goodwitch", "Kozmo Sliprider", "Deskbot 001", "Deskbot 003",
            "Junk Synchron", "Dark Hole", "Raigeki", "Mystical Space Typhoon", "Ookazi", "Mystic Horseman"};
    private static final String[] EXTRA = {"Deskbot Jet", "Old Entity Hastorr", "Goyo Chaser", "Goyo Guardian"};
    private static final String[] FILLER = {"Beaver Warrior", "Battle Ox", "Gemini Elf", "Sangan"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 20) ids.add(RealDuel.card(MINE[rng.nextInt(MINE.length)]).id());
        while (ids.size() < 33) ids.add(RealDuel.card(PARTNERS[rng.nextInt(PARTNERS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayLotFWithoutErrors() {
        FocusFuzzTest.run(400, 81_000, DocsFFuzzTest::deck);
    }

    @Test
    void botsPlayLotFInTagDuels() {
        FocusFuzzTest.run(100, 82_000, DocsFFuzzTest::deck, true);
    }
}
