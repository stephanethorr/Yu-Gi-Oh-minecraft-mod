package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot A de SECE/THSF (Nekroz), dont des Duels en Équipe. */
class SeceAFuzzTest {
    private static final String[] MAIN = {"Dance Princess of the Nekroz", "Nekroz of Gungnir", "Nekroz Cycle", "Shurit, Strategist of the Nekroz",
            "Great Sorcerer of the Nekroz", "Exa, Enforcer of the Nekroz", "Nekroz of Clausolas", "Nekroz of Brionac", "Nekroz of Trishula",
            "Nekroz of Unicore", "Nekroz of Valkyrus", "Nekroz of Catastor", "Nekroz of Decisive Armor", "Nekroz Mirror", "Nekroz Kaleidoscope",
            "Nekroz Cycle", "Nekroz Mirror", "Nekroz Kaleidoscope", "Jigabyte", "Toy Knight", "Level Lifter", "Echo Oscillation", "Parallel Twister",
            "Flash Knight"};
    private static final String[] FILLER = {"Beaver Warrior", "Gemini Elf", "Inari Fire", "Raigeki Break", "Dark Hole", "Mirror Force",
            "Monster Reborn", "Macro Cosmos", "Solemn Judgment", "Mystical Space Typhoon", "Krebons", "Soul Exchange"};
    private static final String[] EXTRA = {"Gaia Knight, the Force of Earth", "Black Rose Dragon", "Stardust Dragon"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 32) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayTheNekroz() {
        FocusFuzzTest.run(500, 940_100, SeceAFuzzTest::deck);
    }

    @Test
    void botsPlayTheNekrozInTagDuels() {
        FocusFuzzTest.run(80, 940_900, SeceAFuzzTest::deck, true);
    }
}
