package com.ygocraft.core;

import com.ygocraft.core.catalog.CardJsonParser;
import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Interactions entre les lots SECE / THSF / PGL2 / SDHS et promos : des bots jouent des decks mêlés. */
class SeceMergeFuzzTest {
    static final String[] SETS = {"sece", "thsf", "pgl2", "sdhs", "j1502", "secesp", "yf07", "yz06"};

    /** {@code [0]} = Deck Principal, {@code [1]} = Extra Deck ; une liste par extension. */
    static List<List<Long>[]> pools() throws IOException {
        List<List<Long>[]> out = new ArrayList<>();
        for (String set : SETS)
            try (var r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("cards/" + set + ".json"), StandardCharsets.UTF_8)) {
                @SuppressWarnings("unchecked") List<Long>[] pool = new List[] {new ArrayList<Long>(), new ArrayList<Long>()};
                for (var c : CardJsonParser.parseCards(r, set).cards()) pool[c.isExtraDeck() ? 1 : 0].add(c.id());
                out.add(pool);
            }
        return out;
    }

    /** Deux extensions au hasard (archétypes entiers), complétées par toutes les autres. */
    static DuelDeck deck(List<List<Long>[]> pools, SplittableRandom rng) {
        List<Long> main = new ArrayList<>(), extra = new ArrayList<>();
        int a = rng.nextInt(4), b = rng.nextInt(4);
        main.addAll(pick(union(pools.get(a)[0], pools.get(b)[0]), 32, rng));
        extra.addAll(pick(union(pools.get(a)[1], pools.get(b)[1]), 9, rng));
        while (main.size() < 40) { var p = pools.get(rng.nextInt(pools.size()))[0]; if (!p.isEmpty()) main.add(p.get(rng.nextInt(p.size()))); }
        while (extra.size() < 15) { var p = pools.get(rng.nextInt(pools.size()))[1]; if (!p.isEmpty()) extra.add(p.get(rng.nextInt(p.size()))); }
        return new DuelDeck(main, extra);
    }

    private static List<Long> union(List<Long> a, List<Long> b) {
        var s = new java.util.LinkedHashSet<>(a);
        s.addAll(b);
        return new ArrayList<>(s);
    }

    private static List<Long> pick(List<Long> from, int n, SplittableRandom rng) {
        List<Long> left = new ArrayList<>(from), out = new ArrayList<>();
        while (out.size() < n && !left.isEmpty()) out.add(left.remove(rng.nextInt(left.size())));
        return out;
    }

    @Test
    void botsNeverBreakTheDuelWithEveryNewCardMixed() throws Exception {
        var pools = pools();
        FocusFuzzTest.run(Integer.getInteger("sece.duels", 250), 1_970_001, rng -> deck(pools, rng));
        FocusFuzzTest.run(Integer.getInteger("sece.duels", 250) / 5, 1_980_001, rng -> deck(pools, rng), true);
    }
}
