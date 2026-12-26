package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Fuzz de bots sur les cartes du lot E d'ABYR. */
class AbyrEFuzzTest {
    private static final String[] CARDS = {"Heraldic Beast Aberconway", "Heraldic Beast Berners Falcon", "Advanced Heraldry Art", "ZW - Lightning Blade", "ZW - Tornado Bringer", "ZW - Ultimate Shield", "Heraldic Beast Basilisk", "Heraldic Beast Eale", "Heraldic Beast Twin-Headed Eagle", "Heraldic Beast Unicorn", "Heraldic Beast Leo", "Heraldry Reborn", "Heraldry Change", "Mystical Fairy Elfuria", "Electromagnetic Bagworm", "Triple Star Trion", "Amarylease", "Dice-nied", "Shore Knight", "Aye-Iron", "Magic Deflector", "Gagaga Magician", "Summoned Skull", "Blue-Eyes White Dragon", "Mechanicalchaser", "Kuriboh", "Giant Soldier of Stone", "Ancient Elf", "Polymerization", "Monster Reborn", "Dark Hole", "Mystical Space Typhoon", "Beaver Warrior", "Gene-Warped Warwolf"};
    private static final String[] EXTRA = {"Number 9: Dyson Sphere", "Number 8: Heraldic King Genom-Heritage", "Number 50: Blackship of Corn", "Number 40: Gimmick Puppet of Strings", "Number 92: Heart-eartH Dragon", "Number 53: Heart-eartH", "ZW - Leo Arms", "Number 61: Volcasaurus", "Number 19: Freezadon", "Number 56: Gold Rat", "Number 88: Gimmick Puppet of Leo", "Mystical Sand", "Number 39: Utopia"};
    /** Niveaux 4, 5, 8, 9 en nombre : les Xyz sortent vraiment. */
    private static final String[] UNITS = {"Heraldic Beast Leo", "Heraldic Beast Basilisk", "Heraldic Beast Eale", "Heraldic Beast Aberconway"};

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(500, 920_505, rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 30) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
            while (ids.size() < 40) ids.add(RealDuel.card(UNITS[rng.nextInt(UNITS.length)]).id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
        });
    }
}
