package com.ygocraft.core;

import com.ygocraft.core.config.ServerConfig;
import com.ygocraft.core.config.ServerConfigParser;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ServerConfigTest {

    static ServerConfigParser.Result parseFile(Path p) throws Exception {
        try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) { return ServerConfigParser.parse(r); }
    }

    @Test
    void shippedDefaultAndDocumentedExampleAreValid() throws Exception {
        for (Path p : new Path[]{Path.of("..", "mod", "src", "main", "resources", "ygocraft", "server.default.json"),
                Path.of("..", "docs", "config", "server.example.json")}) {
            ServerConfigParser.Result r = parseFile(p);
            assertTrue(r.warnings().isEmpty(), () -> p + " : " + r.warnings());
            assertEquals(8000, r.config().duel().startingLp());
            assertEquals(500, r.config().economy().startingBalance());
        }
        // liste conseillée jusqu'à DCR (docs/banlists/after-dcr.md), identique dans la config par défaut et l'exemple
        for (Path p : new Path[]{Path.of("..", "mod", "src", "main", "resources", "ygocraft", "server.default.json"),
                Path.of("..", "docs", "config", "server.example.json")}) {
            ServerConfig c = parseFile(p).config();
            assertEquals(1, c.banlist().maxCopies(55144522L, 3), p + " : Pot of Greed limitée");
            assertEquals(0, c.banlist().maxCopies(12580477L, 3), "Raigeki interdite");
            assertEquals(2, c.banlist().maxCopies(71044499L, 3), "Nobleman of Crossout semi-limitée");
            assertEquals(1, c.banlist().maxCopies(83764718L, 3), "Monster Reborn limitée");
            assertEquals(0, c.banlist().maxCopies(41482598L, 3), "Mirage of Nightmare interdite (PGD)");
            assertEquals(1, c.banlist().maxCopies(83555666L, 3), "Ring of Destruction limitée (PGD)");
            assertEquals(2, c.banlist().maxCopies(14087893L, 3), "Book of Moon semi-limitée (PGD)");
            assertEquals(0, c.banlist().maxCopies(34206604L, 3), "Magical Scientist interdite (MFC)");
            assertEquals(1, c.banlist().maxCopies(71413901L, 3), "Breaker the Magical Warrior limitée (MFC)");
            assertEquals(1, c.banlist().maxCopies(33184167L, 3), "Tribe-Infecting Virus limitée (MFC)");
            assertEquals(1, c.banlist().maxCopies(82732705L, 3), "Skill Drain limitée (DCR)");
            assertEquals(2, c.banlist().maxCopies(29843091L, 3), "Ojama Trio semi-limitée (DCR)");
        }
    }

    @Test
    void missingFieldsFallBackToDefaultsAndBadValuesAreReported() {
        ServerConfigParser.Result r = ServerConfigParser.parse(new StringReader("""
                { "unlock": { "mode": "weird", "current_date": "pas-une-date" },
                  "duel": { "duel_disk_max_range": 50, "starting_lp": -3 },
                  "banlist": { "forbidden": [123, "abc"] } }"""));
        ServerConfig c = r.config();
        assertEquals("fixed", c.unlock().mode());
        assertEquals(20, c.duel().duelDiskMaxRange(), "portée bornée à 10-20 blocs");
        assertEquals(8000, c.duel().startingLp());
        assertEquals(0, c.banlist().maxCopies(123L, 3));
        assertEquals(40, c.deckRules().minMain());
        assertTrue(c.requireClientMod(), "par défaut, le mod est exigé côté client");
        assertTrue(c.downloadUrl().startsWith("https://"));
        assertTrue(r.warnings().size() >= 4, r.warnings()::toString);
    }

    @Test
    void progressiveUnlockAdvancesByStep() {
        ServerConfig c = ServerConfigParser.parse(new StringReader("""
                { "unlock": { "mode": "progressive", "progressive": {
                   "start_real_date": "2026-12-01", "start_format_date": "2002-03-08",
                   "days_per_step": 14, "step_months": 3 } } }""")).config();
        assertEquals(LocalDate.of(2002, 3, 8), c.unlock().formatDate(LocalDate.of(2026, 12, 10)));
        assertEquals(LocalDate.of(2002, 6, 8), c.unlock().formatDate(LocalDate.of(2026, 12, 15)));
        assertEquals(LocalDate.of(2002, 9, 8), c.unlock().formatDate(LocalDate.of(2026, 12, 29)));
        assertEquals(LocalDate.of(2002, 3, 8), c.unlock().formatDate(LocalDate.of(2026, 1, 1)), "avant le début : date de départ");
    }
}
