package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Parties de bots sur les cartes du lot B de Duelist Revolution. */
class DrevBFuzzTest {
    @Test
    void randomPlayersWithDrevBNeverBreakTheEngine() {
        String[][] decks = {
                {"Genex Controller", "Genex Controller", "Genex Controller", "Genex Spare", "Genex Recycled", "Genex Furnace", "Genex Gaia",
                        "Genex Turbine", "Genex Doctor", "Genex Solar", "Genex Blastfan", "Genex Army", "R-Genex Turbo", "R-Genex Crusher",
                        "R-Genex Magma", "R-Genex Overseer", "R-Genex Accelerator", "R-Genex Oracle", "R-Genex Ultimum", "Monster Reborn",
                        "Flamvell Grunika", "Flamvell Baby", "Wild Tornado", "Dark Hole", "Jar of Greed"},
                {"Dragunity Dux", "Dragunity Dux", "Dragunity Legionnaire", "Dragunity Legionnaire", "Dragunity Tribus", "Dragunity Darkspear",
                        "Dragunity Darkspear", "Dragunity Phalanx", "Dragunity Phalanx", "Flamvell Grunika", "Flamvell Baby", "Flamvell Firedog",
                        "Wild Tornado", "Wild Tornado", "Jar of Greed", "Monster Reborn", "Harpie's Feather Duster", "Smashing Ground",
                        "Genex Controller", "Genex Turbine", "Genex Army", "Monster Reborn"}};
        String[] extra = {"Thermal Genex", "Geo Genex", "Windmill Genex", "Locomotion R-Genex", "Vindikite R-Genex", "Dragunity Knight - Gae Bulg"};
        FocusFuzzTest.run(100, 705_150, rng -> {
            String[] cards = decks[rng.nextInt(decks.length)];
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(extra).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
