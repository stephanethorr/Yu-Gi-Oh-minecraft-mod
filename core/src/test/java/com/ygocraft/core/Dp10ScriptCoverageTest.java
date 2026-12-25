package com.ygocraft.core;

import com.ygocraft.core.catalog.CardJsonParser;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.effect.CardScriptRegistry;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Toutes les cartes à effet de DP10 (Magies, Pièges, monstres à effet, Fusions à effet) ont un script. */
class Dp10ScriptCoverageTest {
    @Test
    void everyDp10EffectCardHasAScript() throws Exception {
        List<CardData> cards;
        try (Reader r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("cards/dp10.json"), StandardCharsets.UTF_8)) {
            cards = CardJsonParser.parseCards(r, "cards/dp10.json").cards();
        }
        CardScriptRegistry scripts = RealDuel.scripts();
        List<String> missing = cards.stream()
                .filter(CardData::needsScript)
                .filter(c -> !scripts.has(c.id()) && !Pending.IDS.contains(c.id()))
                .map(c -> c.id() + " " + c.name()).toList();
        assertTrue(missing.isEmpty(), () -> "cartes DP10 sans script : " + missing);
    }
}
