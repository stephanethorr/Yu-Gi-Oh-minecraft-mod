package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Primal Origin et produits, lot B : bots avec les cartes du lot et leurs partenaires. */
class PrioBFuzzTest {
    static final String[] FOCUS = {"Sylvan Lotuswain", "Sylvan Sagequoia", "Ghostrick Doll", "Ghostrick Warwolf", "Sylvan Charity",
            "Ghostrick Parade", "Sylvan Waterslide", "Ghostrick Night", "Sylvan Princessprout", "The Agent of Entropy - Uranus",
            "Ancient Gear Box", "Re-Cover", "Rose Archer", "Evo-Singularity", "Night Express Knight", "Phantom King Hydride",
            "Sylvan Cherubsprout", "Sylvan Guardioak", "Ghostrick Stein", "Evoltile Najasho", "Evolsaur Cerato",
            "The Sanctuary in the Sky", "The Agent of Creation - Venus", "Junk Synchron"};
    static final String[] FILLER = {"Sangan", "Kuriboh", "Jar of Greed", "Beaver Warrior", "Shining Angel", "Dark Hole", "Hinotama",
            "Book of Moon", "Mystical Space Typhoon", "Monster Reborn", "Mirror Force", "Monster Reincarnation", "Machina Peacekeeper"};
    static final String[] EXTRA = {"Phonon Pulse Dragon", "Phonon Pulse Dragon", "Orea, the Sylvan High Arbiter",
            "Orea, the Sylvan High Arbiter", "Ghostrick Socuteboss", "Ghostrick Socuteboss", "Evolzar Laggia",
            "Brionac, Dragon of the Ice Barrier", "Ghostrick Dullahan"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 30) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
    }

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(400, 52000, PrioBFuzzTest::deck);
    }

    @Test
    void botsPlayTheLotInTeams() {
        FocusFuzzTest.run(100, 52500, PrioBFuzzTest::deck, true);
    }
}
