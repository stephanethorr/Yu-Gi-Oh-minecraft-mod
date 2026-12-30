package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot H de Duelist Alliance (dont des Duels en Équipe). */
class DueaHFuzzTest {
    private static final String[] MAIN = {"Black Luster Soldier - Envoy of the Evening Twilight", "Saffira, Queen of Dragons", "Hymn of Light",
            "Exchange of Night and Day", "Artifact Chakram", "Magical Spring", "Gaia, the Mid-Knight Sun", "Breaker the Dark Magical Warrior",
            "Dogu", "Card Advance", "Typhoon", "Bashing Shield", "Quantum Cat", "Ghosts From the Past",
            "Mystical Elf", "Celtic Guardian", "Dark Grepher", "Kuriboh", "Summoned Skull", "Dark Magician", "Blue-Eyes White Dragon",
            "Junk Synchron", "Dark Hole", "Raigeki", "Mystical Space Typhoon", "Heavy Storm", "Trap Hole", "Mirror Force",
            "Foolish Burial", "Call of the Haunted", "Monster Reborn"};
    private static final String[] EXTRA = {"Ascension Sky Dragon", "Samsara, Dragon of Rebirth", "Stardust Dragon", "Junk Warrior"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuels() { FocusFuzzTest.run(400, 1_930_801, DueaHFuzzTest::deck); }

    @Test
    void teamDuels() { FocusFuzzTest.run(60, 1_931_501, DueaHFuzzTest::deck, true); }
}
