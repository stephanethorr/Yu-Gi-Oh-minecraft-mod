package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot E (CORE, DRL2), dont des Duels en Équipe. */
class CoreEFuzzTest {
    private static final String[] MAIN = {"Xiangke Magician", "Xiangsheng Magician", "Luster Pendulum, the Dracoslayer", "Igknight Squire",
            "Igknight Crusader", "Igknight Templar", "Igknight Paladin", "Igknight Margrave", "Igknight Gallant", "Igknight Lancer",
            "Igknight Champion", "Ignition Phoenix", "Igknight Burst", "Reverse Reuse", "Double Magical Arm Bind", "Igknight Squire",
            "Luster Pendulum, the Dracoslayer", "Igknight Templar"};
    private static final String[] FILLER = {"Man-Eater Bug", "Magician of Faith", "Breaker the Magical Warrior", "Summoned Skull",
            "Performage Hat Tricker", "Maha Vailo", "Raigeki Break", "Dark Hole", "Mirror Force", "Monster Reborn",
            "Mystical Space Typhoon", "Celtic Guardian"};
    private static final String[] EXTRA = {"Performage Trapeze Magician", "Ignister Prominence, the Blasting Dracoslayer",
            "Number 39: Utopia", "Stardust Dragon"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 30) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayLotE() {
        FocusFuzzTest.run(400, 950_100, CoreEFuzzTest::deck);
    }

    @Test
    void botsPlayLotEInTagDuels() {
        FocusFuzzTest.run(60, 950_900, CoreEFuzzTest::deck, true);
    }
}
