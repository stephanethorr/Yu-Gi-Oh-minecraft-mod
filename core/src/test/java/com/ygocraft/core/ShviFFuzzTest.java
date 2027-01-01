package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Des bots jouent le lot F de SHVI : aucune erreur moteur, aucun effet proposé puis refusé. */
class ShviFFuzzTest {
    static final String[] FOCUS = {ShviFTest.SHADE, ShviFTest.GAUNT, ShviFTest.TOMB, ShviFTest.VULTURE, ShviFTest.PAIN,
            ShviFTest.STRIX, ShviFTest.SKIP, ShviFTest.COCOON, ShviFTest.CENTI, ShviFTest.WEB, ShviFTest.MATRIX,
            ShviFTest.EMERGENCY, ShviFTest.WIND, ShviFTest.BAD, ShviFTest.SHARP, "Raidraptor - Mimicry Lanius",
            "Raidraptor - Vanishing Lanius", "Man-Eater Bug", "Book of Moon"};
    static final String[] FILLER = {"Beaver Warrior", "Gemini Elf", "Kuriboh", "Ookazi", "Mystical Space Typhoon", "Skill Drain",
            "Call of the Haunted", "Mirror Force"};
    static final String[] EXTRA = {ShviFTest.SCARA, ShviFTest.SCARA, ShviFTest.CORE, ShviFTest.CORE, ShviFTest.RHINO,
            ShviFTest.FALCON, ShviFTest.RISE, ShviFTest.RISE, ShviFTest.BLAZE, ShviFTest.REVO, "Raidraptor - Force Strix"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        while (ids.size() < 32) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        for (String n : EXTRA) extra.add(RealDuel.card(n).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayShviF() {
        FocusFuzzTest.run(100, 61000, ShviFFuzzTest::deck);
    }

    @Test
    void botsPlayShviFInTagDuels() {
        FocusFuzzTest.run(25, 62000, ShviFFuzzTest::deck, true);
    }
}
