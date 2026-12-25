package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur les 34 cartes d'ORCS lot B. */
class OrcsBFuzzTest {
    static final String[] EXTRA = {"Blade Armor Ninja", "Number 12: Crimson Shadow Armor Ninja", "Gravity Warrior"};
    static final String[] NINJAS = {"Flame Armor Ninja", "Air Armor Ninja", "Aqua Armor Ninja", "Earth Armor Ninja", "Ninja Grandmaster Hanzo",
            "Masked Ninja Ebisu", "Upstart Golden Ninja", "White Dragon Ninja", "Goe Goe the Gallant Ninja", "Strike Ninja",
            "Armor Ninjitsu Art of Alchemy", "Armor Ninjitsu Art of Freezing", "Armor Ninjitsu Art of Rust Mist",
            "Ninjitsu Art of Super-Transformation", "Ninjitsu Art of Duplication", "Luster Dragon", "Frostosaurus", "Junk Synchron",
            "Monster Reborn", "Trap Hole", "Heavy Storm", "Mystical Space Typhoon", "Counterforce", "Double Defender"};
    static final String[] OTHERS = {"Reverse Buster", "Lightray Daedalus", "Butterflyoke", "Lady of D.", "Chow Len the Prophet",
            "Commander of Swords", "Berserk Scales", "Lightray Grepher", "Xyz Unit", "Star Light, Star Bright", "Double Defender",
            "Counterforce", "Nimble Manta", "Danipon", "Armored Bee", "White Night Queen", "Creeping Darkness", "Tardy Orc",
            "Luster Dragon", "Mystical Elf", "Sangan", "Giant Germ", "Umi", "Dark Hole", "Magic Cylinder", "Solemn Judgment",
            "Skill Drain", "Creature Swap", "Book of Moon", "Junk Synchron", "Blue-Eyes White Dragon"};

    static DuelDeck deck(SplittableRandom rng, String[] cards) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
        for (String x : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(x).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void ninjaDuelsNeverBreakTheEngine() { FocusFuzzTest.run(300, 2_100_001, r -> deck(r, NINJAS)); }

    @Test
    void otherDuelsNeverBreakTheEngine() { FocusFuzzTest.run(300, 2_200_001, r -> deck(r, OTHERS)); }

    @Test
    void tagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(60, 2_300_001, r -> deck(r, NINJAS), true); }
}
