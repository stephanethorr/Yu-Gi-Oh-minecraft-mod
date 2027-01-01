package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Des bots jouent les 20 cartes du lot C SHVI (Amorphage, Dracoverlords…) : aucune erreur moteur. */
class ShviCFuzzTest {
    static final String[] FOCUS = {"Lector Pendulum, the Dracoverlord", "Amorphage Gluttony", "Amorphage Lechery", "Amorphage Greed",
            "Amorphage Envy", "Amorphage Wrath", "Amorphage Pride", "Amorphage Sloth", "Amorphage Goliath", "Dinomist Spinos",
            "Amorphactor Pain, the Imagination Dracoverlord", "Amorphous Persona", "Amorphous Persona", "Amorphage Infection",
            "Amorphage Lysis", "Dinomist Eruption", "Holding Legs", "Junk Changer", "Pre-Preparation of Rites", "Left Arm Offering",
            "Drowning Mirror Force", "Amorphage Gluttony", "Amorphage Sloth", "Dinomist Rex"};
    static final String[] FILLER = {"Beaver Warrior", "Summoned Skull", "Dark Hole", "Raigeki", "Polymerization", "Jar of Greed",
            "Mystical Space Typhoon", "Book of Moon", "Book of Taiyou", "Black Luster Ritual", "Black Luster Soldier", "Junk Synchron",
            "Monster Reborn", "Call of the Haunted", "Stargazer Magician", "Timegazer Magician"};
    static final String[] EXTRA = {"Flame Swordsman", "Junk Warrior", "Number 39: Utopia"};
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
    void botsPlayShviC() {
        FocusFuzzTest.run(300, 61000, ShviCFuzzTest::deck);
    }

    @Test
    void botsPlayShviCInTagDuels() {
        FocusFuzzTest.run(50, 62000, ShviCFuzzTest::deck, true);
    }
}
