package com.ygocraft.core;

import com.ygocraft.core.catalog.CardJsonParser;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.card.CardData;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.Stream;

/** Bots avec TOUTES les cartes SHSP mélangées : interactions entre lots. */
class ShspVerifFuzzTest {
    private static final List<CardData> CARDS = Stream.of("shsp", "shspsp", "j1312", "yf05", "yz04", "priop", "lvalsp")
            .flatMap(set -> read(set).stream()).toList();
    private static final String[] FILLER = {"Sangan", "Dark Magician", "Blue-Eyes White Dragon", "Summoned Skull", "Kuriboh",
            "Magical Hats", "Dark Hole", "Mystical Space Typhoon", "Monster Reborn", "Mirror Force", "Book of Moon", "Raigeki"};

    private static List<CardData> read(String set) {
        try (Reader r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("cards/" + set + ".json"), StandardCharsets.UTF_8)) {
            return CardJsonParser.parseCards(r, set).cards();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static DuelDeck deck(SplittableRandom rng) {
        List<CardData> main = CARDS.stream().filter(c -> !c.isExtraDeck()).toList(), extra = CARDS.stream().filter(CardData::isExtraDeck).toList();
        List<Long> ids = new ArrayList<>(), ex = new ArrayList<>();
        while (ids.size() < 32) ids.add(main.get(rng.nextInt(main.size())).id());
        while (ids.size() < 40) ids.add(RealDuel.card(FILLER[rng.nextInt(FILLER.length)]).id());
        while (ex.size() < 15) ex.add(extra.get(rng.nextInt(extra.size())).id());
        return new DuelDeck(ids, ex);
    }

    @Test
    void botsPlayEveryLotTogether() {
        FocusFuzzTest.run(600, 961_000, ShspVerifFuzzTest::deck);
    }

    @Test
    void botsPlayEveryLotTogetherInTeams() {
        FocusFuzzTest.run(150, 962_000, ShspVerifFuzzTest::deck, true);
    }
}
