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

/** Toutes les cartes à effet de DT07B (Magies, Pièges, monstres à effet, Fusions à effet) ont un script. */
class Dt07bScriptCoverageTest {
    @Test
    void everyDt07bEffectCardHasAScript() throws Exception {
        List<CardData> cards;
        try (Reader r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("cards/dt07b.json"), StandardCharsets.UTF_8)) {
            cards = CardJsonParser.parseCards(r, "cards/dt07b.json").cards();
        }
        CardScriptRegistry scripts = RealDuel.scripts();
        List<String> missing = cards.stream()
                .filter(CardData::needsScript)
                .filter(c -> !scripts.has(c.id()) && !Pending.IDS.contains(c.id()))
                .map(c -> c.id() + " " + c.name()).toList();
        assertTrue(missing.isEmpty(), () -> "cartes DT07B sans script : " + missing);
    }
}
