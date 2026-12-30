package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot C (SECE), dont des Duels en Équipe. */
class SeceCFuzzTest {
    private static final String[] MAIN = {"Elemental HERO Shadow Mist", "Elemental HERO Shadow Mist", "Elemental HERO Avian",
            "Elemental HERO Burstinatrix", "Elemental HERO Sparkman", "Mask Change", "Mask Change II", "Mask Change II", "Form Change",
            "Mask Charge", "Morphtronic Smartfon", "Morphtronic Celfon", "Zenmaiday", "Wind-Up Soldier", "Absolute King Back Jack",
            "Jar of Greed", "Blaze Accelerator Reload", "Volcanic Shell", "Explossum", "Junk Giant", "Nitro Synchron",
            "Dark Resonator", "Stardust Re-Spark", "Stardust Xiaolong", "Tenacity of the Monarchs", "Return of the Monarchs",
            "Cybernetic Magician", "Peropero Cerperus", "Monster Reborn", "Dark Hole", "Skill Drain", "Gemini Elf",
            "Blue-Eyes White Dragon", "Compulsory Evacuation Device", "Dark Armed Dragon"};
    private static final String[] EXTRA = {"Masked HERO Goka", "Masked HERO Vapor", "Masked HERO Dian", "Masked HERO Koga",
            "Masked HERO Divine Wind", "Masked HERO Dark Law", "Masked HERO Anki", "Contrast HERO Chaos", "Elemental HERO Core",
            "Wind-Up Zenmaines", "Wind-Up Zenmaister", "Dragocytos Corrupted Nethersoul Dragon", "Colossal Fighter",
            "Stardust Spark Dragon"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        return new DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        FocusFuzzTest.run(400, 940_101, SeceCFuzzTest::deck);
    }

    @Test
    void teamDuelsWithTheseCards() {
        FocusFuzzTest.run(40, 940_901, SeceCFuzzTest::deck, true);
    }
}
