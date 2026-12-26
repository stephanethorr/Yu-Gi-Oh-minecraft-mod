package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Fuzz de bots sur les cartes du lot C de JOTL. */
class JotlCFuzzTest {
    private static final String B = "Mecha Phantom Beast ";
    private static final String F = "Brotherhood of the Fire Fist - ";
    private static final String[] CARDS = {B + "Warbluran", B + "Warbluran", B + "Blue Impala", B + "Blue Impala", B + "Coltwing",
            B + "Harrliard", B + "Aerosguin", "Vertical Landing", "Sonic Boom", "Sonic Boom", F + "Boar", F + "Boar", F + "Caribou",
            F + "Rooster", F + "Dragon", F + "Spirit", "Fire Formation - Yoko", "Fire Formation - Tenki", "Fire Formation - Tensu",
            "Star Seraph Sword", "Star Seraph Sage", "Star Seraph Scout", "Umbral Horror Ghoul", "Umbral Horror Will o' the Wisp",
            "Shapesister", "Silver's Cry", "Blue-Eyes White Dragon", "Monster Reborn", "Dark Hole", "Mirror Force"};
    private static final String[] EXTRA = {B + "Concoruda", F + "Kirin", F + "Horse Prince", B + "Dracossack"};

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(400, 930_003, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
