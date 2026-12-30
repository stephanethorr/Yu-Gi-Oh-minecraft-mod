package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur NECH lot C (Peluchimaux, Frourreurs, Shaddoll, Rituels, Duel en Équipe). */
class NechCFuzzTest {
    static final String[] EXTRA = {"Frightfur Bear", "Frightfur Wolf", "El Shaddoll Grysta", "El Shaddoll Shekhinaga", "First of the Dragons"};
    static final String[] CARDS = {"Edge Imp Sabres", "Edge Imp Sabres", "Fluffal Leo", "Fluffal Bear", "Fluffal Bear", "Fluffal Dog", "Fluffal Owl",
            "Fluffal Cat", "Fluffal Rabbit", "Toy Vendor", "El Shaddoll Fusion", "Fusion Reserve", "Fusion Substitute", "Polymerization",
            "The Phantom Knights of Shadow Veil", "Oracle of the Herald", "Herald of Ultimateness", "Gogogo Goram", "Gogogo Golem",
            "Different Dimension Encounter", "Shaddoll Beast", "Inferno", "Summoned Skull", "Beaver Warrior", "Monster Reborn", "Dark Hole",
            "Book of Moon", "Macro Cosmos", "Foolish Burial", "Mystical Space Typhoon", "Skill Drain", "Snatch Steal"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        for (String x : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(x).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.nechc", 400), 6_300_001, NechCFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(60, 6_310_001, NechCFuzzTest::deck, true); }
}
