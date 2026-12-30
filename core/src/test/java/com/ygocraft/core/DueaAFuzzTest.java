package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Des bots jouent le lot A de DUEA (Pendules) : aucune erreur moteur. */
class DueaAFuzzTest {
    static final String[] FOCUS = {"Odd-Eyes Dragon", "Stargazer Magician", "Timegazer Magician", "Aether, the Empowering Dragon",
            "Dragon Horn Hunter", "Flash Knight", "Foucault's Cannon", "Odd-Eyes Pendulum Dragon", "Performapal Kaleidoscorp",
            "Performapal Turn Toad", "Hypnosister", "Pendulum Back", "Doomstar Magician", "Stargazer Magician", "Timegazer Magician",
            "Flash Knight"};
    static final String[] FILLER = {"Beaver Warrior", "Gemini Elf", "Summoned Skull", "Kuriboh", "Mystical Space Typhoon", "Dark Hole",
            "Compulsory Evacuation Device", "Monster Reborn", "Heavy Storm", "Solemn Judgment"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 28) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, List.of());
    }

    @Test
    void botsPlayThePendulums() {
        FocusFuzzTest.run(600, 14000, DueaAFuzzTest::deck);
    }

    @Test
    void botsPlayThePendulumsInTagDuels() {
        FocusFuzzTest.run(100, 15000, DueaAFuzzTest::deck, true);
    }
}
