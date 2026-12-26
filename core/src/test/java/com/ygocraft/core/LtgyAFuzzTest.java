package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Fuzz de bots sur les cartes du lot A de LTGY. */
class LtgyAFuzzTest {
    private static final String B = "Mecha Phantom Beast ";
    private static final String[] CARDS = {B + "Turtletracer", B + "Megaraptor", B + "Megaraptor", B + "Tetherwolf", B + "Tetherwolf",
            B + "Blackfalcon", B + "Stealthray", B + "Hamstrat", "Scramble!! Scramble!!", "Aerial Recharge", "Aerial Recharge",
            "Do a Barrel Roll", "Five Brothers Explosion", "Duck Fighter", "Memory Loss", "Caligo Claw Crow", "Ganbara Lancer",
            "Magical Undertaker", "Starfish", "Baby Dragon", "Morpho Butterspy", "Swallowtail Butterspy", "Summoned Skull", "Dark Magician",
            "Skilled Dark Magician", "Mystical Space Typhoon", "Dark Hole", "Mirror Force"};
    private static final String[] EXTRA = {B + "Dracossack", "Battlecruiser Dianthus", "Totem Bird", "Photon Alexandra Queen"};

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(400, 930_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
