package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz de bots sur les cartes du lot F (LVAL) et ce qui nourrit leurs Xyz. */
class LvalFFuzzTest {
    static final String[] EXTRA = {"Number C101: Silent Honor DARK", "Number 101: Silent Honor ARK", "Number 39: Utopia Roots",
            "Number C69: Heraldry Crest of Horror", "Number C92: Heart-eartH Chaos Dragon", "Number C9: Chaos Dyson Sphere",
            "Number 13: Embodiment of Crime", "Number 31: Embodiment of Punishment", "Number 82: Heartlandraco",
            "Number C6: Chronomaly Chaos Atlandis", "Number 39: Utopia", "Number C39: Utopia Ray", "Number C39: Utopia Ray V",
            "Number 9: Dyson Sphere", "Number 69: Heraldry Crest"};
    static final String[] MAIN = {"ZW - Asura Strike", "Rank-Down-Magic Numeron Fall", "Onomatopaira", "Release, Reverse, Burst",
            "Purge Ray", "Dododo Buster", "Utopia Buster", "Rank-Up-Magic Argent Chaos Force", "Gagaga Academy Emergency Network",
            "Gagaga Girl", "Gagaga Magician", "Gogogo Golem", "Dododo Warrior", "Petit Moth", "Mammoth Graveyard", "Silver Fang",
            "Beaver Warrior", "Botanical Lion", "Curse of Dragon", "Tri-Horned Dragon", "Dark Magician", "Gemini Elf", "Dark Hole",
            "Monster Reborn", "Call of the Haunted", "Jar of Greed", "Book of Moon", "Mirror Force", "Raigeki Break", "Sogen"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        for (int i = 0; i < 40; i++) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        List<String> x = new ArrayList<>(List.of(EXTRA));
        Collections.shuffle(x, new java.util.Random(rng.nextLong()));
        for (String name : x.subList(0, 7)) for (int i = 0; i < 2; i++) extra.add(RealDuel.card(name).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Integer.getInteger("ygocraft.lvalf", 300), 1_700_001, LvalFFuzzTest::deck); }

    @Test
    void randomTagDuelsNeverBreakTheEngine() { FocusFuzzTest.run(Math.min(60, Integer.getInteger("ygocraft.lvalf", 300)), 1_710_001, LvalFFuzzTest::deck, true); }
}
