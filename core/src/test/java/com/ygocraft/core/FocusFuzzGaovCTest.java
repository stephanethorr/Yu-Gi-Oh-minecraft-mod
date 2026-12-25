package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** Fuzz de bots sur les cartes du lot C (GAOV / ORCS). */
class FocusFuzzGaovCTest {
    private static final String[] LOT = {"Hieratic Dragon of Nuit", "Hieratic Dragon of Gebeb", "Hieratic Dragon of Eset",
            "Hieratic Dragon of Nebthet", "Hieratic Dragon of Tefnuit", "Hieratic Dragon of Su", "Hieratic Dragon of Asar",
            "Hieratic Dragon of Sutekh", "Hieratic Seal of Convocation", "Hieratic Seal of Supremacy", "Hieratic Seal of Banishment",
            "Hieratic Seal of Reflection", "Hieratic Seal of the Dragon King", "Hieratic Seal From the Ashes", "Trance Archfiend",
            "The Supremacy Sun", "Eclipse Wyvern", "Beetron", "Shrine of Mist Valley", "Nomadic Force", "Absorbing Jar",
            "Morpho Butterspy", "Spiritual Light Art - Hijiri", "Interplanetarypurplythorny Dragon", "Quick-Span Knight",
            "Divine Dragon Apocralyph", "Night Beam", "Influence Dragon", "Return", "Numen erat Testudo"};
    private static final String[] MATES = {"Alexandrite Dragon", "Blue-Eyes White Dragon", "Luster Dragon", "Basic Insect", "Battle Ox",
            "Dark Hole", "Monster Reborn", "Heavy Storm", "Trap Hole", "Magical Merchant", "Dark Factory of Mass Production"};

    private static DuelDeck deck(java.util.SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) {
            String[] pool = rng.nextInt(3) == 0 ? MATES : LOT;
            ids.add(RealDuel.card(pool[rng.nextInt(pool.length)]).id());
        }
        return new DuelDeck(ids, List.of(RealDuel.card("Hieratic Dragon King of Atum").id(),
                RealDuel.card("Hieratic Sun Dragon Overlord of Heliopolis").id(), RealDuel.card("Magical Android").id()));
    }

    @Test
    void botsPlayTheLot() { FocusFuzzTest.run(300, 910_001, FocusFuzzGaovCTest::deck); }

    @Test
    void botsPlayTheLotInTag() { FocusFuzzTest.run(80, 920_001, FocusFuzzGaovCTest::deck, true); }
}
