package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Fuzz de bots sur les cartes du lot A de REDU. */
class ReduAFuzzTest {
    private static final String[] CARDS = {"ZW - Phoenix Bow", "Photon Caesar", "Heroic Challenger - Spartan", "Heroic Challenger - War Hammer",
            "Heroic Challenger - Swordshield", "Heroic Challenger - Double Lance", "Chronomaly Mayan Machine", "Chronomaly Colossal Head",
            "Chronomaly Golden Jet", "Chronomaly Crystal Bones", "Chronomaly Crystal Skull", "Chronomaly Moai", "Gagagarevenge",
            "Overlay Regen", "Heroic Chance", "Chronomaly Technology", "Chronomaly Pyramid Eye Tablet", "Galaxy Queen's Light", "Gagagarush",
            "Heroic Retribution Sword", "Stonehenge Methods", "Xyz Soul",
            "Gagaga Magician", "Gagaga Girl", "Perfect Machine King", "Mystical Space Typhoon", "Dark Hole", "Beaver Warrior",
            "Gene-Warped Warwolf", "Wind-Up Kitten", "Summoned Skull"};
    private static final String[] EXTRA = {"Heroic Champion - Excalibur", "Chronomaly Crystal Chrononaut", "Number 33: Chronomaly Machu Mech",
            "Superdimensional Robot Galaxy Destroyer", "Number 6: Chronomaly Atlandis", "Number 39: Utopia", "Number C39: Utopia Ray"};

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(400, 910_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
