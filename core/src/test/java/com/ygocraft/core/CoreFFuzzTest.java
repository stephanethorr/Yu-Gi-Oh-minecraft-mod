package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

/** Des bots jouent le lot F de CORE (Performapal, Performage, Aroma) : aucune erreur moteur. */
class CoreFFuzzTest {
    static final String[] FOCUS = {"Performapal Camelump", "Performapal Drummerilla", "Performage Damage Juggler", "Performage Flame Eater",
            "Performage Hat Tricker", "Performage Trick Clown", "Performage Stilts Launcher", "Aromage Jasmine", "Aromage Cananga",
            "Aromage Rosemary", "Aromage Bergamot", "Aroma Jar", "Bubble Barrier", "Aroma Garden", "Trick Box", "Humid Winds",
            "Dried Winds", "Performapal Silver Claw", "Performapal Salutiger"};
    static final String[] FILLER = {"Ookazi", "Tremendous Fire", "Dian Keto the Cure Master", "Mystical Space Typhoon", "Dark Hole",
            "Monster Reborn", "Mirror Force", "Book of Moon", "Gemini Elf"};

    static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 31) ids.add(RealDuel.card(FOCUS[rng.nextInt(FOCUS.length)]).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        Collections.shuffle(ids, new java.util.Random(rng.nextLong()));
        return new DuelDeck(ids, List.of());
    }

    @Test
    void botsPlayLotF() {
        FocusFuzzTest.run(400, 81000, CoreFFuzzTest::deck);
    }

    @Test
    void botsPlayLotFInTagDuels() {
        FocusFuzzTest.run(80, 82000, CoreFFuzzTest::deck, true);
    }
}
