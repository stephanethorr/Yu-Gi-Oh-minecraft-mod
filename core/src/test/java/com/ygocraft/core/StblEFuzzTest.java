package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Bots sur les cartes du lot E de STBL (Scrap, Naturia, Jurrac, divers). */
class StblEFuzzTest {
    private static final String[] SCRAP = {"Scrap Soldier", "Scrap Searcher", "Scrap Lube", "Scrap Crash", "Scrap Mind Reader",
            "Scrap Worm", "Scrap Shark", "Scrap Breaker", "Scrap Beast", "Scrap Goblin", "Cosmic Compass", "Xing Zhen Hu Replica",
            "Swift Scarecrow", "Cursed Bill", "Heat Wave", "White Elephant's Gift"};
    private static final String[] NATURIA = {"Naturia Cherries", "Naturia Pumpkin", "Naturia Stag Beetle", "Naturia Butterfly",
            "Naturia Ladybug", "Naturia Strawberry", "Naturia Stinkbug", "Naturia Mantis", "Naturia Ragweed", "Naturia White Oak",
            "Barkion's Bark", "Leodrake's Mane", "Exterio's Fang"};
    private static final String[] JURRAC = {"Jurrac Dino", "Jurrac Gallim", "Jurrac Aeolo", "Jurrac Herra", "Sabersaurus"};
    private static final String[] EXTRA = {"Scrap Twin Dragon", "Atomic Scrap Dragon", "Scrap Dragon", "Jurrac Meteor",
            "Naturia Landoise", "Naturia Exterio", "Naturia Barkion", "Naturia Beast"};
    private static final String[] OTHER = {"Pot of Greed", "Monster Reborn", "Mystical Space Typhoon", "Mirror Force", "Dark Hole",
            "Man-Eater Bug", "Junk Synchron", "Kuriboh", "Summoned Skull"};

    private static void fuzz(long seed, String[] a, String[] b) { fuzz(seed, a, b, false); }

    private static void fuzz(long seed, String[] a, String[] b, boolean tag) {
        FocusFuzzTest.run(150, seed, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 30) {
                String[] pool = rng.nextInt(3) == 0 ? b : a;
                ids.add(RealDuel.card(pool[rng.nextInt(pool.length)]).id());
            }
            while (ids.size() < 40) ids.add(RealDuel.card(OTHER[rng.nextInt(OTHER.length)]).id());
            Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
            List<Long> extra = new ArrayList<>();
            for (String n : EXTRA) extra.add(RealDuel.card(n).id());
            return new DuelDeck(ids, extra);
        }, tag);
    }

    @Test
    void botsPlayScrapAndNaturia() { fuzz(770_001, SCRAP, NATURIA); }

    @Test
    void botsPlayJurracAndNaturia() { fuzz(770_501, NATURIA, JURRAC); }

    @Test
    void botsPlayInTeams() { fuzz(771_001, SCRAP, NATURIA, true); }
}
