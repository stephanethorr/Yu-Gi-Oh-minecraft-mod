package com.ygocraft.core;

import com.ygocraft.engine.effect.EffectDefinition;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

/** Écarts de fidélité, lot N : suite du lot K, effets « select 1 … » qui ciblent à l'activation (référence EDOPro : SelectTarget). */
class FidGapsNTest {

    /** L'effet demande ses cibles à l'activation ; ce qu'il en fait est couvert par le test de chaque extension. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Enchanted Javelin|activate|1|1", "Bite Shoes|flip|1|1", "Dreamsprite|redirect|1|1", "Supply|flip|2|2", "Miracle Dig|activate|3|3",
            "Pixie Knight|pixie|1|1", "Dimension Distortion|activate|1|1", "Destruction Ring|activate|1|1", "Spirit Caller|flip|1|1",
            "Rafflesia Seduction|flip|1|1", "Dark Blade the Dragon Knight|banish|1|3", "Reshef the Dark Being|steal|1|1",
            "Battery Charger|activate|1|1", "Aussa the Earth Charmer|flip|1|1", "Wynn the Wind Charmer|flip|1|1"})
    void targetsWhenActivated(String name, String key, int min, int max) {
        EffectDefinition e = RealDuel.scripts().get(RealDuel.card(name).id()).effects().stream()
                .filter(x -> x.key().equals(key)).findFirst().orElseThrow();
        assertEquals(min, e.targeting().min());
        assertEquals(max, e.targeting().max());
    }
}
