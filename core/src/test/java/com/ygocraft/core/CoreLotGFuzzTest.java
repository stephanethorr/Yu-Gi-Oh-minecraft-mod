package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** CORE, lot G : duels de bots avec les 17 cartes et leurs partenaires. */
class CoreLotGFuzzTest {
    private static final String[] MINE = {"Raidraptor - Fuzzy Lanius", "Raidraptor - Singing Lanius", "Infernoid Decatron",
            "Rank-Up-Magic Raptor's Force", "Void Imagination", "Raidraptor - Return", "Raptor's Gust", "Kozmo Farmgirl",
            "Kozmo Goodwitch", "Kozmo Sliprider", "Kozmo Forerunner", "Kozmotown", "Dogoran, the Mad Flame Kaiju",
            "Kumongous, the Sticky String Kaiju", "Kyoutou Waterfront", "Mistaken Arrest"};
    private static final String[] PARTNERS = {"Raidraptor - Mimicry Lanius", "Raidraptor - Sharp Lanius", "Infernoid Onuncu",
            "Infernoid Devyaty", "Infernoid Harmadik", "Infernoid Patrulea", "Kozmo Farmgirl", "Dark Hole", "Mystical Space Typhoon",
            "Monster Reborn", "Terraforming", "Polymerization", "Pot of Greed", "Mirror Force", "Heavy Storm"};
    private static final String[] EXTRA = {"Infernoid Tierra", "Raidraptor - Rise Falcon", "Raidraptor - Blaze Falcon",
            "Raidraptor - Revolution Falcon", "Blue-Eyes Ultimate Dragon"};
    private static final String[] FILLER = {"Beaver Warrior", "Mystic Horseman", "Gemini Elf", "Sangan"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 22) ids.add(RealDuel.card(MINE[rng.nextInt(MINE.length)]).id());
        while (ids.size() < 34) ids.add(RealDuel.card(PARTNERS[rng.nextInt(PARTNERS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayLotGWithoutErrors() {
        FocusFuzzTest.run(250, 71_000, CoreLotGFuzzTest::deck);
    }

    @Test
    void botsPlayLotGInTagDuels() {
        FocusFuzzTest.run(60, 72_000, CoreLotGFuzzTest::deck, true);
    }
}
