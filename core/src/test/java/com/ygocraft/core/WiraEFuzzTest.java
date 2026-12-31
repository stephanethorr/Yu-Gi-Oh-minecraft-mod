package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** WIRA / BOSH, lot E : duels de bots avec les 20 cartes et leurs partenaires. */
class WiraEFuzzTest {
    private static final String[] MINE = {"The Phantom Knights of Ancient Cloak", "The Phantom Knights of Silent Boots",
            "The Phantom Knights of Ragged Gloves", "The Phantom Knights of Cloven Helm", "The Phantom Knights of Fragile Armor",
            "Phantom Knights' Spear", "Phantom Knights' Fog Blade", "Phantom Knights' Sword", "Phantom Knights' Wing",
            "Raidraptor - Necro Vulture", "Raidraptor - Last Strix", "Raidraptor - Tribute Lanius", "Raidraptor - Call",
            "Rank-Up-Magic Doom Double Force", "Rank-Up-Magic Soul Shave Force", "Bad Luck Blast", "Forbidden Apocrypha"};
    private static final String[] PARTNERS = {"Raidraptor - Mimicry Lanius", "Raidraptor - Sharp Lanius", "Dark Hole", "Raigeki",
            "Mystical Space Typhoon", "Monster Reborn", "Mirror Force", "Book of Moon", "Gemini Elf", "Polymerization"};
    private static final String[] EXTRA = {"The Phantom Knights of Break Sword", "Raidraptor - Force Strix",
            "Raidraptor - Satellite Cannon Falcon", "Raidraptor - Rise Falcon", "Raidraptor - Revolution Falcon",
            "Blue-Eyes Ultimate Dragon"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 28) ids.add(RealDuel.card(MINE[rng.nextInt(MINE.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(PARTNERS[rng.nextInt(PARTNERS.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayLotEWithoutErrors() {
        FocusFuzzTest.run(300, 81_000, WiraEFuzzTest::deck);
    }

    @Test
    void botsPlayLotEInTagDuels() {
        FocusFuzzTest.run(60, 82_000, WiraEFuzzTest::deck, true);
    }
}
