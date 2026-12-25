package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Parties de bots sur les cartes du lot B (GENF, DT05b, PHSW), une famille à la fois plus tous ensemble. */
class HaseBFuzzTest {
    private static final long[] MINE = {19019586L, 46404281L, 72403299L, 9897998L, 90592429L, 86690572L,
            67111213L, 93506862L, 39905966L, 66399675L, 92784374L, 29888389L, 65277087L, 91662792L, 28066831L, 54455435L,
            91449144L, 27944249L, 54338958L, 90727556L, 26722601L, 53116300L, 85505315L, 22009013L, 58494728L, 84488827L,
            11877465L, 57272170L, 46159582L, 83544697L, 19932396L, 46337945L, 82422049L, 18816758L,
            24694698L, 50088247L, 5237827L, 64734090L, 123709L, 36227804L, 69243722L};
    private static final long[] EXTRA = {37926346L, 84766279L, 10755984L, 31632536L};

    private static DuelDeck deck(java.util.SplittableRandom rng, String... families) {
        List<Long> pool = new ArrayList<>();
        for (long id : MINE) {
            String n = RealDuel.catalog().all().stream().filter(c -> c.id() == id).findFirst().orElseThrow().name();
            if (families.length == 0 || Arrays.stream(families).anyMatch(n::contains)) pool.add(id);
        }
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 32) ids.add(pool.get(rng.nextInt(pool.size())));
        for (String support : new String[]{"Gem-Knight Garnet", "Gem-Knight Garnet", "Raigeki", "Mystical Space Typhoon",
                "Mirror Force", "Laval Miller", "Cyber Dragon", "Naturia Beetle"})
            ids.add(RealDuel.card(support).id());
        List<Long> extra = new ArrayList<>();
        for (long e : EXTRA) { extra.add(e); extra.add(e); }
        extra.add(RealDuel.card("Gem-Knight Ruby").id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void all() { FocusFuzzTest.run(150, 71_000, rng -> deck(rng)); }

    @Test
    void gishki() { FocusFuzzTest.run(100, 72_000, rng -> deck(rng, "ishki", "Aquamirror")); }

    @Test
    void gusto() { FocusFuzzTest.run(100, 73_000, rng -> deck(rng, "Gusto")); }

    @Test
    void steelswarm() { FocusFuzzTest.run(100, 74_000, rng -> deck(rng, "Steelswarm", "Infestation")); }

    @Test
    void tag() { FocusFuzzTest.run(30, 75_000, rng -> deck(rng), true); }
}
