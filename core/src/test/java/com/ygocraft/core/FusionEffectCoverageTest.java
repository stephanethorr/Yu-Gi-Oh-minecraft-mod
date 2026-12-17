package com.ygocraft.core;

import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.effect.CardScriptRegistry;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Les tests de couverture par extension ignorent les Fusions ; celui-ci vérifie que toute Fusion qui a un effet (texte
 * au-delà de la ligne de matériels et de la règle « only with the above Fusion Materials ») a un script.
 */
class FusionEffectCoverageTest {
    static final int STILL_TO_SCRIPT = 20;   // à baisser à chaque lot

    static boolean hasEffectText(CardData c) {
        String[] lines = c.text().replace("\r", "").split("\n", 2);
        String rest = lines.length < 2 ? "" : lines[1]
                .replace("A Fusion Summon of this card can only be done with the above Fusion Materials.", "")
                .replace("Must be Fusion Summoned.", "")
                .replace("Must first be Fusion Summoned.", "")
                .replace("(This card is always treated as an \"Archfiend\" card.)", "");
        return !rest.isBlank();
    }

    @Test
    void everyFusionWithAnEffectHasAScript() {
        CardScriptRegistry scripts = RealDuel.scripts();
        var cat = RealDuel.catalog();
        List<String> missing = cat.sets().stream().flatMap(s -> cat.printingsInSet(s.code()).stream())
                .map(p -> cat.find(p.cardId()).orElseThrow()).distinct()
                .filter(c -> c.isMonster() && c.monster().frame() == MonsterFrame.FUSION && hasEffectText(c) && !scripts.has(c.id()))
                .map(c -> c.id() + " " + c.name()).sorted().toList();
        // 0 = toutes scriptées (case 25 de ROADMAP).
        assertEquals(STILL_TO_SCRIPT, missing.size(), () -> "Fusions à effet sans script : " + missing);
    }
}
