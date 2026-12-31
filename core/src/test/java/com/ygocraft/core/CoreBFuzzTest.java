package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur le lot B de CORE (Toons, Pendules, Odd-Eyes Rebellion). */
class CoreBFuzzTest {
    static final String[] EXTRA = {"Odd-Eyes Rebellion Dragon", "Odd-Eyes Rebellion Dragon", "Dark Rebellion Xyz Dragon"};
    static final String[] CARDS = {"Toon Ancient Gear Golem", "Toon Cyber Dragon", "Toon Kingdom", "Toon Kingdom", "Toon World",
            "Toon Rollback", "Shadow Toon", "Comic Hand", "Mimicat", "Toon Mask", "Toon Briefcase", "Toon Mermaid",
            "Toon Summoned Skull", "Toon Goblin Attack Force", "Roulette Spider", "Roulette Spider", "Odd-Eyes Rebellion Dragon",
            "Magical Abductor", "Keeper of the Shrine", "Sky Dragoons of Draconia", "Archfiend Eccentrick", "Bird of Paradise Lost",
            "Dragong", "Escher the Frost Vassal", "Armed Dragon LV7", "Armed Dragon LV7", "Blue-Eyes White Dragon", "Junk Synchron",
            "Genex Power Planner", "Beaver Warrior", "Mystical Elf", "Upstart Goblin", "Dark Hole", "Mirror Force",
            "Mystical Space Typhoon", "Monster Reborn", "Macro Cosmos", "Skill Drain", "Snatch Steal", "Book of Moon", "Pot of Greed"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(CARDS[rng.nextInt(CARDS.length)]).id());
        for (String x : EXTRA) extra.add(RealDuel.card(x).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(300, 8_600_001, CoreBFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(40, 8_610_001, CoreBFuzzTest::deck, true); }
}
