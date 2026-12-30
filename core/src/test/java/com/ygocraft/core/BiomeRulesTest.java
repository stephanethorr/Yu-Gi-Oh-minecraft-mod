package com.ygocraft.core;

import com.ygocraft.core.biome.BiomeRules;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

class BiomeRulesTest {
    private static List<BiomeRules.Rule> shipped() throws Exception {
        try (Reader r = Files.newBufferedReader(Path.of("../mod/src/main/resources/data/ygocraft/ygocraft/biomes/default.json"))) {
            return BiomeRules.parse(r);
        }
    }

    private static String rule(String biome, Set<String> tags, String dimension, boolean night) throws Exception {
        var p = BiomeRules.pick(shipped(), new BiomeRules.Place(biome, tags, "minecraft:" + dimension, night), new SplittableRandom(1));
        return p == null ? null : p.rule().id();
    }

    @Test
    void placePicksTheRightRule() throws Exception {
        assertEquals("water", rule("minecraft:ocean", Set.of("minecraft:is_ocean"), "overworld", false));
        assertEquals("night", rule("minecraft:ocean", Set.of("minecraft:is_ocean"), "overworld", true));
        assertEquals("nether", rule("minecraft:nether_wastes", Set.of(), "the_nether", true));
        assertEquals("end", rule("minecraft:the_end", Set.of(), "the_end", false));
        assertNull(rule("minecraft:mushroom_fields", Set.of(), "overworld", false));
    }
}
