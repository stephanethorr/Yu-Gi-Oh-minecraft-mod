package com.ygocraft.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Toute rareté des cartes existe dans la table, et chaque emplacement de booster peut tirer une carte (sinon le mod plante). */
class RarityDataTest {
    @Test
    void cardRaritiesAreDefinedAndBoosterSlotsAreNotEmpty() throws Exception {
        Path data = LobDataAndBotTest.DATA;
        Set<String> known = JsonParser.parseString(Files.readString(data.resolve("rarities/tcg_standard.json")))
                .getAsJsonObject().getAsJsonObject("rarities").keySet();
        Set<String> problems = new TreeSet<>();
        try (var files = Files.list(data.resolve("cards"))) {
            for (Path f : files.toList())
                for (var c : JsonParser.parseString(Files.readString(f)).getAsJsonObject().getAsJsonArray("cards")) {
                    String r = c.getAsJsonObject().get("rarity").getAsString();
                    if (!known.contains(r)) problems.add(f.getFileName() + " : rareté inconnue " + r);
                }
        }
        try (var files = Files.list(data.resolve("boosters"))) {
            for (Path f : files.toList())
                for (var s : JsonParser.parseString(Files.readString(f)).getAsJsonObject().getAsJsonArray("slots"))
                    if (((JsonObject) s).getAsJsonObject("weights").isEmpty()) problems.add(f.getFileName() + " : emplacement sans rareté");
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }
}
