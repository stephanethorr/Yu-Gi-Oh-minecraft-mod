package com.ygocraft.core;

import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterFrame;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** Joueurs aléatoires avec les cartes de TDGS et de ses petits produits : pas de blocage, menaces déclarées. */
class TdgsFuzzTest {
    @Test
    void randomPlayersUseTdgsCards() throws Exception {
        List<CardData> cards = new ArrayList<>();
        for (String set : new String[]{"tdgs", "cp07", "ct5a", "j609", "tdgsp"})
            try (Reader r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("cards/" + set + ".json"), StandardCharsets.UTF_8)) {
                cards.addAll(com.ygocraft.core.catalog.CardJsonParser.parseCards(r, set).cards());
            }
        List<Long> main = cards.stream().filter(c -> !extra(c)).map(CardData::id).toList(), extra = cards.stream().filter(TdgsFuzzTest::extra).map(CardData::id).toList();
        FocusFuzzTest.run(Integer.getInteger("ygocraft.fuzz.tdgs", 80), 800_001, rng -> {
            List<Long> ids = new ArrayList<>();
            while (ids.size() < 40) ids.add(rng.nextInt(5) == 0 ? RealDuel.card("Junk Synchron").id() : main.get(rng.nextInt(main.size())));
            return new DuelDeck(ids, extra);
        });
    }

    private static boolean extra(CardData c) {
        return c.isMonster() && (c.monster().frame() == MonsterFrame.FUSION || c.monster().frame() == MonsterFrame.SYNCHRO);
    }
}
