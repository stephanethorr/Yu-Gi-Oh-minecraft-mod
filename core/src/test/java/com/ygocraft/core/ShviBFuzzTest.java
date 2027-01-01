package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur le lot B de SHVI (Vitesseroid, Clair de Lune, Musique). */
class ShviBFuzzTest {
    static final String[] EXTRA = {"Lunalight Cat Dancer", "Lunalight Cat Dancer", "Lunalight Panther Dancer", "Lunalight Panther Dancer",
            "Lunalight Leo Dancer", "Bloom Prima the Melodious Choir", "Hi-Speedroid Puzzle", "Zombie Warrior"};
    static final String[] CARDS = {"Speedroid Den-Den Daiko Duke", "Speedroid Red-Eyed Dice", "Speedroid Pachingo-Kart",
            "Lunalight Blue Cat", "Lunalight Blue Cat", "Lunalight Purple Butterfly", "Lunalight Purple Butterfly", "Lunalight White Rabbit",
            "Lunalight Black Sheep", "Lunalight Black Sheep", "Lunalight Wolf", "Lunalight Wolf", "Lunalight Tiger", "Lunalight Tiger",
            "Mozarta the Melodious Maestra", "Soprano the Melodious Songstress", "Fortissimo", "Re-dyce-cle", "Lunalight Reincarnation Dance",
            "Geargianchor", "Geargiano", "Cuben", "Relinkuriboh", "Polymerization", "Polymerization", "Monster Reborn", "Dark Hole",
            "Mirror Force", "Mystical Space Typhoon", "Book of Moon", "Skill Drain", "Macro Cosmos"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        for (String x : EXTRA) extra.add(RealDuel.card(x).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(300, 8_720_001, ShviBFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(40, 8_730_001, ShviBFuzzTest::deck, true); }
}
