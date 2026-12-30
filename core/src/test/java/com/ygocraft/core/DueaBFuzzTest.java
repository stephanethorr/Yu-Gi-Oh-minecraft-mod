package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur DUEA lot B (Shaddoll, Fusions, Pièges-Monstres, Jetons, Duel en Équipe). */
class DueaBFuzzTest {
    static final String[] EXTRA = {"El Shaddoll Winda", "El Shaddoll Construct"};
    static final String[] CARDS = {"Shaddoll Falco", "Shaddoll Hedgehog", "Shaddoll Squamata", "Shaddoll Dragon", "Shaddoll Beast",
            "Shaddoll Hound", "Shaddoll Falco", "Shaddoll Beast", "Shaddoll Fusion", "Shaddoll Fusion", "Shaddoll Fusion",
            "Curse of the Shadow Prison", "Curse of the Shadow Prison", "Sinister Shadow Games", "Shaddoll Core", "Shaddoll Core",
            "Hippo Carnival", "Hot Red Dragon Archfiend", "Swamp Mirrorer", "Sorcerous Spell Wall", "Polymerization", "Shining Angel",
            "Foolish Burial", "Monster Reborn", "Dark Hole", "Snatch Steal", "Skill Drain", "Macro Cosmos", "Book of Moon", "Summoned Skull"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            String c = CARDS[rng.nextInt(CARDS.length)];
            ids.add(RealDuel.card(c.equals("Hot Red Dragon Archfiend") ? "Mystical Elf" : c).id());
        }
        for (String x : EXTRA) for (int i = 0; i < 3; i++) extra.add(RealDuel.card(x).id());
        extra.add(RealDuel.card("Hot Red Dragon Archfiend").id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.dueab", 400), 5_100_001, DueaBFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(60, 5_110_001, DueaBFuzzTest::deck, true); }
}
