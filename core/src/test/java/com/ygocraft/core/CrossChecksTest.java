package com.ygocraft.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ygocraft.engine.state.DuelView;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Oublis qu'aucun test de carte ne voit : clés des effets du Cimetière, affichage des marqueurs. */
class CrossChecksTest {
    /**
     * Un effet que le joueur active depuis le Cimetière doit avoir une clé {@code grave_…} : sinon le moteur ne le
     * propose que sur le Terrain, et il ne sert jamais.
     */
    @Test
    void graveyardIgnitionEffectsAreKeyedGrave() throws IOException {
        Pattern builder = Pattern.compile("\\bon\\(\"([a-z0-9_#]+)\",\\s*(?:EffectType\\.)?(?:IGNITION|QUICK)\\b(?:(?!\\bon\\(\")[^;])*+");
        Pattern inGrave = Pattern.compile("source\\(\\)\\.zone\\(\\) == (?:ZoneType\\.)?GRAVEYARD[^;]*?\\.resolve", Pattern.DOTALL);
        List<String> wrong = new ArrayList<>();
        int seen = 0;
        try (var files = Files.walk(Path.of("../engine/src/main/java/com/ygocraft/cards"))) {
            for (Path f : files.filter(x -> x.toString().endsWith(".java")).toList()) {
                Matcher m = builder.matcher(Files.readString(f));
                while (m.find()) {
                    if (!inGrave.matcher(m.group()).find()) continue;
                    seen++;
                    if (!m.group(1).startsWith("grave_")) wrong.add(f.getFileName() + " : " + m.group(1));
                }
            }
        }
        assertTrue(seen > 0, "aucun effet trouvé : le motif ne reconnaît plus les scripts");
        assertEquals(List.of(), wrong);
    }

    /** Chaque marqueur (constantes de {@link DuelView} et compteurs {@code shown_…}) a sa ligne en/fr ; les constantes, un glyphe. */
    @Test
    void everyMarkerHasAGlyphAndALanguageLine() throws Exception {
        String screen = Files.readString(Path.of("../mod/src/client/java/com/ygocraft/mod/client/screen/DuelScreen.java"));
        String glyphs = screen.substring(screen.indexOf("String shortMarker("), screen.indexOf("int markerColor("));
        Set<String> keys = new TreeSet<>(), missing = new TreeSet<>();
        List<java.lang.reflect.Field> constants = new ArrayList<>(List.of(DuelView.Marker.class.getFields()));
        constants.add(DuelView.class.getField("BLOCKED_ZONES"));
        for (var field : constants) {
            if (field.getType() != String.class) continue;
            String key = (String) field.get(null);
            keys.add(key.endsWith(":") ? key.substring(0, key.length() - 1) : key);   // préfixe (renamed:<nom>)
            if (!Pattern.compile("(case |startsWith\\()[^\n]*\\b" + field.getName() + "\\b").matcher(glyphs).find()) missing.add("glyphe : " + field.getName());
        }
        assertTrue(keys.size() > 8, "constantes non trouvées");
        Pattern shown = Pattern.compile("SHOWN_COUNTER \\+ \"([a-z_]+)\"|\"(shown_[a-z_]+)\"");
        try (var files = Files.walk(Path.of("../engine/src/main/java"))) {
            for (Path f : files.filter(x -> x.toString().endsWith(".java")).toList()) {
                Matcher m = shown.matcher(Files.readString(f));
                while (m.find()) {
                    String k = m.group(1) != null ? "shown_" + m.group(1) : m.group(2);
                    if (!k.equals("shown_")) keys.add(k);
                }
            }
        }
        for (String lang : List.of("en_us", "fr_fr")) {
            JsonObject strings = JsonParser.parseString(Files.readString(
                    Path.of("../mod/src/main/resources/assets/ygocraft/lang/" + lang + ".json"))).getAsJsonObject();
            for (String k : keys) if (!strings.has("ygocraft.ui.marker." + k)) missing.add(lang + " : ygocraft.ui.marker." + k);
        }
        assertEquals(Set.of(), missing);
    }

    /** Une clé en double écrase la première : deux cartes au même id d'effet afficheraient le même libellé. */
    @Test
    void langFilesHaveNoDuplicateKeys() throws Exception {
        Pattern key = Pattern.compile("(?m)^\\s*\"([^\"]+)\"\\s*:");
        for (String lang : List.of("en_us", "fr_fr")) {
            var seen = new java.util.HashSet<String>();
            Matcher m = key.matcher(Files.readString(
                    Path.of("../mod/src/main/resources/assets/ygocraft/lang/" + lang + ".json")));
            var twice = new java.util.ArrayList<String>();
            while (m.find()) if (!seen.add(m.group(1))) twice.add(m.group(1));
            assertEquals(List.of(), twice, lang);
        }
    }
}
