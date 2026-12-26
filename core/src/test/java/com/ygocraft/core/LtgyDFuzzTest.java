package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Fuzz de bots sur les cartes du lot D de LTGY. */
class LtgyDFuzzTest {
    private static final String[] CARDS = {"Sharkraken", "Panther Shark", "Eagle Shark", "Mermail Abyssocea", "Legendary Atlantean Tridon", "Abyss-scale of the Mizuchi",
            "Mermail Abyssbalaen", "Green Duston", "Trifortressops", "Tatakawa Knight", "Swords of Burning Light", "Dotedotengu", "Butterspy Protection", "Crane Crane",
            "Mermail Abysslinde", "Mermail Abyssgunde", "Mermail Abysspike", "Mermail Abyssturge", "Mermail Abyssmegalo", "Atlantean Marksman", "Poseidra, the Atlantean Dragon",
            "Aqua Madoor", "Celtic Guardian", "Summoned Skull", "Blue-Eyes White Dragon", "Magic Jammer", "Monster Reborn", "Dark Hole", "Mirror Force", "Change of Heart", "Card Destruction"};
    private static final String[] EXTRA = {"Shark Fortress", "CXyz Skypalace Babylon", "CXyz Comics Hero Legend Arthur", "Skypalace Gangaridai", "Ice Beast Zerofyne", "Comics Hero King Arthur"};
    private static final String[] UNITS = {"Mermail Abyssteus", "Summoned Skull", "Celtic Guardian", "Blackwing - Gale the Whirlwind", "Panther Shark"};

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(400, 926_401, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 30) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
            while (ids.size() < 40) ids.add(RealDuel.card(UNITS[rng.nextInt(UNITS.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
