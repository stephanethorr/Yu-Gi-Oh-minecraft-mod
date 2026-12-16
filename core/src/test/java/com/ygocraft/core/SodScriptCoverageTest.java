package com.ygocraft.core;

import com.ygocraft.core.catalog.CardJsonParser;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Toutes les cartes à effet de SOD (Magies, Pièges, monstres à effet) ont un script. */
class SodScriptCoverageTest {
    static final int STILL_TO_SCRIPT = 1;    // Muko : il faudrait déclarer « pioche » sur tous les effets de pioche (voir CARD_FIDELITY)

    @Test
    void everySodEffectCardHasAScript() throws Exception {
        List<CardData> cards;
        try (Reader r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("cards/sod.json"), StandardCharsets.UTF_8)) {
            cards = CardJsonParser.parseCards(r, "cards/sod.json").cards();
        }
        CardScriptRegistry scripts = RealDuel.scripts();          // toutes les extensions (réimpressions comprises)
        List<String> missing = cards.stream()
                .filter(c -> !c.isNormalMonster() && !(c.isMonster() && c.monster().frame() == MonsterFrame.FUSION))
                .filter(c -> !scripts.has(c.id()))
                .map(c -> c.id() + " " + c.name()).toList();
        // SOD en cours : nombre de cartes encore sans script, à baisser à chaque lot (0 = extension finie).
        assertEquals(STILL_TO_SCRIPT, missing.size(), () -> "cartes SOD sans script : " + missing);
    }
}
