package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Fuzz de bots sur les cartes du lot D de LVAL. */
class LvalDFuzzTest {
    private static final String[] CARDS = {"Cyber Dragon Core", "Cyber Dragon Drei", "Cyber Repair Plant", "Cyber Network", "Xyz Avenger", "Nikitama", "Sirenorca",
            "Gorgonic Golem", "Silent Wobby", "Chirubimé, Princess of Autumn Leaves", "Xyz Override", "Big Belly Knight", "Ghost of a Grudge",
            "Cyber Dragon", "Cyber Dragon", "Aratama", "Panther Shark", "Harpie Lady", "Umi", "Rank-Up-Magic Numeron Force",
            "Monster Reborn", "Dark Hole", "Mirror Force", "Mystical Space Typhoon", "Book of Moon", "Raigeki", "Card Destruction"};
    private static final String[] EXTRA = {"Cyber Dragon Nova", "Cyber Twin Dragon", "Cyber End Dragon", "Ancient Pixie Dragon", "Beelze of the Diabolic Dragons",
            "Leo, the Keeper of the Sacred Tree", "Number C88: Gimmick Puppet Disaster Leo", "Number C15: Gimmick Puppet Giant Hunter", "Number 39: Utopia",
            "Number 88: Gimmick Puppet of Leo", "Grenosaurus"};
    private static final String[] UNITS = {"Cyber Dragon", "Summoned Skull", "Celtic Guardian", "Cyber Dragon Core", "Cyber Dragon Drei", "Big Belly Knight"};

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(400, 141_206, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 30) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
            while (ids.size() < 40) ids.add(RealDuel.card(UNITS[rng.nextInt(UNITS.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
