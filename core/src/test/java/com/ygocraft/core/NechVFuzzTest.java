package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Fuzz croisé : les six lots NECH dans les mêmes duels. */
class NechVFuzzTest {
    static DuelDeck deck(java.util.SplittableRandom rng) {
        List<String> focus = Stream.of(NechAFuzzTest.FOCUS, NechBFuzzTest.FOCUS, NechCFuzzTest.CARDS, NechDFuzzTest.FOCUS,
                NechEFuzzTest.MAIN, NechFFuzzTest.MAIN).flatMap(Stream::of).toList();
        List<String> extra = Stream.of(NechAFuzzTest.EXTRA, NechBFuzzTest.EXTRA, NechCFuzzTest.EXTRA, NechDFuzzTest.EXTRA,
                NechEFuzzTest.EXTRA, NechFFuzzTest.EXTRA).flatMap(Stream::of).toList();
        List<Long> ids = new ArrayList<>(), ex = new ArrayList<>();
        Map<Long, Integer> copies = new HashMap<>();
        while (ids.size() < 40) {
            long id = RealDuel.card(rng.nextInt(5) == 0 ? NechAFuzzTest.FILLER[rng.nextInt(NechAFuzzTest.FILLER.length)]
                    : focus.get(rng.nextInt(focus.size()))).id();
            if (copies.merge(id, 1, Integer::sum) <= 3) ids.add(id);
        }
        while (ex.size() < 15) {
            long id = RealDuel.card(extra.get(rng.nextInt(extra.size()))).id();
            if (copies.merge(id, 1, Integer::sum) <= 3) ex.add(id);
        }
        return new DuelDeck(ids, ex);
    }

    @Test
    void botsPlayEveryLotTogether() { FocusFuzzTest.run(500, 2_026_501, NechVFuzzTest::deck); }

    @Test
    void botsPlayEveryLotInTeams() { FocusFuzzTest.run(100, 2_026_601, NechVFuzzTest::deck, true); }
}
