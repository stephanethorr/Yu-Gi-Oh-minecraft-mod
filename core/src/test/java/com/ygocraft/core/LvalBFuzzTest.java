package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur LVAL lot B (Bujins, Bujintervention, Skill Prisoner, procédures, Xyz, Synchro, Duel en Équipe). */
class LvalBFuzzTest {
    static final String[] EXTRA = {"Bujintei Tsukuyomi", "Tri-Edge Levia", "Mighty Warrior", "Bujintei Kagutsuchi"};
    static final String[] CARDS = {"Bujin Arasuda", "Bujingi Peacock", "Bujingi Swallow", "Bujingi Fox", "Bujingi Hare", "Bujingi Pavo",
            "Bujin Yamato", "Bujin Yamato", "Bujin Mikazuchi", "Bujingi Crane", "Bujinunity", "Bujin Regalia - The Jewel",
            "Bujintervention", "Skill Prisoner", "Interplanetarypurplythorny Beast", "Dynatherium", "Gillagillancer", "Snapdragon",
            "Deep-Space Cruiser IX", "Gorgonic Gargoyle", "Giant Soldier of Stone", "Jinzo", "Junk Synchron", "Sangan",
            "Gene-Warped Warwolf", "Mystical Elf", "Dark End Dragon", "Night Assailant", "Dark Hole", "Raigeki", "Monster Reborn",
            "Compulsory Evacuation Device", "Change of Heart", "Snatch Steal", "Skill Drain", "Macro Cosmos", "Book of Moon",
            "Mystical Space Typhoon", "Kuriboh"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        for (String x : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(x).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.lvalb", 400), 6_200_001, LvalBFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(60, 6_210_001, LvalBFuzzTest::deck, true); }
}
