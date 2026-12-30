package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Lot G vu du client : ce qui est proposé (main ET Cimetière), à qui, et rien de caché. */
class PrioGWireTest {
    @Test
    void theGraveEffectsAreOfferedToTheirOwnerOnly() {
        WireDuelTest.Wire w = new WireDuelTest.Wire(true);
        CardInstance lion = w.setup.grave("Mecha Phantom Beast O-Lion", 0);
        CardInstance carbon = w.setup.grave("Carboneddon", 0);
        CardInstance beast = w.setup.hand("Mecha Phantom Beast Coltwing", 0);
        CardInstance dragon = w.setup.hand("Luster Dragon", 0);
        w.refresh();
        assertEquals("grave_launch", w.offered(0, lion.uid).effectKey());
        assertEquals("grave_fossil", w.offered(0, carbon.uid).effectKey());
        assertFalse(w.isOffered(1, lion.uid));
        assertFalse(w.isOffered(1, carbon.uid));
        assertTrue(w.seen(1, beast.uid).hidden());
        assertTrue(w.seen(1, dragon.uid).hidden());
    }

    @Test
    void theHandEffectsAreOfferedOnlyWhenTheyCanWork() {
        WireDuelTest.Wire w = new WireDuelTest.Wire(true);
        CardInstance ghost = w.setup.hand("Umbral Horror Ghost", 0);
        w.refresh();
        assertFalse(w.isOffered(0, ghost.uid), "pas d'autre Démon à Invoquer");
        w.setup.hand("Umbral Horror Ghoul", 0);
        w.refresh();
        assertEquals("haunt", w.offered(0, ghost.uid).effectKey());
        assertFalse(w.isOffered(1, ghost.uid));
        assertTrue(w.seen(1, ghost.uid).hidden());
    }

    @Test
    void theEyeHighlightsOnlyADarkMagicianWithAFusion() {
        WireDuelTest.Wire w = new WireDuelTest.Wire(true);
        CardInstance eye = w.setup.hand("The Eye of Timaeus", 0);
        CardInstance girl = w.setup.monster("Dark Magician Girl", 0);
        CardInstance magician = w.setup.monster("Dark Magician", 0);
        TdgsKit.extra(w.setup, "Dark Magician Girl the Dragon Knight", 0);
        w.refresh();
        var a = w.offered(0, eye.uid);
        assertTrue(a.targetCandidates().contains(girl.uid));
        assertFalse(a.targetCandidates().contains(magician.uid));
        assertTrue(w.seen(1, eye.uid).hidden());
    }

    @Test
    void legendOfHeartNeedsItsSpellAndTheTributedWarrior() {
        WireDuelTest.Wire w = new WireDuelTest.Wire(true);
        CardInstance heart = w.setup.hand("Legend of Heart", 0);
        w.setup.monster("Celtic Guardian", 0);
        w.setup.grave("Legendary Knight Timaeus", 0);
        w.refresh();
        assertFalse(w.isOffered(0, heart.uid));
        w.setup.grave("The Eye of Timaeus", 0);
        w.refresh();
        assertTrue(w.isOffered(0, heart.uid));
        assertFalse(w.isOffered(1, heart.uid));
    }
}
