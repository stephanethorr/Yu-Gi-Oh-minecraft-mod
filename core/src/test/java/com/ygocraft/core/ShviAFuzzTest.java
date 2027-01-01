package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots sur les 20 cartes du lot SHVI A. */
class ShviAFuzzTest {

    private static final List<String> MAIN = List.of("Performapal Sellshell Crab", "Performapal Odd-Eyes Light Phoenix",
            "Performapal Odd-Eyes Unicorn", "Performapal Fireflux", "Performapal Sleight Hand Magician", "Performapal King Bear",
            "Performapal Swincobra", "Performapal Momoncarpet", "Performapal Parrotrio", "Performapal Longphone Bull",
            "Performapal Teeter Totter Hopper", "Performapal Dramatic Theater", "Smile World", "Performapal Show Down",
            "Ghost Reaper & Winter Cherries", "Holding Arms", "Tsukumo Slash", "Frost Blast of the Monarchs", "Dicelops",
            "Unwavering Bond", "Odd-Eyes Pendulum Dragon", "Caius the Shadow Monarch", "The Monarchs Stormforth", "Monster Reborn",
            "Mirror Force", "Dark Hole");

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> main = new ArrayList<>();
        for (String n : MAIN) { main.add(RealDuel.card(n).id()); main.add(RealDuel.card(n).id()); }
        while (main.size() > 40) main.remove(rng.nextInt(main.size()));
        List<Long> extra = new ArrayList<>();
        for (String n : List.of("Stardust Dragon", "Stardust Dragon", "Goyo Guardian", "Black Rose Moonlight Dragon")) extra.add(RealDuel.card(n).id());
        return new DuelDeck(main, extra);
    }

    @Test
    void botsPlayTheLotWithoutErrors() {
        FocusFuzzTest.run(250, 95_000L, ShviAFuzzTest::deck);
    }

    @Test
    void botsPlayTheLotInTagDuelsWithoutErrors() {
        FocusFuzzTest.run(60, 96_000L, ShviAFuzzTest::deck, true);
    }
}
