package com.ygocraft.core;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Gate Blocker ne bloque que les vrais Compteurs : toute nouvelle clé « shown_ » doit être rangée (COUNTER_KEYS ou affichage seul). */
class CounterKeysTest {
    /** Valeurs affichées qui ne sont PAS des Compteurs posés sur la carte. */
    private static final Set<String> DISPLAY_ONLY = Set.of("shown_attribute", "shown_castle", "shown_declared", "shown_ekibyo_left",
            "shown_end_phases", "shown_fog", "shown_messages", "shown_name", "shown_new_attribute", "shown_rising_sun",
            "shown_second_attack", "shown_shield", "shown_type");

    private static Set<String> keys(String text) {
        var m = Pattern.compile("\"(shown_[a-z0-9_]+)\"").matcher(text);
        Set<String> out = new TreeSet<>();
        while (m.find()) out.add(m.group(1));
        return out;
    }

    @Test
    void everyShownKeyIsACounterOrDeclaredDisplayOnly() throws IOException {
        Path root = Path.of(Files.isDirectory(Path.of("engine")) ? "." : "..").resolve("engine/src/main/java");
        String engine = Files.readString(root.resolve("com/ygocraft/engine/DuelEngine.java"));
        int from = engine.indexOf("COUNTER_KEYS = Set.of(");
        String declared = engine.substring(from, engine.indexOf(");", from));
        Set<String> used = new TreeSet<>();
        try (var files = Files.walk(root)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) used.addAll(keys(Files.readString(p)));
        }
        used.removeAll(keys(declared));
        // Compteurs déclarés par constante (EffectContext.A_COUNTER…)
        String context = Files.readString(root.resolve("com/ygocraft/engine/effect/EffectContext.java"));
        var constant = Pattern.compile("String (\\w+_COUNTER) = \"(shown_\\w+)\"").matcher(context);
        while (constant.find()) if (declared.contains(constant.group(1))) used.remove(constant.group(2));
        used.removeAll(DISPLAY_ONLY);
        assertTrue(used.isEmpty(), "clés à ranger dans DuelEngine.COUNTER_KEYS ou DISPLAY_ONLY : " + used);
    }
}
