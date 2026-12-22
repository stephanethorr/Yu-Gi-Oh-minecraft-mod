package com.ygocraft.core;

import com.google.gson.JsonParser;
import com.ygocraft.core.config.ServerConfig;
import com.ygocraft.core.config.ServerConfigParser;
import com.ygocraft.core.rules.BanRule;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.CardKind;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BanRuleTest {
    private static CardData monster(long id, MonsterFrame frame, MonsterRace race, int level, int atk, int def) {
        return new CardData(id, "Test Dragon", CardKind.MONSTER,
                new MonsterData(frame, Set.of(), Attribute.LIGHT, race, level, atk, def), null, null, "text");
    }

    private static final CardData BIG_DRAGON = monster(1, MonsterFrame.NORMAL, MonsterRace.DRAGON, 8, 3000, 2500);
    private static final CardData SMALL_DRAGON = monster(2, MonsterFrame.EFFECT, MonsterRace.DRAGON, 3, 1200, 700);
    private static final CardData UNKNOWN_ATK = monster(3, MonsterFrame.EFFECT, MonsterRace.FIEND, 4, -1, -1);

    private static BanRule rule(String json, List<String> warnings) {
        return BanRule.parse(JsonParser.parseString(json).getAsJsonObject(), warnings);
    }

    @Test void allCriteriaOfARuleMustMatchAndAListMeansAnyOfThem() {
        BanRule r = rule("{ \"_comment\": \"x\", \"race\": [\"dragon\", \"zombie\"], \"atk_min\": 3000 }", new ArrayList<>());
        assertTrue(r.matches(BIG_DRAGON));
        assertFalse(r.matches(SMALL_DRAGON));
    }

    @Test void statsAndTypes() {
        List<String> w = new ArrayList<>();
        assertTrue(rule("{\"level_min\": 7}", w).matches(BIG_DRAGON));
        assertTrue(rule("{\"def_max\": 700}", w).matches(SMALL_DRAGON));
        assertTrue(rule("{\"frame\": \"normal\", \"attribute\": \"light\"}", w).matches(BIG_DRAGON));
        assertTrue(rule("{\"name_contains\": \"dragon\"}", w).matches(BIG_DRAGON));
        assertTrue(rule("{\"ids\": [2]}", w).matches(SMALL_DRAGON));
        assertFalse(rule("{\"atk_max\": 5000}", w).matches(UNKNOWN_ATK), "ATK « ? » : aucune borne");
        assertFalse(rule("{\"kind\": \"spell\"}", w).matches(BIG_DRAGON));
        assertFalse(rule("{\"rank_min\": 1}", w).matches(BIG_DRAGON), "pas un Xyz");
        assertEquals(List.of(), w);
    }

    @Test void aTypoIgnoresTheWholeRuleInsteadOfBanningMore() {
        List<String> w = new ArrayList<>();
        assertNull(rule("{\"race\": \"dragon\", \"atk_mim\": 3000}", w));
        assertNull(rule("{\"race\": \"dragoon\"}", w));
        assertNull(rule("{}", w));
        assertEquals(3, w.size());
    }

    @Test void everyExampleShippedInTheDefaultConfigIsValid() throws Exception {
        java.nio.file.Path file = java.nio.file.Path.of("..", "mod/src/main/resources/ygocraft/server.default.json");
        if (!java.nio.file.Files.exists(file)) file = java.nio.file.Path.of("mod/src/main/resources/ygocraft/server.default.json");
        var examples = JsonParser.parseString(java.nio.file.Files.readString(file)).getAsJsonObject()
                .getAsJsonObject("banlist").getAsJsonArray("_exemples_ban_rules");
        List<String> w = new ArrayList<>();
        examples.forEach(e -> BanRule.parse(e.getAsJsonObject(), w));
        assertEquals(List.of(), w);
    }

    @Test void serverConfigReadsTheRules() {
        ServerConfigParser.Result r = ServerConfigParser.parse(new StringReader(
                "{ \"banlist\": { \"ban_rules\": [ {\"frame\": \"synchro\"}, {\"nope\": 1} ] } }"));
        ServerConfig c = r.config();
        assertEquals(1, c.banRules().size());
        assertEquals(1, r.warnings().size());
    }
}
