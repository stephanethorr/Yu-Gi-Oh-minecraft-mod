package com.ygocraft.tools;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ScriptWorklistTest {
    static final Path ROOT = Path.of("..");

    @Test
    void finishedSetsHaveNothingLeftToScript() throws Exception {
        for (String set : new String[]{"lob", "mrd", "mrl"}) {
            var work = ScriptWorklist.build(ROOT, set);
            assertFalse(work.isEmpty(), set);
            assertTrue(work.stream().allMatch(ScriptWorklist.Entry::scripted),
                    () -> set + " : " + work.stream().filter(e -> !e.scripted()).map(e -> e.card().name()).toList());
        }
    }

    @Test
    void similarityFindsTheMatchingModelWithItsLocation() throws Exception {
        assertTrue(ScriptWorklist.similarity("Inflict 500 damage to your opponent's Life Points.",
                "Inflict 1000 damage to your opponent's Life Points.") > 0.9, "les nombres ne comptent pas");
        assertTrue(ScriptWorklist.similarity("Destroy all monsters on the field.", "Draw 2 cards.") < 0.2);
        var locations = ScriptWorklist.scriptLocations(ROOT);
        String raigeki = locations.get(12580477L);
        assertNotNull(raigeki);
        assertTrue(raigeki.matches("engine/src/main/java/com/ygocraft/cards/.+\\.java:\\d+"), raigeki);
    }

    @Test
    void markdownAndScaffoldCarryTheExactCardText(@TempDir Path tmp) throws Exception {
        var work = ScriptWorklist.build(ROOT, "mrl");
        // on simule une extension dont rien n'est encore scripté
        var todo = work.stream().map(e -> new ScriptWorklist.Entry(e.card(), e.batch(), false, e.similar())).toList();
        String md = ScriptWorklist.markdown("mrl", todo);
        assertTrue(md.contains("Cyber Jar") && md.contains("34124316L"), md.substring(0, 300));
        assertTrue(md.contains("https://github.com/ProjectIgnis/CardScripts/blob/master/official/c34124316.lua"), "lien de référence");
        var created = ScriptWorklist.scaffold(tmp, "zzz", todo);
        assertEquals(2, created.size());
        String src = Files.readString(created.getFirst());
        assertTrue(src.contains("public final class ZzzScripts") && src.contains("// Cyber Jar (34124316L)"));
        assertTrue(src.lines().allMatch(l -> l.length() <= 120), "lignes ≤ 120 colonnes");
        assertTrue(ScriptWorklist.scaffold(tmp, "zzz", todo).isEmpty(), "jamais d'écrasement");
    }
}
