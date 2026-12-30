package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur le lot B de WSUP (Musique, Peluchimaux, Lutins Tranchants, Frourreurs). */
class WsupBFuzzTest {
    static final String[] EXTRA = {"Schuberta the Melodious Maestra", "Bloom Diva the Melodious Choir", "Frightfur Leo",
            "Frightfur Sheep", "Frightfur Chimera", "Frightfur Leo", "Frightfur Sheep"};
    static final String[] CARDS = {"Soprano the Melodious Songstress", "Fluffal Sheep", "Edge Imp Saw", "Edge Imp Chain",
            "Edge Imp Tomahawk", "Edge Imp Frightfuloid", "Frightfur Factory", "Suture Rebirth", "Frightfur Fusion",
            "Melodious Illusion", "Fluffal Crane", "Designer Frightfur", "Xyz-Raypierce", "Battlin' Boxer Shadow",
            "Earthshattering Event", "Frightfur Fusion", "Polymerization", "Polymerization", "Fluffal Dog", "Fluffal Bear",
            "Fluffal Owl", "Edge Imp Saw", "Edge Imp Chain", "Aria the Melodious Diva", "Sonata the Melodious Diva",
            "Soprano the Melodious Songstress", "Battlin' Boxer Lead Yoke", "Battlin' Boxer Switchitter", "Unmasked Dragon",
            "Blue-Eyes White Dragon", "Beaver Warrior", "Gemini Elf", "Monster Reborn", "Foolish Burial", "Pot of Greed",
            "Dark Hole", "Mirror Force", "Macro Cosmos", "Skill Drain", "Mystical Space Typhoon", "Book of Moon", "Snatch Steal"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        for (String x : EXTRA) extra.add(RealDuel.card(x).id());
        extra.add(RealDuel.card("Battlin' Boxer Lead Yoke").id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(300, 7_200_001, WsupBFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(40, 7_210_001, WsupBFuzzTest::deck, true); }
}
