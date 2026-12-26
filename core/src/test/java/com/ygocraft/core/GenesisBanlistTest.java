package com.ygocraft.core;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** docs/banlists/genesis.json : liste spéciale non appliquée par le mod, pour le pool jusqu'à The Duelist Genesis. */
class GenesisBanlistTest {
    @Test
    void everyCardWasReleasedByTheDuelistGenesisOnceAndIsExplained() throws IOException {
        Path data = Path.of("..", "mod", "src", "main", "resources", "data", "ygocraft", "ygocraft");
        LocalDate cut = LocalDate.parse("2008-09-02");
        Set<Long> pool = new HashSet<>();
        try (var sets = Files.list(data.resolve("sets"))) {
            for (Path f : sets.toList()) {
                if (LocalDate.parse(JsonParser.parseString(Files.readString(f)).getAsJsonObject().get("release_date").getAsString()).isAfter(cut)) continue;
                for (var c : JsonParser.parseString(Files.readString(data.resolve("cards").resolve(f.getFileName()))).getAsJsonObject().getAsJsonArray("cards"))
                    pool.add(c.getAsJsonObject().get("id").getAsLong());
            }
        }
        var list = JsonParser.parseString(Files.readString(Path.of("..", "docs", "banlists", "genesis.json"))).getAsJsonObject().getAsJsonObject("banlist");
        String doc = Files.readString(Path.of("..", "docs", "banlists", "genesis.md"));
        Set<Long> seen = new HashSet<>();
        for (String key : new String[]{"forbidden", "limited", "semi_limited"})
            for (var e : list.getAsJsonArray(key)) {
                long id = e.getAsLong();
                assertTrue(seen.add(id), "en double : " + id);
                assertTrue(pool.contains(id), "sortie après The Duelist Genesis : " + id);
                assertTrue(doc.contains("| " + RealDuel.catalog().get(id).name() + " |"), "sans raison : " + id);
            }
    }
}
