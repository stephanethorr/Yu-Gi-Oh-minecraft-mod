package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Fuzz de bots sur les cartes du lot E de SHSP. */
class ShspEFuzzTest {
    private static final String B = "Mecha Phantom Beast ";
    private static final String[] CARDS = {"Mythic Tree Dragon", "Mythic Water Dragon", B + "Sabre Hawk", B + "Kalgriffin", B + "Hamstrat",
            B + "Megaraptor", "White Dragon Wyverburster", "Black Dragon Collapserpent", "Aratama", "Yata-Garasu", "Swarm of Crows",
            "Risebell the Star Psycher", "Numbers Overlay Boost", "Mistake", "Sangan", "Dark Magician", "Blue-Eyes White Dragon",
            "Baby Dragon", "Dark Hole", "Mystical Space Typhoon", "Mirror Force", "Monster Reborn", "Mythic Tree Dragon",
            "Mythic Water Dragon", "Aratama", "White Dragon Wyverburster", "Black Dragon Collapserpent"};
    private static final String[] EXTRA = {"Number C96: Dark Storm", "Number 65: Djinn Buster", "Number C65: King Overfiend",
            "Number 46: Dragluon", "Number 64: Ronin Raccoon Sandayu", "Number 47: Nightmare Shark", "Mira the Star-Bearer",
            "Number 96: Dark Mist", B + "Dracossack"};

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(400, 950_005, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
