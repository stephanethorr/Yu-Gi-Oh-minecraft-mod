package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur le lot E (ORCS, PRC1, J1004, GAOV). */
class OrcsEFuzzTest {
    static final String[] EXTRA = {"Twin Photon Lizard", "Number C39: Utopia Ray", "Number 39: Utopia", "Number 96: Dark Mist",
            "Wind-Up Carrier Zenmaity", "Wind-Up Arsenal Zenmaioh", "Number 30: Acid Golem of Destruction", "Neo Galaxy-Eyes Photon Dragon",
            "Number 32: Shark Drake", "Photon Strike Bounzer", "Photon Papilloperative", "Number 25: Force Focus", "Number 11: Big Eye",
            "Number 7: Lucky Straight"};
    static final String[] WIND = {"Wind-Up Rat", "Wind-Up Honeybee", "Wind-Up Shark", "Wind-Up Dog", "Wind-Up Knight", "Wind-Up Kitten",
            "Wind-Up Dog", "Wind-Up Shark", "Weights & Zenmaisures", "Zenmailstrom", "Gagaga Girl", "Gagaga Magician", "Gagagabolt",
            "Gagagaguard", "Gogogo Giant", "Gogogo Golem", "Gagaga Gardna", "Galaxy Wave", "Galaxy Storm", "Dark Hole", "Skill Drain",
            "Creature Swap", "Monster Reborn", "Gene-Warped Warwolf", "Wind-Up Soldier"};
    static final String[] PHOTON = {"ZW - Unicorn Spear", "Photon Lizard", "Photon Thrasher", "Photon Crusher", "Photon Leo",
            "Photon Circle", "Photon Wyvern", "Photon Sanctuary", "Photon Current", "Photon Trident", "Galaxy-Eyes Photon Dragon",
            "Polymerization", "Photon Sabre Tiger", "Photon Crusher", "Photon Lizard", "Photon Circle", "Book of Moon", "Cyber Dragon",
            "Solemn Judgment", "Change of Heart", "Mirror Force", "Beaver Warrior", "Gene-Warped Warwolf"};

    static DuelDeck deck(SplittableRandom rng) {
        String[] cards = rng.nextBoolean() ? WIND : PHOTON;
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
        List<String> x = new ArrayList<>(List.of(EXTRA));
        Collections.shuffle(x, new java.util.Random(rng.nextLong()));
        for (String name : x.subList(0, 7)) for (int i = 0; i < 2; i++) extra.add(RealDuel.card(name).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.orcse", 600), 1_200_001, OrcsEFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Math.min(60, Integer.getInteger("ygocraft.orcse", 600)), 1_210_001, OrcsEFuzzTest::deck, true); }
}
