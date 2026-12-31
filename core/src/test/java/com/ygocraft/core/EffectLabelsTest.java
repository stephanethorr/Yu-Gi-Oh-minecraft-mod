package com.ygocraft.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.effect.EffectDefinition;
import com.ygocraft.engine.effect.EffectType;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Quand une carte a PLUSIEURS effets que le joueur active lui-même (ex. Dragon's Gunfire : « 800 dommages » ou
 * « détruire »), l'écran de duel affiche un bouton par effet avec le libellé {@code ygocraft.ui.action.activate.<clé>} :
 * chaque clé doit être traduite (anglais et français), sinon le joueur verrait un texte brut.
 */
class EffectLabelsTest {
    static final Set<EffectType> PLAYER_ACTIVATED = Set.of(EffectType.CARD_ACTIVATION, EffectType.IGNITION, EffectType.QUICK);

    @Test
    void everyEffectOfAMultiEffectCardHasATranslatedLabel() throws IOException {
        Set<String> missing = new TreeSet<>();
        for (String lang : List.of("en_us", "fr_fr")) {
            JsonObject strings = JsonParser.parseString(Files.readString(
                    Path.of("../mod/src/main/resources/assets/ygocraft/lang/" + lang + ".json"))).getAsJsonObject();
            for (CardData c : RealDuel.catalog().all()) {
                List<EffectDefinition> mine = RealDuel.scripts().effectsOf(c.id()).stream()
                        .filter(e -> PLAYER_ACTIVATED.contains(e.type())).toList();
                // une carte Pendule avec un effet de la main a toujours 2 boutons en main : « Activer (Échelle) » + le sien
                boolean pendulumFromHand = c.isMonster() && c.monster().isPendulum() && mine.stream().anyMatch(EffectDefinition::activateFromHand);
                if (mine.size() < 2 && !pendulumFromHand) continue;
                for (EffectDefinition e : mine) {
                    String key = "ygocraft.ui.action.activate." + e.key();
                    if (!strings.has(key)) missing.add(lang + " : " + key + " (" + c.name() + ")");
                    // bouton de la colonne d'actions : ~90 px au minimum → libellé court
                    else if (strings.get(key).getAsString().length() > 16)
                        missing.add(lang + " : " + key + " trop long pour un bouton (" + strings.get(key).getAsString() + ")");
                }
            }
        }
        assertTrue(missing.isEmpty(), "libellés manquants :\n" + String.join("\n", missing));
    }

    /**
     * Chaque clé de question / d'option écrite en toutes lettres dans le moteur ou un script de carte
     * ({@code "ygocraft.select.…"}, {@code "ygocraft.option.…"}) est traduite en anglais et en français. Les clés
     * construites (ex. {@code "ygocraft.option.pay_" + lp}) ne sont pas vérifiées ici.
     */
    @Test
    void everyLiteralPromptAndOptionKeyIsTranslated() throws IOException {
        java.util.regex.Pattern literal = java.util.regex.Pattern.compile("\"(ygocraft\\.(?:select|option)\\.[a-z0-9_]+)\"(?!\\s*\\+)");
        Set<String> used = new TreeSet<>();
        try (var files = Files.walk(Path.of("../engine/src/main/java"))) {
            for (Path f : files.filter(x -> x.toString().endsWith(".java")).toList()) {
                var m = literal.matcher(Files.readString(f));
                while (m.find()) used.add(m.group(1));
            }
        }
        assertTrue(used.size() > 50, "les clés n'ont pas été trouvées : " + used.size());
        Set<String> missing = new TreeSet<>();
        for (String lang : List.of("en_us", "fr_fr")) {
            JsonObject strings = JsonParser.parseString(Files.readString(
                    Path.of("../mod/src/main/resources/assets/ygocraft/lang/" + lang + ".json"))).getAsJsonObject();
            for (String key : used) if (!strings.has(key)) missing.add(lang + " : " + key);
        }
        assertTrue(missing.isEmpty(), "clés non traduites :\n" + String.join("\n", missing));
    }

    /** Deux lots fusionnés peuvent déclarer la même clé avec deux libellés : JSON garde le dernier, sans rien dire. */
    @Test
    void noTranslationKeyIsDeclaredTwice() throws IOException {
        Set<String> twice = new TreeSet<>();
        for (String lang : List.of("en_us", "fr_fr")) {
            var seen = new java.util.HashSet<String>();
            try (var json = new com.google.gson.stream.JsonReader(Files.newBufferedReader(
                    Path.of("../mod/src/main/resources/assets/ygocraft/lang/" + lang + ".json")))) {
                json.beginObject();
                while (json.hasNext()) {
                    String key = json.nextName();
                    if (!seen.add(key)) twice.add(lang + " : " + key);
                    json.skipValue();
                }
            }
        }
        assertTrue(twice.isEmpty(), "clés déclarées deux fois :\n" + String.join("\n", twice));
    }

    @Test
    void noCardHasTwoPlayerEffectsBehindOneButtonKey() {
        Set<String> shared = new TreeSet<>();
        for (CardData c : RealDuel.catalog().all()) {
            var seen = new java.util.HashSet<String>();
            for (EffectDefinition e : RealDuel.scripts().effectsOf(c.id()))
                if (PLAYER_ACTIVATED.contains(e.type()) && !seen.add(e.key())) shared.add(c.name() + " : " + e.key());
        }
        assertTrue(shared.isEmpty(), "clé d'effet partagée :\n" + String.join("\n", shared));
    }
}
