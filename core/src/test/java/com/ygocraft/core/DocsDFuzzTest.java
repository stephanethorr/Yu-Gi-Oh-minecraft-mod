package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Des bots jouent les cartes DOCS du lot D : aucune erreur moteur. */
class DocsDFuzzTest {
    static final String[] FOCUS = {"Raidraptor - Wild Vulture", "Raidraptor - Skull Eagle", "Raidraptor - Skull Eagle", "Assault Blackwing - Kunai the Drizzle",
            "Rank-Up-Magic Raid Force", "Raptor's Ultimate Mace", "Painful Decision", "Psychic Blade", "Raidraptor - Vanishing Lanius"};
    static final String[] FILLER = {"Raidraptor - Vanishing Lanius", "Blackwing - Bora the Spear", "Blackwing - Gale the Whirlwind", "Rank-Up-Magic Raptor's Force",
            "Monster Reborn", "Mystical Space Typhoon", "Dark Hole", "Sangan", "Gemini Elf", "Beaver Warrior", "Skill Drain",
            "Call of the Haunted", "Compulsory Evacuation Device", "Foolish Burial", "Mirror Force", "Solemn Judgment"};
    static final String[] EXTRA = {"Raidraptor - Fiend Eagle", "Raidraptor - Rise Falcon", "Assault Blackwing - Raikiri the Rain Shower", "Stardust Dragon"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 26) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlay() {
        FocusFuzzTest.run(300, 21000, DocsDFuzzTest::deck);
    }

    @Test
    void botsPlayInTagDuels() {
        FocusFuzzTest.run(60, 22000, DocsDFuzzTest::deck, true);
    }
}
