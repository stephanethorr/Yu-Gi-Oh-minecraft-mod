package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Bots sur les cartes du lot D de The New Challengers. */
class NechDFuzzTest {
    static final String[] FOCUS = {"Qliphort Scout", "Qliphort Carrier", "Qliphort Helix", "Qliphort Disk", "Qliphort Shell",
            "Apoqliphort Towers", "Saqlifice", "Laser Qlip", "Qlimate Change", "Qlipper Launch", "Herald of Ultimateness",
            "Noble Knight Bedwyr", "Noble Arms - Gallatin", "Lancephorhynchus", "Dododo Driver", "Dododo Buster",
            "Scrounging Goblin", "Draw Muscle", "Celestia", "Lindbloom", "Night Dragolich", "Shining Angel", "Qliphort Scout",
            "Qliphort Carrier", "Qliphort Helix"};
    static final String[] FILLER = {"Beaver Warrior", "Gemini Elf", "Celtic Guardian", "Sangan", "Man-Eater Bug", "Mystical Space Typhoon",
            "Dark Hole", "Monster Reborn", "Compulsory Evacuation Device", "Solemn Judgment", "Book of Moon", "Skill Drain"};
    static final String[] EXTRA = {"Man-Eating Black Shark"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 32) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, List.of(RealDuel.card(EXTRA[0]).id()));
    }

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(600, 24000, NechDFuzzTest::deck);
    }

    @Test
    void botsPlayTheLotInTagDuels() {
        FocusFuzzTest.run(100, 25000, NechDFuzzTest::deck, true);
    }
}
