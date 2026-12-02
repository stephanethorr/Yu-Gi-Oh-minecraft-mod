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
                if (mine.size() < 2) continue;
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
}
