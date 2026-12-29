package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur PRIO/DRLG lot C. */
class PrioCFuzzTest {
    static final String[] EXTRA = {"Bujinki Amaterasu", "Gladiator Beast Nerokius", "Number 39: Utopia", "Pair Cycroid",
            "Sacred Noble Knight of King Artorigus", "Artorigus, King of the Noble Knights", "Ignoble Knight of High Laundsallyn", "Bujintei Susanowo"};
    static final String[] CARDS = {"Bujin Hirume", "Bujin Yamato", "Bujin Mikazuchi", "Bujingi Sinyou", "Bujingi Sinyou", "Bujincident",
            "Gladiator Beast Augustus", "Gladiator Beast Laquari", "Gladiator Beast Bestiari", "Gladiator Beast Darius",
            "Noble Knight Brothers", "Noble Knight Eachtar", "Noble Knight Gawayn", "Noble Knight Medraut", "Noble Knight Peredur",
            "Noble Knight Artorigus", "Noble Knight Drystan", "Noble Knights of the Round Table", "Avalon", "Noble Arms - Arfeudutyr",
            "Noble Arms - Caliburn", "Ignoble Knight of Black Laundsallyn", "Shogi Knight", "Heliosphere Dragon", "Blue-Eyes White Dragon",
            "Beautunaful Princess", "Forbidden Scripture", "Hundred-Footed Horror", "Rising Sun Slash", "Ayers Rock Sunrise",
            "Behemoth the King of All Animals", "Harpie Lady", "Guarded Treasure", "Mirror Force", "Raigeki", "Dark Hole",
            "Monster Reborn", "Call of the Haunted", "Skill Drain", "Gemini Elf", "Steamroid", "Polymerization"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        for (String x : EXTRA) for (int i = 0; i < 2; i++) extra.add(RealDuel.card(x).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra.subList(0, 15));
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.prioc", 300), 7_300_001, PrioCFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(40, 7_310_001, PrioCFuzzTest::deck, true); }
}
