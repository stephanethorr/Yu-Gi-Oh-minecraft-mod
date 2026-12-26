package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Fuzz de bots sur les cartes du lot A de JOTL. */
class JotlAFuzzTest {
    private static final String[] CARDS = {"Bujin Yamato", "Bujin Yamato", "Bujingi Quilin", "Bujingi Quilin", "Bujingi Turtle",
            "Bujingi Wolf", "Bujingi Crane", "Bujingi Ophidian", "Bujincarnation", "Bujincarnation", "Bujin Regalia - The Sword",
            "Bujinfidel", "Bujingi Warg", "Vampire Kingdom", "Vampire Lord", "Vain Betrayer", "Kujakujaku", "Flying \"C\"",
            "Transmodify", "Root Water", "Root Water", "7 Colored Fish", "Needle Worm", "Junk Synchron", "Tribute to the Doomed",
            "Dimensional Prison", "Mystical Space Typhoon", "Dark Hole", "Mirror Force", "Monster Reborn", "Summoned Skull"};
    private static final String[] EXTRA = {"Bujintei Susanowo", "Shark Caesar", "Star Eater", "Angel of Zera", "HTS Psyhemuth",
            "Number 39: Utopia", "Number 17: Leviathan Dragon"};

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(500, 940_001, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 40) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
