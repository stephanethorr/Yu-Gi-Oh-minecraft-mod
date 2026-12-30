package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Parties de bots avec les cartes du lot E (NECH), dont des Duels en Équipe. */
class NechEFuzzTest {
    private static final String[] MAIN = {"Satellarknight Sirius", "Satellarknight Procyon", "Satellarknight Betelgeuse",
            "Satellarknight Vega", "Satellarknight Deneb", "Satellarknight Altair", "Satellarknight Unukalhai",
            "Taotie, Shadow of the Yang Zing", "Jiaotu, Darkness of the Yang Zing", "Chiwen, Light of the Yang Zing",
            "Bi'an, Earth of the Yang Zing", "Yang Zing Brutality", "Merlin", "Noble Knight Medraut", "Noble Knight Borz",
            "Naturia Sacred Tree", "Naturia Butterfly", "Naturia Pineapple", "SZW - Fenrir Sword", "Punch-in-the-Box", "Night Dragolich",
            "Shogi Lance", "Shogi Lance", "Unmasked Dragon", "Dark Hole", "Mirror Force", "Raigeki Break", "Monster Reborn",
            "Foolish Burial", "Skill Drain", "Gemini Elf", "Black Luster Ritual"};
    private static final String[] EXTRA = {"Yazi, Evil of the Yang Zing", "Stellarknight Triverr", "Herald of the Arc Light",
            "Dark Rebellion Xyz Dragon", "Number 39: Utopia", "Artorigus, King of the Noble Knights", "Baxia, Brightness of the Yang Zing"};

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>();
        while (ids.size() < 40) ids.add(RealDuel.card(MAIN[rng.nextInt(MAIN.length)]).id());
        List<Long> extra = new ArrayList<>();
        for (String n : EXTRA) for (int i = 0; i < 2; i++) extra.add(RealDuel.card(n).id());
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuelsWithTheseCardsNeverBreakTheEngine() {
        FocusFuzzTest.run(200, 940_301, NechEFuzzTest::deck);
    }

    @Test
    void teamDuelsWithTheseCards() {
        FocusFuzzTest.run(20, 940_901, NechEFuzzTest::deck, true);
    }
}
