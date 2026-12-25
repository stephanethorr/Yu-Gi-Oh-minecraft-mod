package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot C de Duelist Revolution (dont des Duels en Équipe). */
class DrevCFuzzTest {
    private static final String[] MAIN = {"Fabled Raven", "Fabled Lurrie", "Fabled Grimro", "Fabled Gallabas", "Fabled Kushano", "Fabled Urustos",
            "Fabled Krus", "Fabled Topi", "Fabled Soulkius", "Fabled Miztoji", "Fabled Dyf", "Fabled Ashenveil", "Fabled Oltro",
            "Ally of Justice Cyclone Creator", "Ally of Justice Nullfier", "Ally of Justice Searcher", "Ally of Justice Enemy Catcher",
            "Ally of Justice Thunder Armor", "Ally of Justice Cosmic Gateway", "Ally of Justice Reverse Break", "Ally of Justice Unlimiter",
            "Ally of Justice Omni-Weapon", "Ally of Justice Quarantine", "Ally of Justice Cycle Reader", "Liberty at Last!",
            "Shining Angel", "Mystical Elf", "Man-Eater Bug", "Card Destruction", "Dark Hole", "Jar of Greed", "Monster Reborn"};
    private static final String[] EXTRA = {"Fabled Valkyrus", "Fabled Leviathan", "Fabled Ragin", "Ally of Justice Field Marshal",
            "Ally of Justice Decisive Armor"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        FocusFuzzTest.run(90, 910_301, DrevCFuzzTest::deck);
    }

    @Test
    void teamDuelsWithTheseCards() {
        FocusFuzzTest.run(20, 910_901, DrevCFuzzTest::deck, true);
    }
}
