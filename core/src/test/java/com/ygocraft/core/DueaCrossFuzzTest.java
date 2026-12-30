package com.ygocraft.core;

import com.ygocraft.core.catalog.CardJsonParser;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.card.CardData;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/** Fuzz croisé entre lots : decks tirés dans tout DUEA, avec des cartes qui redirigent les envois au Cimetière. */
class DueaCrossFuzzTest {
    private static final List<Long> MAIN = new ArrayList<>(), EXTRA = new ArrayList<>();

    static {
        try (Reader r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("cards/duea.json"), StandardCharsets.UTF_8)) {
            for (CardData c : CardJsonParser.parseCards(r, "cards/duea.json").cards()) (c.isExtraDeck() ? EXTRA : MAIN).add(c.id());
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        for (String n : new String[] {"Macro Cosmos", "Dimensional Fissure", "Skill Drain", "Monster Reborn", "Book of Moon", "Mystical Space Typhoon"})
            MAIN.add(RealDuel.card(n).id());
    }

    private static DuelDeck deck(SplittableRandom rng) {
        List<Long> ids = new ArrayList<>(), extra = new ArrayList<>();
        while (ids.size() < 40) ids.add(MAIN.get(rng.nextInt(MAIN.size())));
        while (extra.size() < 15) extra.add(EXTRA.get(rng.nextInt(EXTRA.size())));
        return new DuelDeck(ids, extra);
    }

    @Test
    void randomDuels() { FocusFuzzTest.run(Integer.getInteger("ygocraft.cross.duels", 300), 700_001, DueaCrossFuzzTest::deck); }

    @Test
    void teamDuels() { FocusFuzzTest.run(30, 700_701, DueaCrossFuzzTest::deck, true); }
}
