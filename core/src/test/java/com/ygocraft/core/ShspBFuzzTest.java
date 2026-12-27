package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur SHSP lot B (Bujins, Gémeaux, Esprit, Vivid Knight, Serpillière, Xyz, Synchro, Duel en Équipe). */
class ShspBFuzzTest {
    static final String[] EXTRA = {"Bujintei Kagutsuchi", "Divine Dragon Knight Felgrand", "Stardust Spark Dragon", "Flame Swordsman"};
    static final String[] CARDS = {"Bujin Mikazuchi", "Bujin Yamato", "Bujin Yamato", "Bujingi Crow", "Bujingi Ibis", "Bujingi Boar",
            "Bujingi Centipede", "Bujingi Raven", "Bujin Regalia - The Mirror", "Skelesaurus", "Skelesaurus", "Rasetsu", "Otohime",
            "Knight Day Grepher", "Vivid Knight", "Vivid Knight", "Magicalized Duston Mop", "BIG Win!?", "Gagagatag", "Gagaga Magician",
            "Gagaga Girl", "Red Duston", "Axe of Despair", "Junk Synchron", "Flame Manipulator", "Masaki the Legendary Swordsman",
            "Polymerization", "Dark Hole", "Monster Reborn", "Book of Moon", "Mystical Space Typhoon", "Snatch Steal", "Skill Drain",
            "Macro Cosmos", "Trap Hole", "Call of the Haunted", "Summoned Skull", "Kuriboh"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        for (String x : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(x).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.shspb", 400), 5_300_001, ShspBFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(60, 5_310_001, ShspBFuzzTest::deck, true); }
}
