package com.ygocraft.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ygocraft.core.catalog.CardPrinting;
import com.ygocraft.core.catalog.CardSetInfo;
import com.ygocraft.core.catalog.InMemoryCardCatalog;
import com.ygocraft.core.config.ConfigEditor;
import com.ygocraft.core.config.ServerConfig;
import com.ygocraft.core.config.ServerConfigParser;
import com.ygocraft.core.deck.Deck;
import com.ygocraft.core.deck.DeckProblem;
import com.ygocraft.core.deck.DeckValidator;
import com.ygocraft.core.rules.UnlockPolicy;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.CardKind;
import com.ygocraft.engine.card.MonsterAbility;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BannedTypesTest {
    private static CardData monster(MonsterFrame frame, Set<MonsterAbility> abilities) {
        return new CardData(1, "M", CardKind.MONSTER,
                new MonsterData(frame, abilities, Attribute.LIGHT, MonsterRace.DRAGON, 4, 1000, 1000), null, null, "text");
    }

    private static ServerConfig parse(String json) {
        return ServerConfigParser.parse(new StringReader(json)).config();
    }

    @Test void everyTypeAndPendulumOfAnotherFrame() {
        for (MonsterFrame f : ServerConfig.BANNABLE_TYPES)
            assertEquals(f, ServerConfig.bannedType(monster(f, Set.of()), Set.of(f)));
        assertEquals(MonsterFrame.PENDULUM, ServerConfig.bannedType(
                monster(MonsterFrame.FUSION, Set.of(MonsterAbility.PENDULUM)), Set.of(MonsterFrame.PENDULUM)));
        assertNull(ServerConfig.bannedType(monster(MonsterFrame.EFFECT, Set.of()), Set.copyOf(ServerConfig.BANNABLE_TYPES)));
    }

    @Test void deckWithABannedTypeIsRefusedWithTheType() {
        var catalog = InMemoryCardCatalog.builder().card(monster(MonsterFrame.FUSION, Set.of()))
                .set(new CardSetInfo("T", "T", java.time.LocalDate.of(2002, 1, 1), "classic", 1))
                .printing(new CardPrinting(1, "T", "T-001", "common")).build();
        ServerConfig cfg = parse("{\"banlist\": {\"banned_types\": [\"fusion\"], \"use_recommended\": false}}");
        assertEquals(0, cfg.effectiveBanlist(catalog).maxCopies(1, 3), "bots et icônes : la carte est interdite");
        Deck deck = new Deck("d", "d", java.util.List.of(), java.util.List.of(1L), java.util.List.of());
        var problems = new DeckValidator(catalog, cfg.deckRules(), cfg.effectiveBanlist(catalog), UnlockPolicy.everythingUnlocked())
                .banTypes(cfg.effectiveBannedTypes()).validate(deck, id -> 3);
        var p = problems.stream().filter(x -> x.code() == DeckProblem.Code.TYPE_BANNED).findFirst().orElseThrow();
        assertEquals("ygocraft.frame.fusion", p.typeKey());
        assertEquals(Set.of(), parse("{\"banlist\": {\"banned_types\": [\"fusion\"], \"enforce_in_duels\": false}}")
                .effectiveBannedTypes());
    }

    @Test void savedAndReadBack(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("server.json");
        Files.writeString(file, "{}");
        JsonArray list = new JsonArray();
        list.add("xyz");
        list.add("link");
        JsonObject changes = new JsonObject();
        changes.add("banlist.banned_types", list);
        assertEquals(ConfigEditor.Status.SAVED,
                ConfigEditor.save(file, ConfigEditor.version("{}"), changes, new JsonObject()).status());
        assertEquals(Set.of(MonsterFrame.XYZ, MonsterFrame.LINK), parse(Files.readString(file)).bannedTypes());
        assertEquals(false, ConfigEditor.isValid(ConfigEditor.setting("banlist.banned_types"),
                JsonParser.parseString("[\"effect\"]")));
    }
}
