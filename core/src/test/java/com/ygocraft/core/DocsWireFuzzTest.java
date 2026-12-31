package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.card.CardData;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

/** Dimension of Chaos : fuzz joueur (protocole réseau), lots croisés deux à deux — tout ce qui est proposé doit être accepté. */
class DocsWireFuzzTest {
    private static final String[] COMMON = {"Dark Hole", "Mystical Space Typhoon", "Raigeki Break", "Monster Reborn", "Book of Moon",
            "Mirror Force", "Pot of Greed", "Mystic Tomato", "Ring of Destruction", "Snatch Steal", "Polymerization", "Foolish Burial"};

    private static void play(long seed, String a, String b) {
        List<CardData> main = new ArrayList<>(), extra = new ArrayList<>();
        for (String lot : new String[]{a, b})
            for (CardData c : Bp01WireFuzzTest.lot("docs/lot-" + lot)) (c.isExtraDeck() ? extra : main).add(c);
        Bp01WireFuzzTest.fuzz(10, seed, rng -> {
            List<Long> m = new ArrayList<>(), x = new ArrayList<>();
            while (m.size() < 40) {
                CardData c = rng.nextInt(5) < 4 ? main.get(rng.nextInt(main.size())) : RealDuel.card(COMMON[rng.nextInt(COMMON.length)]);
                if (!c.isExtraDeck()) m.add(c.id());
            }
            int from = rng.nextInt(Math.max(1, extra.size()));
            while (!extra.isEmpty() && x.size() < 15) x.add(extra.get((from + x.size()) % extra.size()).id());
            return new DuelDeck(m, x);
        });
    }

    @Test void lotsAE() { play(3_100_000, "A", "E"); }
    @Test void lotsBF() { play(3_200_000, "B", "F"); }
    @Test void lotsCG() { play(3_300_000, "C", "G"); }
    @Test void lotsDH() { play(3_400_000, "D", "H"); }
}
