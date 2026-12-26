package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Fuzz de bots sur les cartes du lot H (ABYR, CBLZ, DT07B). */
class AbyrHFuzzTest {
    private static final String[] CARDS = {"Moulinglacia the Elemental Lord", "House Duston", "Pyrorex the Elemental Lord", "Red Duston", "Blackwing - Gladius the Midnight Sun", "Blackwing - Damascus the Polar Night", "D.D. Esper Star Sparrow", "Beast-Warrior Puma", "Ironhammer the Giant", "D.D. Jet Iron", "Sophia, Goddess of Rebirth", "Metallizing Parasite - Soltite", "Xyz Xtreme !!", "Xyz Remora", "Red Dragon Ninja", "Breakthrough Skill", "Message in a Bottle", "Inari Fire", "Gravity Blaster", "Thunder Sea Horse", "Solar Wind Jammer", "Puny Penguin", "Pyrotech Mech - Shiryu", "Star Drawing", "Retort", "Battle Break", "Xyz Dimension Splash", "Grandram", "Leotaur", "Papa-Corn", "Dark Hole", "Nobleman of Extermination", "Polymerization", "Mystical Space Typhoon", "Cyber Dragon", "Solar Flare Dragon", "Penguin Soldier", "Spear Shark", "Double Shark", "Strike Ninja", "Phoenix Beast Gairuda", "Summoned Skull", "Man-Eater Bug", "Umi", "White Night Dragon", "Ice Master", "Marauding Captain"};
    private static final String[] EXTRA = {"Ignition Beast Volcannon", "Gem-Knight Pearl", "Tiras, Keeper of Genesis", "Number 39: Utopia", "Black Ray Lancer", "Baby Tiragon"};

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(400, 920_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
