package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Bots sur les cartes de Duelist Alliance, lot E. */
class DueaEFuzzTest {
    private static final String[] ABYSS = {DueaECardsTest.SCARM, DueaECardsTest.GRAFF, DueaECardsTest.CIR, DueaECardsTest.TRAVELER,
            DueaECardsTest.PRINCE, DueaECardsTest.SERVANT, DueaECardsTest.LADY, DueaECardsTest.KING, "Dark Hole", "Book of Moon"};
    private static final String[] OTHERS = {DueaECardsTest.SLUGGER, DueaECardsTest.ACE, DueaECardsTest.STADIUM, DueaECardsTest.GAIA,
            DueaECardsTest.NINE, "Batteryman AA", DueaECardsTest.BALLOONS, DueaECardsTest.FEAST, DueaECardsTest.DISPEL,
            DueaECardsTest.SPARK, "Gemini Elf", "Mirror Force", "Macro Cosmos", "Skill Drain", "Monster Reborn"};
    private static final String[] COMMON = {"Pot of Greed", "Mystical Space Typhoon", "Summoned Skull", "Kuriboh"};
    private static final String[] EXTRA = {DueaECardsTest.DANTE, DueaECardsTest.VISOR, "Number 39: Utopia"};

    private static DuelDeck deck(java.util.SplittableRandom rng, String[] focus) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 32) ids.add(RealDuel.card(focus[rng.nextInt(focus.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(COMMON[rng.nextInt(COMMON.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayBurningAbyss() { FocusFuzzTest.run(300, 7_105_001, rng -> deck(rng, ABYSS)); }

    @Test
    void botsPlayTheOtherCards() { FocusFuzzTest.run(300, 7_105_401, rng -> deck(rng, OTHERS)); }
}
