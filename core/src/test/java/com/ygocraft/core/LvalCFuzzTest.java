package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot C (LVAL), dont des Duels en Équipe. */
class LvalCFuzzTest {
    private static final String[] MAIN = {"Necrovalley", "Gravekeeper's Spear Soldier", "Gravekeeper's Spy", "Gravekeeper's Nobleman",
            "Gravekeeper's Ambusher", "Gravekeeper's Shaman", "Gravekeeper's Oracle", "Hidden Temples of Necrovalley",
            "Imperial Tombs of Necrovalley", "Gravekeeper's Heretic", "Gorgonic Ghoul", "Gorgonic Cerberus", "Stone Statue of the Aztecs",
            "Overlay Booster", "Overlay Sentinel", "Tackle Crusader", "Majiosheldon", "Duston Roller", "Red Duston", "Starship Spy Plane",
            "Shared Ride", "Rose Witch", "Summoned Skull", "Sangan", "Mystical Space Typhoon", "Dark Hole", "Raigeki Break",
            "Monster Reborn", "Sogen", "Pot of Greed", "Skill Drain", "Gemini Elf"};
    private static final String[] EXTRA = {"Gorgonic Guardian", "Dragonecro Nethersoul Dragon", "Number 17: Leviathan Dragon",
            "Gagaga Cowboy"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        FocusFuzzTest.run(400, 930_101, LvalCFuzzTest::deck);
    }

    @Test
    void teamDuelsWithTheseCards() {
        FocusFuzzTest.run(40, 930_901, LvalCFuzzTest::deck, true);
    }
}
