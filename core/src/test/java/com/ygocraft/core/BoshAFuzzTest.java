package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Des bots jouent le lot A de BOSH : aucune erreur moteur. */
class BoshAFuzzTest {
    static final String[] FOCUS = {"Nobledragon Magician", "Oafdragon Magician", "Sky Iris", "Pendulum Call",
            "Master Pendulum, the Dracoslayer", "Odd-Eyes Gravity Dragon", "Pendulum Storm", "Odd-Eyes Advent", "Pendulum Reborn",
            "Performapal Pendulum Sorcerer", "Timebreaker Magician", "Beacon of White", "Deskbot 007", "Tuning Magician",
            "Black Illusion", "Al-Lumi'raj", "Stargazer Magician", "Timegazer Magician", "Odd-Eyes Pendulum Dragon", "Blue-Eyes White Dragon",
            "Dark Magician", "Bottomless Trap Hole", "Cyber Dragon", "Deskbot 001", "Traptrix Myrmeleo"};
    static final String[] FILLER = {"Beaver Warrior", "Gemini Elf", "Summoned Skull", "Kuriboh", "Mystical Space Typhoon", "Dark Hole",
            "Monster Reborn", "Heavy Storm", "Solemn Judgment", "Pot of Greed"};
    static final String[] EXTRA = {"Odd-Eyes Meteorburst Dragon", "Odd-Eyes Absolute Dragon", "Traptrix Rafflesia",
            "Cyber Dragon Infinity", "Cyber Dragon Nova", "Odd-Eyes Rebellion Dragon"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        while (ids.size() < 30) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        for (String n : EXTRA) extra.add(RealDuel.card(n).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayBoshA() {
        FocusFuzzTest.run(400, 21000, BoshAFuzzTest::deck);
    }

    @Test
    void botsPlayBoshAInTagDuels() {
        FocusFuzzTest.run(80, 22000, BoshAFuzzTest::deck, true);
    }
}
