package com.ygocraft.core;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.cards.mrd.MrdScripts;
import com.ygocraft.cards.mrl.MrlScripts;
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

/** Toutes les cartes à effet de Legacy of Darkness (LOD) (Magies, Pièges, monstres à effet) ont un script. */
class LodScriptCoverageTest {
    @Test
    void everyLodEffectCardHasAScript() throws Exception {
        List<CardData> cards;
        try (Reader r = Files.newBufferedReader(LobDataAndBotTest.DATA.resolve("cards/lod.json"), StandardCharsets.UTF_8)) {
            cards = CardJsonParser.parseCards(r, "cards/lod.json").cards();
        }
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        MrdScripts.registerAll(scripts);
        MrlScripts.registerAll(scripts);
        com.ygocraft.cards.psv.PsvScripts.registerAll(scripts);
        com.ygocraft.cards.lon.LonScripts.registerAll(scripts);
        com.ygocraft.cards.lod.LodScripts.registerAll(scripts);
        // Monstres Normaux et Fusions sans effet (le texte ne liste que les matériels) n'ont pas besoin de script.
        List<String> missing = cards.stream()
                .filter(c -> !c.isNormalMonster() && !(c.isMonster() && c.monster().frame() == MonsterFrame.FUSION))
                .filter(c -> !scripts.has(c.id()))
                .map(c -> c.id() + " " + c.name()).toList();
        assertTrue(missing.isEmpty(), () -> "cartes LOD sans script : " + missing);
        long effects = cards.stream().filter(c -> !c.isNormalMonster() && !(c.isMonster() && c.monster().frame() == MonsterFrame.FUSION)).count();
        assertTrue(effects >= 80, "au moins 80 cartes à effet attendues, trouvées " + effects);
    }
}
