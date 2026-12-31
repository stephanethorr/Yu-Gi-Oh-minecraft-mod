package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot C (DOCS), dont des Duels en Équipe. */
class DocsCFuzzTest {
    private static final String[] MAIN = {"Charging Gaia the Fierce Knight", "Super Soldier Soul", "Beginning Knight", "Beginning Knight",
            "Evening Twilight Knight", "Evening Twilight Knight", "Black Luster Soldier - Super Soldier",
            "Black Luster Soldier - Super Soldier", "Black Luster Soldier", "Super Soldier Ritual", "Super Soldier Ritual",
            "Gateway to Chaos", "Super Soldier Rebirth", "Super Soldier Shield", "Igknight Veteran", "Igknight Squire",
            "Skilled Red Magician", "Terrorking Archfiend", "Pot of The Forbidden", "Limit Overdrive", "Formula Synchron",
            "Ally of Justice Catastor", "Sphere Kuriboh", "Samurai Cavalry of Reptier", "Giant Pairfish", "Magma Dragon",
            "Pendulum Area", "Pendulum Area", "Red-Eyes Black Dragon", "Silver Fang", "Polymerization", "Gaia The Fierce Knight",
            "Monster Reborn", "Dark Hole", "Skill Drain", "Book of Moon", "Pot of Greed", "Shining Angel", "Sangan"};
    private static final String[] EXTRA = {"Beast-Eyes Pendulum Dragon", "Beast-Eyes Pendulum Dragon",
            "Beelzeus of the Diabolic Dragons", "X-Saber Urbellum", "Ally of Justice Catastor", "Formula Synchron"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        return new DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        FocusFuzzTest.run(400, 950_101, DocsCFuzzTest::deck);
    }

    @Test
    void teamDuelsWithTheseCards() {
        FocusFuzzTest.run(40, 950_901, DocsCFuzzTest::deck, true);
    }
}
