package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** CORE, lot G : ce que le joueur voit et peut cliquer, à travers le protocole. */
class CoreLotGWireTest {
    @Test
    void handEffectsAreOfferedOnlyWhenUsable() {
        Bp01WireKit k = Bp01WireKit.turn(1);
        CardInstance fuzzy = k.hand("Raidraptor - Fuzzy Lanius", 0);
        k.sync();
        assertFalse(k.offered(0, fuzzy));
        assertFalse(k.offered(1, fuzzy), "jamais proposé à l'adversaire");
        k.mon("Raidraptor - Mimicry Lanius", 0);
        k.sync();
        assertTrue(k.offered(0, fuzzy, "fuzzy_hand"));
    }

    @Test
    void voidImaginationIsOfferedFromTheFieldAndKozmoJumpFromTheMonsterZone() {
        Bp01WireKit k = Bp01WireKit.turn(1);
        CardInstance witch = k.mon("Kozmo Goodwitch", 0);
        CardInstance foe = k.mon("Dark Magician", 1);
        k.hand("Kozmo Forerunner", 0);
        k.sync();
        assertTrue(k.offered(0, witch, "witch_jump"));
        assertTrue(k.offered(0, witch, "witch_flip"));
        assertFalse(k.offered(1, witch, "witch_flip"));
        assertNotNull(foe);
    }

    @Test
    void kaijuInHandShowsTheProcedureMarkerAndItsWording() {
        Bp01WireKit k = Bp01WireKit.turn(1);
        CardInstance dogo = k.hand("Dogoran, the Mad Flame Kaiju", 0);
        k.sync();
        var markers = k.w.view[0].markers().stream().filter(m -> m.uid() == dogo.uid).toList();
        assertTrue(markers.stream().anyMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE) && m.value() == DuelView.Marker.PICK_THEIRS));
        assertTrue(markers.stream().anyMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE_BLOCKED)), "personne à Sacrifier : grisé");
        assertTrue(k.w.view[1].markers().stream().noneMatch(m -> m.uid() == dogo.uid), "rien sur la main adverse");
        assertEquals(ZoneType.HAND, k.zone(dogo));
    }
}
