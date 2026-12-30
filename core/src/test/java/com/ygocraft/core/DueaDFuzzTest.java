package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot D (DUEA), dont des Duels en Équipe. */
class DueaDFuzzTest {
    private static final String[] MAIN = {DueaDTest.DENEB, DueaDTest.ALTAIR, DueaDTest.VEGA, DueaDTest.ALSAHM, DueaDTest.UNUK,
            DueaDTest.DENEB, DueaDTest.ALTAIR, DueaDTest.VEGA, DueaDTest.ALPHA, DueaDTest.BRIDGE, DueaDTest.WAVE, DueaDTest.NOVA,
            DueaDTest.HEXA, DueaDTest.EATER, DueaDTest.DOCTOR, "Fishborg Launcher", DueaDTest.DJINN, "Black Illusion Ritual",
            "Relinquished", DueaDTest.GAMIL, DueaDTest.HOLE, DueaDTest.SQUAD, "Cyber Dragon", "Dark Magician", "Dark Hole",
            "Mirror Force", "Trap Hole", "Monster Reborn", "Gemini Elf", "Beaver Warrior"};
    private static final String[] EXTRA = {DueaDTest.DELTEROS, DueaDTest.CASTEL};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuels() { FocusFuzzTest.run(300, 640_401, DueaDFuzzTest::deck); }

    @Test
    void teamDuels() { FocusFuzzTest.run(40, 640_951, DueaDFuzzTest::deck, true); }
}
