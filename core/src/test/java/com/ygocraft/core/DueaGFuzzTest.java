package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Duels aléatoires centrés sur les cartes du lot G (DUEA). */
class DueaGFuzzTest {
    static final String[] MAIN = {"Ventdra, the Empowered Warrior", "Arnis, the Empowered Warrior", "Terratiger, the Empowered Warrior",
            "Hydrotortoise, the Empowered Warrior", "Performapal Skeeter Skimmer", "Performapal Whip Snake", "Performapal Sword Fish",
            "Performapal Hip Hippo", "Aria the Melodious Diva", "Sonata the Melodious Diva", "Mozarta the Melodious Maestra",
            "Raiza the Mega Monarch", "The Monarchs Stormforth", "Artifact Lancea", "Felis, Lightsworn Archer", "Resonance Insect",
            "That Six", "Graceful Dice", "Skull Dice", "Ryko, Lightsworn Hunter", "Summoned Skull", "Beaver Warrior", "Dark Magician",
            "Harpie Lady", "Man-Eater Bug", "Insect Queen", "Scapegoat", "Dark Hole", "Monster Reborn", "Mystical Space Typhoon",
            "Soul Exchange", "Soul Release", "Polymerization", "Mirror Force", "Kuriboh", "Mechanicalchaser", "Blue-Eyes White Dragon"};
    static final String[] EXTRA = {"Panzer Dragon", "Skelgon"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        for (String name : EXTRA) for (int i = 0; i < 2; i++) extra.add(RealDuel.card(name).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.dueag", 500), 6_700_001, DueaGFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Math.min(60, Integer.getInteger("ygocraft.dueag", 500)), 6_710_001, DueaGFuzzTest::deck, true); }
}
