package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Fuzz de bots sur les cartes du lot G (WSUP, CROS). */
class WsupGFuzzTest {
    private static final String[] CARDS = {"Galaxy-Eyes Cloudragon", "Galaxy Soldier", "Photon Stream of Destruction", "Tachyon Transmigration",
            "Galaxy-Eyes Photon Dragon", "Battlin' Boxer Switchitter", "Battlin' Boxer Glassjaw", "Heroic Challenger - Assault Halberd",
            "Heroic Challenger - Thousand Blades", "Heroic Challenger - Double Lance", "Star Seraph Scepter", "Star Seraph Scale",
            "Star Seraph Sovereignty", "Star Seraph Scout", "Numeral Hunter", "The Door of Destiny", "Galaxy Cyclone", "Axe of Despair",
            "Monster Reborn", "Dark Hole", "Polymerization", "Mystical Space Typhoon", "Summoned Skull", "Luster Dragon", "Raigeki"};
    private static final String[] EXTRA = {"Number 79: Battlin' Boxer Nova Kaiser", "Number 86: Heroic Champion - Rhongomyniad", "Number F0: Utopic Future",
            "Tellarknight Ptolemaeus", "Number S39: Utopia Prime", "Galaxy-Eyes Full Armor Photon Dragon", "Number 39: Utopia", "Gem-Knight Pearl",
            "Neo Galaxy-Eyes Photon Dragon", "Stellarknight Delteros", "Number 107: Galaxy-Eyes Tachyon Dragon"};

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(250, 930_022, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
