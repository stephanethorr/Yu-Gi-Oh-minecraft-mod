package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots sur les cartes du lot G (Order of Chaos, Galactic Overlord et produits spéciaux). */
class OrcsGFuzzTest {

    private static final String[] CARDS = {"Shocktopus", "The Huge Revolution is Over", "Degen-Force", "Xyz Reborn", "Dark Mambele",
            "Royal Prison", "Chaos Zone", "Endless Decay", "Cardcar D", "Hammer Shark", "Hammer Bounzer", "Blade Bounzer",
            "Phantom Bounzer", "Swallowtail Butterspy", "Rocket Arrow Express", "Lightray Sorcerer", "Lightray Diabolos",
            "Red-Headed Oni", "Flame Tiger", "Bounzer Guard", "Gamushara", "Double Payback", "Sealing Ceremony of Raiton",
            "Beastly Mirror Ritual", "Fiend's Mirror", "Fallen Angel of Roses", "Ma'at", "Mask Change",
            // de quoi nourrir les conditions
            "Sabersaurus", "Gigobyte", "Bean Soldier", "Petit Angel", "Blue-Eyes White Dragon", "Kurama", "Zombie Master",
            "Skull Servant", "Elemental HERO Bubbleman", "Elemental HERO Clayman", "Elemental HERO Avian", "Tremendous Fire",
            "Raigeki", "Heavy Storm", "Soul Release", "Monster Reborn", "Pot of Greed", "Psychic Kappa"};

    private static final String[] EXTRA = {"Barbaroid, the Ultimate Battle Machine", "Masked HERO Acid", "Masked HERO Dian",
            "Void Ogre Dragon", "Gaia Dragon, the Thunder Charger", "Tiras, Keeper of Genesis"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> main = new ArrayList<>();
        while (main.size() < 40) main.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        return new DuelDeck(main, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
    }

    @Test
    void duels() { FocusFuzzTest.run(400, 812_000, OrcsGFuzzTest::deck); }

    @Test
    void tagDuels() { FocusFuzzTest.run(60, 813_000, OrcsGFuzzTest::deck, true); }
}
