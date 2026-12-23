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

/** Toutes les cartes à effet de PTDN (Magies, Pièges, monstres à effet, Fusions à effet) ont un script. */
class PtdnScriptCoverageTest {
    @Test
    void everyPtdnEffectCardHasAScript() throws Exception {
        List<CardData> cards;
        try (Reader r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("cards/ptdn.json"), StandardCharsets.UTF_8)) {
            cards = CardJsonParser.parseCards(r, "cards/ptdn.json").cards();
        }
        CardScriptRegistry scripts = new CardScriptRegistry();
        // TODO : enregistrer ici les scripts de TOUTES les extensions précédentes, puis :
        com.ygocraft.cards.ptdn.PtdnScripts.registerAll(scripts);
        List<String> missing = cards.stream()
                .filter(CardData::needsScript)
                .filter(c -> !scripts.has(c.id()))
                .map(c -> c.id() + " " + c.name()).toList();
        assertTrue(missing.isEmpty(), () -> "cartes PTDN sans script : " + missing);
    }
}
