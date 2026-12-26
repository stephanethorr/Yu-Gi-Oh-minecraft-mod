package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** LTGY lot G, vu du client : ce qui est proposé à l'écran (main ET Cimetière), rien de caché pour l'adversaire. */
class LtgyGWireTest {
    @Test
    void aRulerIsOfferedFromTheHandAndFromTheGraveToItsOwnerOnly() {
        WireDuelTest.Wire w = new WireDuelTest.Wire(true);
        CardInstance inHand = w.setup.hand("Blaster, Dragon Ruler of Infernos", 0);
        CardInstance inGrave = w.setup.grave("Redox, Dragon Ruler of Boulders", 0);
        w.setup.grave("Blue-Eyes White Dragon", 0);
        w.setup.grave("Blue-Eyes White Dragon", 0);
        CardInstance fire = w.setup.hand("Burner, Dragon Ruler of Sparks", 0);
        CardInstance target = w.setup.setCard("Mystical Space Typhoon", 1);
        w.refresh();
        assertEquals("grave_ruler#rise", w.offered(0, inGrave.uid).effectKey());
        long mine = w.prompt[0].activatable().stream().filter(a -> a.uid() == inHand.uid).count();
        assertEquals(2, mine, "deux boutons : S'invoquer et Défausser 2");
        assertFalse(w.isOffered(0, fire.uid), "pas de Blaster dans le Deck");
        assertFalse(w.isOffered(1, inGrave.uid));
        assertFalse(w.isOffered(1, inHand.uid));
        assertTrue(w.seen(1, inHand.uid).hidden());
        assertTrue(w.seen(0, target.uid).hidden(), "la carte posée visée reste cachée");
        var discard = w.prompt[0].activatable().stream().filter(a -> a.effectKey().equals("ruler#discard")).findFirst().orElseThrow();
        assertTrue(discard.targetCandidates().contains(target.uid));
    }
}
