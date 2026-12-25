package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Extreme Victory, lot B : bots sur les cartes du lot, avec des Synchros et des cartes qui les dérangent. */
class ExvcBFuzzTest {
    private static final String[] MEK = {"Meklord Army of Wisel", "Meklord Army of Skiel", "Meklord Army of Granel",
            "Meklord Astro Dragon Asterisk", "Meklord Astro Mekanikle", "Meklord Emperor Granel", "Meklord Emperor Skiel",
            "Meklord Fortress", "Fortissimo the Mobile Fortress", "Boon of the Meklord Emperor", "The Resolute Meklord Army",
            "Reboot", "Chaos Infinity", "Mektimed Blast", "Meklord Factory", "Junk Synchron", "Speed Warrior",
            "Dark Hole", "Smashing Ground", "Mystical Space Typhoon", "Monster Reborn"};
    private static final String[] OTHER = {"Junk Servant", "Unknown Synchron", "Morphtronic Lantron", "Morphtronic Staplen",
            "Karakuri Komachi mdl 224 \"Ninishi\"", "Karakuri Ninja mdl 7749 \"Nanashick\"", "Karakuri Soldier mdl 236 \"Nisamu\"",
            "Scrap Kong", "Scrap Orthros", "Scrap Beast", "Runaway Karakuri", "Karakuri Cash Shed", "Power-Up Adapter",
            "Morphtronic Boarden", "Junk Synchron", "Speed Warrior", "Hinotama", "Smashing Ground", "Skill Drain", "Mystical Space Typhoon"};
    private static final String[] EXTRA = {"Junk Berserker", "Junk Berserker", "Junk Warrior", "Junk Warrior", "Junk Archer",
            "Goyo Guardian", "Stardust Dragon", "Scrap Dragon", "Karakuri Shogun mdl 00 \"Burei\""};

    private static DuelDeck deck(SplittableRandom rng, String[] focus) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(focus[rng.nextInt(focus.length)]).id());
        for (String n : EXTRA) extra.add(RealDuel.card(n).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void meklordDuels() { FocusFuzzTest.run(300, 11_000, rng -> deck(rng, MEK)); }

    @Test
    void otherDuels() { FocusFuzzTest.run(300, 12_000, rng -> deck(rng, OTHER)); }
}
