package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** LTGY lot A côté joueur : ce que le client reçoit (effets proposés, cibles surlignées, main et Cimetière). */
class LtgyAWireTest {
    private static CardInstance token(Bp01WireKit k, int p) {
        CardInstance t = LtgyABeastTest.token(k.w.setup, p);
        k.sync();
        return t;
    }

    @Test
    void duckFighterIsOfferedFromHandAndGraveyardOnlyWithTokens() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance hand = k.hand("Duck Fighter", 0), grave = k.grave("Duck Fighter", 0);
        k.sync();
        assertFalse(k.offered(0, hand));
        assertFalse(k.offered(0, grave));
        CardInstance t = token(k, 0);
        assertTrue(k.offered(0, hand));
        assertTrue(k.offered(0, grave));
        assertFalse(k.offered(1, grave), "rien pour l'adversaire");
        k.act(0, grave);
        k.pick(0, t);
        k.pass();
        k.sync();
        if (k.zone(grave) != ZoneType.MONSTER_ZONE) k.option(0, 0);
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(grave));
        assertFalse(k.offered(0, hand), "une fois par tour");
    }

    @Test
    void aerialRechargeAndStealthrayShowTheirButtons() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance r = k.face("Aerial Recharge", 0), s = k.mon("Mecha Phantom Beast Stealthray", 0);
        CardInstance hidden = k.set("Mirror Force", 1);
        k.sync();
        assertTrue(k.offered(0, r, "refuel"));
        assertFalse(k.offered(0, s), "sans Jeton");
        token(k, 0);
        assertTrue(k.highlighted(0, s).contains(hidden.uid), "une carte Posée adverse se cible");
        assertTrue(k.w.seen(0, hidden.uid).hidden(), "sans la révéler");
    }
}
