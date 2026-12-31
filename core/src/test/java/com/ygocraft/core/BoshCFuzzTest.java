package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Des bots jouent les 20 cartes du lot C BOSH (Dinomist, Majespecter, Dracoslayer…) : aucune erreur moteur. */
class BoshCFuzzTest {
    static final String[] FOCUS = {"Dinomist Stegosaur", "Dinomist Plesios", "Dinomist Pteran", "Dinomist Brachion",
            "Dinomist Ceratops", "Dinomist Rex", "Dinomist Stegosaur", "Dinomist Rex", "Majespecter Toad - Ogama", "Draco Face-Off",
            "Dinomic Powerload", "Dinomist Charge", "Majespecter Sonics", "Dinomist Rush", "Majespecter Supercell",
            "Forge of the True Dracos", "Dharma-Eye Magician", "Zany Zebra", "Fiendish Rhino Warrior", "Cyber Dragon",
            "Luster Pendulum, the Dracoslayer", "Vector Pendulum, the Dracoverlord", "Stargazer Magician"};
    static final String[] FILLER = {"Beaver Warrior", "Summoned Skull", "Dark Hole", "Raigeki", "Polymerization",
            "Mystical Space Typhoon", "Book of Moon", "Solemn Judgment", "Majespecter Cyclone", "Majespecter Cat - Nekomata",
            "Junk Synchron", "Monster Reborn", "Call of the Haunted"};
    static final String[] EXTRA = {"Dinoster Power, the Mighty Dracoslayer", "Chimeratech Rampage Dragon", "Enlightenment Paladin"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 30) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayBoshC() {
        FocusFuzzTest.run(300, 51000, BoshCFuzzTest::deck);
    }

    @Test
    void botsPlayBoshCInTagDuels() {
        FocusFuzzTest.run(50, 52000, BoshCFuzzTest::deck, true);
    }
}
