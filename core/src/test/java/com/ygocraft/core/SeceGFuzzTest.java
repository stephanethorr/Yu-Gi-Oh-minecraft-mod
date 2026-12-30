package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Des bots jouent le lot G de SECE (Performapal, Superheavy Samurai, Raidraptor, Gogogo / Dododo) : aucune erreur moteur. */
class SeceGFuzzTest {
    static final String[] FOCUS = {"Performapal Fire Mufflerlion", "Performapal Partnaga", "Performapal Friendonkey", "Performapal Spikeagle",
            "Performapal Stamp Turtle", "Performapal Trump Witch", "Superheavy Samurai Flutist", "Superheavy Samurai Trumpeter",
            "Superheavy Samurai Soulpiercer", "Superheavy Samurai Soulbeads", "Raidraptor - Vanishing Lanius", "Raidraptor - Vanishing Lanius",
            "Illusion Balloons", "Raidraptor - Nest", "Performapal Call", "Last Minute Cancel", "Raidraptor - Readiness",
            "Gogogo Golem - Golden Form", "Dododo Witch", "Dododo Swordsman", "Gogogo Golem", "Dododo Warrior",
            "Superheavy Samurai Big Benkei", "Superheavy Samurai Swordsman", "Performapal Whip Snake", "Performapal Turn Toad"};
    static final String[] EXTRA = {"Superheavy Samurai Warlord Susanowo", "Raidraptor - Rise Falcon", "Flame Swordsman"};
    static final String[] FILLER = {"Polymerization", "Flame Manipulator", "Masaki the Legendary Swordsman", "Mystical Space Typhoon", "Dark Hole",
            "Monster Reborn", "Mirror Force", "Scapegoat", "Book of Moon"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 32) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        List<Long> extra = new ArrayList<>();
        for (int i = 0; i < 6; i++) extra.add(RealDuel.card(EXTRA[i % EXTRA.length]).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayLotG() {
        FocusFuzzTest.run(500, 71000, SeceGFuzzTest::deck);
    }

    @Test
    void botsPlayLotGInTagDuels() {
        FocusFuzzTest.run(80, 72000, SeceGFuzzTest::deck, true);
    }
}
