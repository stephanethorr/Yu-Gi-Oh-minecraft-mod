package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** SHSP après fusion : les effets du Cimetière tels que le client les reçoit (clic sur la carte ou bouton en bas à gauche). */
class ShspVerifWireTest {
    @Test void graveEffectsOfLotDAreOfferedWithTheirTargets() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance rib = k.grave("Battlin' Boxer Rib Gardna", 0), lady = k.grave("Lady of the Lake", 0);
        CardInstance arms = k.grave("Noble Arms - Excaliburn", 0);
        k.sync();
        assertFalse(k.offered(0, rib));
        assertFalse(k.offered(0, lady));
        assertFalse(k.offered(0, arms));
        CardInstance boxer = k.mon("Battlin' Boxer Switchitter", 0), gallatin = k.mon("Noble Knight Artorigus", 0);
        k.sync();
        assertEquals(List.of(boxer.uid), k.highlighted(0, rib));
        assertFalse(k.offered(1, rib));
        assertFalse(k.offered(0, lady), "pas de « Noble Knight » de Niveau 5");
        assertNotNull(gallatin);
        k.act(0, rib, boxer);
        k.done();
        assertEquals(ZoneType.BANISHED, k.zone(rib));
        assertEquals(ZoneType.BANISHED, k.zone(boxer));
    }
}
