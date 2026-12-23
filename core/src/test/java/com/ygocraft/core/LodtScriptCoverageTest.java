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

/** Toutes les cartes à effet de LODT (Magies, Pièges, monstres à effet, Fusions à effet) ont un script. */
class LodtScriptCoverageTest {
    static final int STILL_TO_SCRIPT = 0;     // à baisser à chaque lot (0 = extension finie)

    @Test
    void everyLodtEffectCardHasAScript() throws Exception {
        List<CardData> cards;
        try (Reader r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("cards/lodt.json"), StandardCharsets.UTF_8)) {
            cards = CardJsonParser.parseCards(r, "cards/lodt.json").cards();
        }
        CardScriptRegistry scripts = RealDuel.scripts();          // toutes les extensions (réimpressions comprises)
        List<String> missing = cards.stream()
                .filter(CardData::needsScript)
                .filter(c -> !scripts.has(c.id()))
                .map(c -> c.id() + " " + c.name()).toList();
        // 0 = extension finie.
        assertEquals(STILL_TO_SCRIPT, missing.size(), () -> "cartes LODT sans script : " + missing);
    }
}
