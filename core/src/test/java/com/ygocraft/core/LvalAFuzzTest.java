package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Legacy of the Valiant, lot A : bots avec les cartes du lot et leurs partenaires. */
class LvalAFuzzTest {
    static final String[] FOCUS = {"Ghostrick Jackfrost", "Ghostrick Mary", "Ghostrick Nekomusume", "Ghostrick Skeleton",
            "Ghostrick Mummy", "Ghostrick Yeti", "Ghostrick Stein", "Ghostrick Witch", "Ghostrick Museum", "Ghostrick-Go-Round",
            "Rainbow Kuriboh", "Obedience Schooled", "Nimble Momonga", "Key Mouse", "Blade Rabbit", "The Monarchs Awaken",
            "Swordsman from a Distant Land", "Dark Artist", "Gimmick Puppet Humpty Dumpty", "Gimmick Puppet Scissor Arms",
            "Axe of Despair"};
    static final String[] FILLER = {"Summoned Skull", "Kuriboh", "Junk Synchron", "Beaver Warrior", "Shining Angel",
            "Dark Hole", "Hinotama", "Book of Moon", "Mystical Space Typhoon", "Monster Reborn", "Mirror Force"};
    static final String[] EXTRA = {"Ghostrick Dullahan", "Ghostrick Dullahan", "Evilswarm Exciton Knight",
            "Power Tool Mecha Dragon", "Blackfeather Darkrage Dragon", "Fairy Knight Ingunar",
            "Number C40: Gimmick Puppet of Dark Strings"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 30) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, java.util.Arrays.stream(EXTRA).map(n -> RealDuel.card(n).id()).toList());
    }

    @Test
    void botsPlayTheLot() {
        FocusFuzzTest.run(400, 41000, LvalAFuzzTest::deck);
    }

    @Test
    void botsPlayTheLotInTeams() {
        FocusFuzzTest.run(100, 41500, LvalAFuzzTest::deck, true);
    }
}
