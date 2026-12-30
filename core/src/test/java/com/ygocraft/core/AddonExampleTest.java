package com.ygocraft.core;

import com.ygocraft.core.booster.BoosterJsonParser;
import com.ygocraft.core.catalog.CardJsonParser;
import com.ygocraft.core.config.ServerConfigParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Les données de l'add-on d'exemple (examples/addon) restent lisibles, et les listes de datapack sont comprises. */
class AddonExampleTest {
    private static final Path DATA = Path.of("../examples/addon/src/main/resources/data/ygocraft_addon_example/ygocraft");

    @Test
    void exampleDataParses() throws IOException {
        try (var set = Files.newBufferedReader(DATA.resolve("sets/addon.json"))) {
            assertEquals("ADDN", CardJsonParser.parseSet(set, "set").code());
        }
        try (var cards = Files.newBufferedReader(DATA.resolve("cards/addon.json"))) {
            assertEquals(990000001L, CardJsonParser.parseCards(cards, "cards").cards().iterator().next().id());
        }
        try (var booster = Files.newBufferedReader(DATA.resolve("boosters/addon.json"))) {
            BoosterJsonParser.parseBooster("ygocraft_addon_example:addon", booster);
        }
        try (var list = Files.newBufferedReader(DATA.resolve("banlists/addon.json"))) {
            List<String> warnings = new ArrayList<>();
            assertEquals(Set.of(990000001L), ServerConfigParser.parseBanlist(list, warnings).semiLimited());
            assertTrue(warnings.isEmpty());
        }
    }

    @Test
    void badIdsInADatapackListAreReportedAndSkipped() {
        List<String> warnings = new ArrayList<>();
        var list = ServerConfigParser.parseBanlist(new StringReader("{\"forbidden\": [12, \"abc\"]}"), warnings);
        assertEquals(Set.of(12L), list.forbidden());
        assertEquals(1, warnings.size());
    }
}
