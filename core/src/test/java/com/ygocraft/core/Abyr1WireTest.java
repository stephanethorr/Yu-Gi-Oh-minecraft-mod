package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Bugs trouvés par le fuzz joueur ABYR lots A à D : « proposé ⇒ accepté ». */
class Abyr1WireTest {
    private static boolean blocked(Bp01WireKit k, CardInstance c) {
        return k.w.view[0].markersOf(c.uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE_BLOCKED));
    }

    @Test
    void swallowOffersItsProcedureOnlyWithThreeFormations() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance swallow = k.hand("Brotherhood of the Fire Fist - Swallow", 0);
        k.face("Fire Formation - Tenki", 0);
        k.face("Fire Formation - Tensu", 0);
        k.sync();
        assertTrue(blocked(k, swallow), "2 Formations : pas de bouton");
        k.face("Fire Formation - Tensen", 0);
        k.sync();
        assertTrue(k.procedure(0, swallow));
        assertFalse(blocked(k, swallow));
    }

    @Test
    void oneShotWandTargetsOnlyFaceUpMonsters() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance wand = k.hand("One-Shot Wand", 0);
        CardInstance caster = k.mon("Gemini Elf", 0);
        k.deck("Gemini Elf", 0);
        k.hand("Gemini Elf", 0);
        k.grave("Gemini Elf", 1);
        k.sync();
        assertEquals(java.util.List.of(caster.uid), k.highlighted(0, wand));
    }
}
