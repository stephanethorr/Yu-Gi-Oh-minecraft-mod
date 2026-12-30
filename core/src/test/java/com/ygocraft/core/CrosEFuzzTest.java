package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Bots sur les 20 cartes du lot E (CROS, WSUP, DPBC) et leurs partenaires. */
class CrosEFuzzTest {
    private static final String[] MAIN = {"Infernoid Pirmais", "Infernoid Sjette", "Infernoid Devyaty", "Infernoid Harmadik",
            "Nekroz of Sophia", "Nekroz Mirror", "Junk Anchor", "Junk Servant", "Junk Synchron", "Statue of Anguish Pattern",
            "Heavy Knight of the Flame", "Magma Dragon", "Juragedo", "Cybernetic Fusion Support", "Powerful Rebirth", "Guerilla Kite",
            "Dragoroar", "Fiend Griefing", "Void Vanishment", "Void Purification", "Polymerization", "Cyber Dragon", "Monster Reborn",
            "Flash Fusion", "Chain Material", "Super Polymerization",
            "Jiaotu, Darkness of the Yang Zing", "Suanni, Fire of the Yang Zing", "Bi'an, Earth of the Yang Zing", "Penguin Soldier"};
    private static final String[] EXTRA = {"El Shaddoll Anoyatyllis", "Ritual Beast Ulti-Gaiapelio", "Chaofeng, Phantom of the Yang Zing",
            "Naturia Gaiastrio", "Cyber Twin Dragon", "Junk Gardna", "Scrap Archfiend"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(250, 51_000L, CrosEFuzzTest::deck);
        FocusFuzzTest.run(40, 52_000L, CrosEFuzzTest::deck, true);
    }
}
