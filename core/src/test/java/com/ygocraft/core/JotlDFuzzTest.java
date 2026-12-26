package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur Judgment of the Light lot D. */
class JotlDFuzzTest {
    static final String[] XYZ = {"Googly-Eyes Drum Dragon", "Starliege Lord Galaxion", "Ice Princess Zereort", "Mist Bird Clausolas",
            "Azure-Eyes Silver Dragon", "Great Mammoth of Goldfine"};
    static final String[] CARDS = {"Schwarzschild Limit Dragon", "Maiden with Eyes of Blue", "Fishborg Archer", "Rider of the Storm Winds",
            "Spell Recycler", "Coach Soldier Wolfbark", "Archfiend Cavalry", "Tour Bus To Forbidden Realms", "Dragon Shrine",
            "Castle of Dragon Souls", "Dragon Shield", "Sargasso Lighthouse", "Moon Dance Ritual", "Black and White Wave",
            "Blue-Eyes White Dragon", "Blue-Eyes White Dragon", "Galaxy-Eyes Photon Dragon", "Photon Crusher", "Photon Thrasher",
            "Terrorking Archfiend", "Coach Goblin", "Super Defense Robot Monki", "Ancient Gear Golem", "Harpie's Pet Baby Dragon",
            "Ookazi", "Snatch Steal", "Dark Hole", "Raigeki", "Monster Reborn", "Mystical Space Typhoon",
            "Skill Drain", "Macro Cosmos", "Polymerization", "The Snake Hair", "Dragon Zombie", "Mystical Elf", "Summoned Skull",
            "Call of the Haunted", "Book of Moon"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        for (String x : XYZ) for (int i = 0; i < 2; i++) extra.add(RealDuel.card(x).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.jotld", 400), 4_900_001, JotlDFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(60, 4_910_001, JotlDFuzzTest::deck, true); }
}
