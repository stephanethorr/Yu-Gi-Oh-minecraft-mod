package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot F (DRLG / PRIO / SDLI), dont des Duels en Équipe. */
class PrioFFuzzTest {
    private static final String[] MAIN = {"Blackwing - Oroshi the Squall", "Blackwing - Steam the Cloak", "Blackwing - Hurricane the Tornado",
            "Black Sonic", "Black Wing Revenge", "Blackwing - Bora the Spear", "Blackwing - Gale the Whirlwind",
            "Blackwing - Blizzard the Far North", "Minerva, Lightsworn Maiden", "Raiden, Hand of the Lightsworn", "Lightsworn Sanctuary",
            "Garoth, Lightsworn Warrior", "Jain, Lightsworn Paladin", "Ryko, Lightsworn Hunter", "ZS - Vanish Sage", "Hazy Flame Hydra",
            "Hazy Flame Griffin", "Blizzard Thunderbird", "Blizzard Falcon", "Aurora Wing", "Construction Train Signal Red", "Kuribandit",
            "Gate Blocker", "Relay Soul", "Majesty's Fiend", "Dark Magician", "Blue-Eyes White Dragon", "Polymerization", "Dark Hole",
            "Raigeki", "Book of Moon", "Dimensional Prison", "Mirror Force", "Monster Reborn", "Umi", "Magical Citadel of Endymion"};
    private static final String[] EXTRA = {"Amulet Dragon", "Michael, the Arch-Lightsworn", "Cairngorgon, Antiluminescent Knight",
            "Phantom Fortress Enterblathnir", "Hazy Flame Basiltrice", "Blackwing Armed Wing", "Blackwing Armor Master",
            "Ally of Justice Catastor", "Number 39: Utopia"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 2; i++) if (extra.size() < 15) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        FocusFuzzTest.run(300, 610_301, PrioFFuzzTest::deck);
    }

    @Test
    void teamDuelsWithTheseCards() {
        FocusFuzzTest.run(40, 610_901, PrioFFuzzTest::deck, true);
    }
}
