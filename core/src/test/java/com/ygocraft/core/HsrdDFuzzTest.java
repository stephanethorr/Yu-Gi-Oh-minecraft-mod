package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Des bots jouent les cartes HSRD du lot D : aucune erreur moteur. */
class HsrdDFuzzTest {
    static final String[] FOCUS = {"PSY-Framegear Alpha", "PSY-Framegear Beta", "PSY-Framegear Gamma", "PSY-Framegear Delta", "PSY-Framegear Epsilon",
            "PSY-Frame Driver", "PSY-Frame Driver", "PSY-Frame Circuit", "PSY-Frame Overload"};
    static final String[] FILLER = {"PSY-Frame Driver", "Monster Reborn", "Mystical Space Typhoon", "Dark Hole", "Pot of Greed", "Jar of Greed", "Man-Eater Bug",
            "Sangan", "Gemini Elf", "Beaver Warrior", "Kuriboh", "Call of the Haunted", "Compulsory Evacuation Device", "Skill Drain",
            "Torrential Tribute", "Foolish Burial", "Scapegoat", "Magic Jammer"};
    static final String[] EXTRA = {"PSY-Framelord Zeta", "PSY-Framelord Omega"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 26) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlay() {
        FocusFuzzTest.run(300, 19000, HsrdDFuzzTest::deck);
    }

    @Test
    void botsPlayInTagDuels() {
        FocusFuzzTest.run(60, 20000, HsrdDFuzzTest::deck, true);
    }
}
