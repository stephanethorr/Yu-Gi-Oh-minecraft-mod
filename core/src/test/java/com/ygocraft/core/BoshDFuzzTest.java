package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Des bots jouent les 20 cartes BOSH du lot D : aucune erreur moteur. */
class BoshDFuzzTest {
    static final String[] FOCUS = {"Shiranui Spectralsword", "Shiranui Smith", "Shiranui Spiritmaster", "Shiranui Samurai", "Shiranui Style Synthesis",
            "Shiranui Style Swallow's Slash", "Kozmo Tincan", "Kozmo Soartroopers", "Kozmo Delta Shuttle", "Kozmo Dark Eclipser", "Kozmojo",
            "Gadarla, the Mystery Dust Kaiju", "Jizukiru, the Star Destroying Kaiju", "Interrupted Kaiju Slumber", "Dragonpit Magician",
            "Guiding Ariadne", "Dragon's Bind", "Electromagnetic Turtle"};
    static final String[] FILLER = {"Kozmo Farmgirl", "Kozmo Goodwitch", "Kozmo Sliprider", "Plaguespreader Zombie", "Pyramid Turtle", "Ryu Kokki",
            "Uni-Zombie", "Stargazer Magician", "Blackland Fire Dragon", "Dogoran, the Mad Flame Kaiju", "Kyoutou Waterfront", "Dark Hole",
            "Monster Reborn", "Soul Release", "Solemn Judgment", "Magic Jammer", "Seven Tools of the Bandit", "Mirror Force",
            "Compulsory Evacuation Device", "Call of the Haunted", "Book of Life", "Gemini Elf", "Sangan", "Foolish Burial"};
    static final String[] EXTRA = {"Shiranui Samuraisaga", "Shiranui Shogunsaga", "Stardust Dragon"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 24) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlay() {
        FocusFuzzTest.run(400, 31000, BoshDFuzzTest::deck);
    }

    @Test
    void botsPlayInTagDuels() {
        FocusFuzzTest.run(60, 32000, BoshDFuzzTest::deck, true);
    }
}
