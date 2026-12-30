package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** WSUP lot B vu comme un joueur (protocole réseau) : effets proposés, cibles qui brillent, boutons, rien de caché. */
class WsupBWireTest {
    static boolean blocked(Bp01WireKit k, CardInstance c) {
        return k.w.view[0].markersOf(c.uid).stream().anyMatch(m -> m.key().equals(com.ygocraft.engine.state.DuelView.Marker.PROCEDURE_BLOCKED));
    }

    @Test
    void handEffectsAndFieldButtonsAreOfferedOnlyWhenUsable() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance shadow = k.hand("Battlin' Boxer Shadow", 0), sheep = k.hand("Fluffal Sheep", 0);
        CardInstance tom = k.mon("Edge Imp Tomahawk", 0), saw = k.hand("Edge Imp Saw", 0);
        k.sync();
        assertFalse(k.offered(0, shadow), "aucun Xyz « Battlin' Boxer »");
        assertTrue(k.offered(0, tom, "tomahawk_burn"));
        assertFalse(k.offered(0, tom, "tomahawk_copy"), "aucun autre « Edge Imp » dans le Deck");
        assertTrue(blocked(k, sheep), "aucun autre « Fluffal »");
        assertFalse(k.offered(1, tom));
        assertTrue(k.w.seen(1, saw.uid).hidden(), "main cachée à l'adversaire");
        k.xyz("Battlin' Boxer Lead Yoke", 0, "Beaver Warrior");
        k.mon("Fluffal Dog", 0);
        k.deck("Edge Imp Chain", 0);
        k.sync();
        assertTrue(k.offered(0, shadow), "détacher puis Invoquer");
        assertTrue(k.offered(0, tom, "tomahawk_copy"));
        assertTrue(k.procedure(0, sheep));
        assertFalse(blocked(k, sheep));
    }

    @Test
    void highlightedTargetsMatchTheTexts() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance suture = k.hand("Suture Rebirth", 0), dog = k.grave("Fluffal Dog", 0);
        k.grave("Mystical Elf", 0);
        CardInstance copier = k.mon("Edge Imp Frightfuloid", 0), chimera = k.grave("Frightfur Chimera", 0);
        CardInstance schu = k.mon("Schuberta the Melodious Maestra", 0), theirs = k.grave("Beaver Warrior", 1);
        CardInstance leo = k.mon("Frightfur Leo", 0), foe = k.mon("Blue-Eyes White Dragon", 1);
        k.sync();
        assertEquals(List.of(dog.uid), k.highlighted(0, suture));
        assertEquals(Set.of(chimera.uid, leo.uid), Set.copyOf(k.highlighted(0, copier)), "Fusion Frourreur au Cimetière ou sur le Terrain");
        assertTrue(Set.copyOf(k.highlighted(0, schu)).contains(theirs.uid), "les deux Cimetières");
        assertEquals(List.of(foe.uid), k.highlighted(0, leo));
        k.act(0, schu, theirs);
        k.pass();
        assertEquals(ZoneType.BANISHED, k.zone(theirs));
        assertEquals(2600, k.atk(schu));
        assertFalse(k.offered(0, schu), "une seule fois");
    }
}
