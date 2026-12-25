package com.ygocraft.core;

import com.ygocraft.core.catalog.CardJsonParser;
import com.ygocraft.engine.DuelDeck;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Interactions entre tranches : bots avec des decks tirés au hasard dans TOUTES les cartes de la série STBL → DPC5. */
class StblMergeFuzzTest {
    private static final String[] SETS = {"stblsp", "stbl", "jmps5", "ydt1", "jmps6", "j901", "dp10", "dt04", "storsp", "stor", "ymp1", "j903", "yg06", "sddl", "dpc5"};

    @Test
    void botsNeverBreakTheDuelWithEveryNewCardMixed() throws Exception {
        List<Long> main = new ArrayList<>(), extra = new ArrayList<>();
        for (String set : SETS)
            try (var r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("cards/" + set + ".json"), StandardCharsets.UTF_8)) {
                for (var c : CardJsonParser.parseCards(r, set).cards())
                    (c.isExtraDeck() ? extra : main).add(c.id());
            }
        java.util.function.Function<SplittableRandom, DuelDeck> decks = rng -> new DuelDeck(pick(main, 40, rng), pick(extra, 15, rng));
        FocusFuzzTest.run(100, 930_001, decks);
        FocusFuzzTest.run(20, 940_001, decks, true);       // Duel en Équipe
    }

    private static List<Long> pick(List<Long> from, int n, SplittableRandom rng) {
        List<Long> left = new ArrayList<>(from), out = new ArrayList<>();
        while (out.size() < n && !left.isEmpty()) out.add(left.remove(rng.nextInt(left.size())));
        return out;
    }
}
