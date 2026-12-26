package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur le lot F (ABYR, CBLZ, Zexal tin). */
class AbyrFFuzzTest {
    static final String[] MAIN = {"Gagaga Caesar", "Deep Sweeper", "Heroic Challenger - Extra Sword", "Heroic Challenger - Night Watchman",
            "Mecha Sea Dragon Plesion", "Missing Force", "Different Dimension Deepsea Trench", "Heroic Gift", "Heroic Advance",
            "That Wacky Alchemy!", "Dododo Bot", "Gogogo Ghost", "Gogogo Golem", "Bacon Saver", "Gagaga Clerk", "Garbage Ogre",
            "Garbage Lord", "Orbital 7", "Zerozerock", "Gagagadraw", "Goblin Circus", "Dododo Warrior", "Gagagaback", "Gagagashield",
            "Photon Pirate", "Photon Satellite", "Photon Slasher", "Kuriphoton", "Dimension Wanderer", "Galaxy-Eyes Photon Dragon",
            "Galaxy Wizard", "Galaxy Knight", "Accellight", "Galaxy Expedition", "Galaxy Zero", "Gagaga Girl", "Gagaga Magician",
            "Photon Crusher", "Gene-Warped Warwolf", "Monster Reborn", "Dark Hole", "Mirror Force", "Mystical Space Typhoon",
            "Skill Drain", "Creature Swap", "Sangan"};
    static final String[] EXTRA = {"One-Eyed Skill Gainer", "Gagaga Cowboy", "Heroic Champion - Gandiva", "Heroic Champion - Kusanagi",
            "Diamond Dire Wolf", "Number 39: Utopia", "Number 17: Leviathan Dragon"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        for (String name : EXTRA) for (int i = 0; i < 2; i++) extra.add(RealDuel.card(name).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.abyrf", 500), 1_600_001, AbyrFFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Math.min(60, Integer.getInteger("ygocraft.abyrf", 500)), 1_610_001, AbyrFFuzzTest::deck, true); }
}
