package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Bots sur le lot H (Order of Chaos, Galactic Overlord et produits spéciaux). */
class OrcsHFuzzTest {
    private static final String[] CARDS = {"Vampiric Koala", "Junk Forward", "Darklon", "Sweet Corn", "Great Poseidon Beetle",
            "Lightray Gearfried", "Familiar-Possessed - Dharc", "Dharc the Dark Charmer", "Lightpulsar Dragon", "Jumbo Drill",
            "Tasuke Knight", "Cameraclops", "Moonlit Papillon", "Morpho Butterspy", "Trial and Tribulation", "Bound Wand",
            "Full-Force Strike", "Falling Current", "Storm", "Xyz Reflect", "Splash Capture", "Nitwit Outwit", "Dimension Slice",
            "Summon Reactor SK", "Junk Synchron", "X-Saber Airbellum", "X-Saber Anu Piranha", "Mystical Elf", "Mad Dog of Darkness",
            "Gene-Warped Warwolf", "Ojama Yellow", "Great White", "Sea Koala", "Gradius", "Monster Reborn", "Dark Hole",
            "Mystical Space Typhoon", "Book of Moon", "Mirror Force", "Summoned Skull"};
    private static final String[] EXTRA = {"Koalo-Koala", "Dark Flattop", "M-X-Saber Invoker", "Catapult Warrior", "X-Saber Souza",
            "Shooting Quasar Dragon", "Shooting Star Dragon", "Dark Diviner", "Driven Daredevil", "Shining Elf", "Number 39: Utopia",
            "Junk Warrior", "Formula Synchron"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) extra.add(RealDuel.card(n).id());
        Collections.shuffle(extra, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void lotH() {
        FocusFuzzTest.run(400, 4200, OrcsHFuzzTest::deck);
    }
}
