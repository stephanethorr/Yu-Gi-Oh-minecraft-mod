package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Fuzz de bots sur les cartes du lot G (PRIO, DRLG, ZDC1). */
class PrioGFuzzTest {
    private static final String[] CARDS = {"Legendary Knight Timaeus", "The Eye of Timaeus", "Legend of Heart", "Guardian Dreadscythe", "Celestial Sword - Eatos",
            "Reaper Scythe - Dreadscythe", "Guardian Eatos", "Traptrix Dionaea", "Traptrix Myrmeleo", "Trap Hole", "Mecha Phantom Beast O-Lion",
            "Mecha Phantom Beast Coltwing", "Thestalos the Mega Monarch", "Vampire Vamp", "Snow Plow Hustle Rustle", "Carboneddon", "Ra's Disciple",
            "Nopenguin", "Nightmare Penguin", "The Great Emperor Penguin", "Umbral Horror Ghost", "Umbral Horror Ghoul", "Final Fusion", "Mathematician",
            "Escalation of the Monarchs", "Mermaid Shark", "Tripod Fish", "Dark Magician Girl", "Luster Dragon", "Celtic Guardian", "Polymerization",
            "Monster Reborn", "Dark Hole", "Mystical Space Typhoon", "Summoned Skull"};
    private static final String[] EXTRA = {"Dark Magician Girl the Dragon Knight", "Number 39: Utopia", "Gem-Knight Pearl"};

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(500, 930_011, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
