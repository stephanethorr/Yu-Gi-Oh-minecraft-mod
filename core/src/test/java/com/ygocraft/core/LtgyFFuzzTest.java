package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur le lot F (LTGY, NUMH, YF04). */
class LtgyFFuzzTest {
    static final String[] MAIN = {"Wheel of Prophecy", "Madolche Hootcake", "Spellbook of Judgment", "Madolche Nights",
            "Noble Knight Gwalchavad", "Noble Arms of Destiny", "Spellbook of Miracles", "High Tide on Fire Island", "Gogogo Gigas",
            "Jewels of the Valiant", "Zombowwow", "Bachibachibachi", "Mimimic", "Sonic Warrior", "Heraldry Record",
            "Temperance of Prophecy", "Spellbook of Secrets", "Spellbook of Power", "Spellbook of Life", "Spellbook Magician of Prophecy",
            "Madolche Puddingcess", "Madolche Messengelato", "Noble Knight Medraut", "Gogogo Golem", "Sangan", "Kuriboh",
            "Mermail Abyssmegalo", "Atlantean Heavy Infantry", "Atlantean Dragoons", "Ryu-Ran", "Dark Magician Girl", "Chaos Sorcerer",
            "Soul Release", "Monster Reborn", "Dark Hole", "Mystical Space Typhoon", "Battle Fader", "Ojama Yellow",
            "Blackwing - Gale the Whirlwind", "Blackwing - Shura the Blue Flame"};
    static final String[] EXTRA = {"CXyz Mechquipped Djinn Angeneral", "Norito the Moral Leader", "Night Papilloperative",
            "King of the Feral Imps", "Blackwing - Gram the Shining Star", "Leviair the Sea Dragon"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        for (String name : EXTRA) for (int i = 0; i < 2; i++) extra.add(RealDuel.card(name).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.ltgyf", 300), 4_600_001, LtgyFFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Math.min(40, Integer.getInteger("ygocraft.ltgyf", 300)), 4_610_001, LtgyFFuzzTest::deck, true); }
}
