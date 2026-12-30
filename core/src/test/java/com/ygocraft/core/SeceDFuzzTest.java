package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur les 20 cartes du lot D (Infernoid, Yosenju, Pendulum Shift, Double Trappe). */
class SeceDFuzzTest {
    private static final String[] INFERNOID = {"Infernoid Antra", "Infernoid Harmadik", "Infernoid Patrulea", "Infernoid Piaty",
            "Infernoid Seitsemas", "Infernoid Attondel", "Infernoid Onuncu"};
    private static final String[] YOSENJU = {"Yosenju Magat", "Yosenju Tsujik", "Mayosenju Daibak", "Yosenju Misak", "Yosenju Kama 1",
            "Yosenju Kama 2", "Yosenju Kama 3", "Yosenju Shinchu L", "Yosenju Shinchu R", "Yosen Training Grounds", "Yosenjus' Secret Move"};
    private static final String[] MIX = {"Pendulum Shift", "Double Trap Hole", "Monster Reborn", "Call of the Haunted", "Dark Hole",
            "Mystical Space Typhoon", "Heavy Storm", "Torrential Tribute", "Solemn Judgment", "Book of Moon", "Trap Hole",
            "Pot of Greed", "Fissure", "Mirror Force", "Macro Cosmos", "Skill Drain", "Imperial Order"};
    private static final String[] FILLER = {"Beaver Warrior", "Gemini Elf", "Kuriboh", "Sangan"};

    private static DuelDeck deck(SplittableRandom rng, String[] core) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 22) ids.add(RealDuel.card(core[rng.nextInt(core.length)]).id());
        while (ids.size() < 34) ids.add(RealDuel.card(MIX[rng.nextInt(MIX.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, List.of());
    }

    @Test
    void infernoid() { FocusFuzzTest.run(200, 51_000, r -> deck(r, INFERNOID)); }

    @Test
    void yosenju() { FocusFuzzTest.run(200, 52_000, r -> deck(r, YOSENJU)); }

    @Test
    void les_deux_en_duel_en_equipe() {
        FocusFuzzTest.run(60, 53_000, r -> deck(r, r.nextBoolean() ? INFERNOID : YOSENJU), true);
    }
}
