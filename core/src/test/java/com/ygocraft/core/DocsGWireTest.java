package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Ce que le client reçoit pour les effets activés du lot DOCS G (Cimetière, main, Terrain) : effet proposé, clé, cibles. */
class DocsGWireTest {

    private static WireDuelTest.Wire wire() {
        var w = new WireDuelTest.Wire(true);
        w.settle();
        for (CardInstance c : java.util.List.copyOf(w.setup.e.state().player(0).hand()))
            w.setup.e.state().moveCard(c, com.ygocraft.engine.state.ZoneType.DECK, 0, -1);
        return w;
    }

    private static String key(WireDuelTest.Wire w, CardInstance c) { return w.offered(0, c.uid).effectKey(); }

    @Test
    void graveyardEffectsReachTheClientWithAGraveKey() {
        var w = wire();
        CardInstance jet = w.setup.grave("Jet Synchron", 0), rush = w.setup.grave("Rush Warrior", 0),
                jw = w.setup.grave("Jet Warrior", 0), syn = w.setup.grave("Junk Synchron", 0);
        jw.markProperlySummoned();
        w.setup.hand("Kuriboh", 0);
        w.setup.monster("Kuriboh", 0);
        w.refresh();
        assertEquals("grave_jet#summon", key(w, jet));
        assertEquals("grave_jetw#revive", key(w, jw));
        assertEquals("grave_rush#add", key(w, rush));
        w.activate(0, rush, syn);
    }

    @Test
    void junktionIsOfferedOnlyWithATunerAndAnotherLevelInTheDeck() {
        var w = wire();
        CardInstance field = TdgsKit.field(w.setup, "Starlight Junktion", 0);
        w.refresh();
        assertFalse(w.isOffered(0, field.uid));
        w.setup.monster("Junk Synchron", 0);
        w.setup.deck("Jet Synchron", 0);
        w.refresh();
        assertEquals("junktion#tribute", key(w, field));
    }

    @Test
    void equipAndReleaseAreOfferedOnTheRightCard() {
        var w = wire();
        CardInstance claw = w.setup.hand("Superheavy Samurai Soulclaw", 0), kabuto = w.setup.monster("Superheavy Samurai Kabuto", 0);
        w.refresh();
        assertEquals("equip_hand", key(w, claw));
        w.activate(0, claw, kabuto);
        w.settle();
        assertEquals("soul_release", key(w, claw));
    }

    @Test
    void nothingIsOfferedWithoutItsConditions() {
        var w = wire();
        CardInstance jet = w.setup.grave("Jet Synchron", 0), jw = w.setup.grave("Jet Warrior", 0),
                thief = w.setup.hand("Superheavy Samurai Thief", 0), art = w.setup.hand("Urgent Ritual Art", 0);
        w.setup.grave("Dark Hole", 0);
        w.refresh();
        assertFalse(w.isOffered(0, jw.uid), "pas de monstre à Sacrifier");
        assertFalse(w.isOffered(0, art.uid));
        assertNotNull(thief);
        assertNotNull(jet);
    }
}
