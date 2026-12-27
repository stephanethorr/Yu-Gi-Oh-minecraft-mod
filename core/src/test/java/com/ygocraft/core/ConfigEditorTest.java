package com.ygocraft.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ygocraft.core.config.ConfigEditor;
import com.ygocraft.core.config.ConfigEditor.Setting;
import com.ygocraft.core.config.ConfigEditor.Status;
import com.ygocraft.core.config.ServerConfigParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConfigEditorTest {
    @TempDir Path dir;

    private static String read(String repoPath) throws IOException {
        Path p = Path.of("..").resolve(repoPath);
        return Files.readString(p);
    }

    private static JsonObject defaults() throws IOException {
        return JsonParser.parseString(read("mod/src/main/resources/ygocraft/server.default.json")).getAsJsonObject();
    }

    private static void leaves(JsonObject o, String prefix, List<String> out) {
        for (var e : o.entrySet()) {
            if (e.getKey().startsWith("_")) continue;
            String path = prefix + e.getKey();
            if (e.getValue().isJsonObject() && ConfigEditor.setting(path) == null) leaves(e.getValue().getAsJsonObject(), path + ".", out);
            else out.add(path);
        }
    }

    @Test
    void everyKeyOfTheExampleAndDefaultFilesIsEditable() throws IOException {
        for (String file : List.of("docs/config/server.example.json", "mod/src/main/resources/ygocraft/server.default.json")) {
            List<String> paths = new ArrayList<>();
            leaves(JsonParser.parseString(read(file)).getAsJsonObject(), "", paths);
            paths.remove("config_version");                       // numéro de format, pas un réglage
            for (String p : paths) assertNotNull(ConfigEditor.setting(p), file + " : " + p);
        }
        JsonObject d = defaults();
        for (Setting s : ConfigEditor.SETTINGS)
            assertTrue(ConfigEditor.isValid(s, ConfigEditor.get(d, s.path())), "défaut : " + s.path());
    }

    /** Une autre valeur valide que la valeur par défaut, et une valeur invalide. */
    private static String[] samples(Setting s) {
        return switch (s.type()) {
            case BOOL -> new String[]{"false", "\"oui\""};
            case INT -> s.path().endsWith("min_main") ? new String[]{"20", "0"} : s.path().endsWith("max_main") ? new String[]{"70", "1.5"}
                    : s.path().endsWith(".min") ? new String[]{"1", "-1"} : s.path().endsWith(".max") ? new String[]{"900", "-1"}
                    : new String[]{s.max() < 100 ? String.valueOf(s.max() == 20 ? 12 : 3) : "77", String.valueOf(s.min() - 1)};
            case DECIMAL -> new String[]{"0.5", "1.5"};
            case DATE -> new String[]{"\"2005-03-01\"", "\"2005-13-01\""};
            case TEXT -> new String[]{"\"Étoiles\"", "\"  \""};
            case URL -> new String[]{"\"https://example.org/{id}.jpg\"", "\"https://example.org/x.jpg\""};
            case CHOICE -> new String[]{"\"progressive\"", "\"random\""};
            case CATEGORIES, BOOSTERS, UNLOCKS -> new String[]{"[\"ygocraft:lob_classic\"]", "[\"a b\"]"};
            case TYPES -> new String[]{"[\"fusion\"]", "[\"effect\"]"};
            case CARDS -> new String[]{"[12580477]", "[\"Raigeki\"]"};
            case RULES -> new String[]{"[{\"race\":\"dragon\",\"atk_min\":2000}]", "[{\"rase\":\"dragon\"}]"};
            case PRICES -> new String[]{"{\"ygocraft:lob_classic\":150}", "{\"ygocraft:lob_classic\":-1}"};
        };
    }

    @Test
    void eachSettingRoundTripsAndRejectsBadValuesKeepingUnknownKeys() throws IOException {
        JsonObject defaults = defaults();
        String original = "{\"_comment\":\"garde-moi\",\"mon_mod\":{\"x\":1},\"unlock\":{\"_comment\":\"ici\",\"inconnu\":2}}";
        Path file = dir.resolve("server.json");
        for (Setting s : ConfigEditor.SETTINGS) {
            Files.writeString(file, original);
            String[] sample = samples(s);
            JsonObject changes = new JsonObject();
            changes.add(s.path(), JsonParser.parseString(sample[1]));
            assertEquals(Status.INVALID, ConfigEditor.save(file, ConfigEditor.version(original), changes, defaults).status(), s.path());
            assertEquals(original, Files.readString(file), "rien d'écrit : " + s.path());

            JsonElement good = JsonParser.parseString(sample[0]);
            changes.add(s.path(), good);
            var result = ConfigEditor.save(file, ConfigEditor.version(original), changes, defaults);
            assertEquals(Status.SAVED, result.status(), s.path() + " " + result.detail());
            String saved = Files.readString(file);
            JsonObject root = JsonParser.parseString(saved).getAsJsonObject();
            assertEquals(good, ConfigEditor.get(root, s.path()), s.path());
            assertEquals("garde-moi", root.get("_comment").getAsString());
            assertEquals(1, ConfigEditor.get(root, "mon_mod.x").getAsInt());
            assertEquals(2, ConfigEditor.get(root, "unlock.inconnu").getAsInt());
            assertEquals("ici", ConfigEditor.get(root, "unlock._comment").getAsString());
            assertTrue(ServerConfigParser.parse(new StringReader(saved)).warnings().isEmpty(), s.path());
        }
        assertFalse(Files.exists(dir.resolve("server.json.tmp")));
    }

    @Test
    void progressiveDateStartsFromTheFormatDateAndNeverJumps() throws IOException {
        Path file = dir.resolve("server.json");
        Files.writeString(file, "{\"unlock\":{\"mode\":\"progressive\",\"progressive\":{\"start_format_date\":\"2004-01-01\"}}}");
        ConfigEditor.upgradeFile(file);                                      // ancien fichier : date reprise, départ noté
        JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        assertEquals("2004-01-01", ConfigEditor.get(root, "unlock.current_date").getAsString());
        assertNull(ConfigEditor.get(root, "unlock.progressive.start_format_date"));
        var day = java.time.LocalDate.parse(ConfigEditor.get(root, "unlock.progressive.start_real_date").getAsString());

        JsonObject pace = new JsonObject();
        pace.addProperty("unlock.progressive.days_per_step", 7);
        ConfigEditor.apply(root, pace, day.plusDays(28));                    // 2 paliers de 14 jours : +6 mois
        var unlock = ServerConfigParser.parse(new StringReader(root.toString())).config().unlock();
        assertEquals("2004-07-01", unlock.formatDate(day.plusDays(28)).toString());
        assertEquals("2004-10-01", unlock.formatDate(day.plusDays(35)).toString());

        JsonObject date = new JsonObject();
        date.addProperty("unlock.current_date", "2002-03-08");
        ConfigEditor.apply(root, date, day.plusDays(100));                   // nouvelle date : on repart d'aujourd'hui
        unlock = ServerConfigParser.parse(new StringReader(root.toString())).config().unlock();
        assertEquals("2002-03-08", unlock.formatDate(day.plusDays(100)).toString());
    }

    @Test
    void refusesUnknownSettingCrossedBoundsAndChangedFile() throws IOException {
        Path file = dir.resolve("server.json");
        Files.writeString(file, "{}");
        String version = ConfigEditor.version("{}");
        JsonObject unknown = new JsonObject();
        unknown.addProperty("duel.cheat", 1);
        assertEquals(Status.INVALID, ConfigEditor.save(file, version, unknown, defaults()).status());
        JsonObject crossed = new JsonObject();
        crossed.addProperty("deck_rules.min_main", 61);
        assertEquals(Status.INVALID, ConfigEditor.save(file, version, crossed, defaults()).status());
        Files.writeString(file, "{\"a\":1}");
        JsonObject ok = new JsonObject();
        ok.addProperty("duel.starting_lp", 4000);
        assertEquals(Status.CONFLICT, ConfigEditor.save(file, version, ok, defaults()).status());
        assertEquals("{\"a\":1}", Files.readString(file));
    }
}
