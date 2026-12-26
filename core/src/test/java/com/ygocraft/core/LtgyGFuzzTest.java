package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Fuzz de bots sur les cartes du lot G (LTGY). */
class LtgyGFuzzTest {
    private static final String[] CARDS = {"Radius, the Half-Moon Dragon", "Parsec, the Interstellar Dragon", "Harpie Channeler", "Windrose the Elemental Lord",
            "Redox, Dragon Ruler of Boulders", "Tidal, Dragon Ruler of Waterfalls", "Blaster, Dragon Ruler of Infernos", "Tempest, Dragon Ruler of Storms",
            "Hysteric Sign", "Dragoncarnation", "Reactan, Dragon Ruler of Pebbles", "Stream, Dragon Ruler of Droplets", "Burner, Dragon Ruler of Sparks",
            "Lightning, Dragon Ruler of Drafts", "Pinpoint Guard", "Risebell the Star Adjuster", "Gash the Dust Lord", "Mind Drain",
            "Harpie Lady", "Elegant Egotist", "Monster Reborn", "Dark Hole", "Raigeki", "Mystical Space Typhoon", "Luster Dragon", "Blue-Eyes White Dragon"};
    private static final String[] EXTRA = {"Gauntlet Launcher", "Harpie's Pet Phantasmal Dragon", "Number 39: Utopia", "Gem-Knight Pearl"};

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(400, 920_011, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
