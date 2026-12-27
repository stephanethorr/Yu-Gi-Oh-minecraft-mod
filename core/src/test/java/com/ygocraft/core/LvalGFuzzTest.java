package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Duels aléatoires centrés sur les cartes du lot G (LVAL). */
class LvalGFuzzTest {
    static final String[] MAIN = {"Photon Chargeman", "Paladin of Photon Dragon", "Luminous Dragon Ritual", "Galaxy-Eyes Photon Dragon",
            "Noble Knight Peredur", "Noble Knight Medraut", "Gwenhwyfar, Queen of Noble Arms", "Noble Arms - Gallatin", "Noble Arms - Caliburn",
            "Rank-Up-Magic Astral Force", "Xyz Shift", "The First Monarch", "Mobius the Mega Monarch", "Stand-Off",
            "Alpacaribou, Mystical Beast of the Forest", "Kalantosa, Mystical Beast of the Forest", "Giant Rat", "Naturia Cherries",
            "Oath of Companionship", "Queen Angel of Roses", "Black Brachios", "Gimmick Puppet Shadow Feeler", "Sasuke Samurai",
            "Man-Eater Bug", "Beaver Warrior", "Junk Synchron", "Dark Hole", "Monster Reborn", "Mystical Space Typhoon", "Polymerization",
            "Tyhone", "Wings of Wicked Flame", "Double Spell", "Card Destruction"};
    static final String[] EXTRA = {"Downerd Magician", "Gachi Gachi Gantetsu", "Number 39: Utopia", "Heroic Champion - Excalibur",
            "Number 91: Thunder Spark Dragon", "Hieratic Dragon King of Atum", "Powered Inzektron", "Mavelus"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        for (String name : EXTRA) extra.add(RealDuel.card(name).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.lvalg", 500), 6_700_001, LvalGFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(40, 6_710_001, LvalGFuzzTest::deck, true); }
}
