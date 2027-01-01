package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** SHVI lot B vu comme un joueur : boutons proposés, cibles qui brillent, rien de caché. */
class ShviBWireTest {
    @Test
    void graveEffectsAreOfferedWithTheirKeysAndOnlyWhenPossible() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance duke = k.grave("Speedroid Den-Den Daiko Duke", 0), fly = k.grave("Lunalight Purple Butterfly", 0),
                dyce = k.grave("Re-dyce-cle", 0);
        k.sync();
        assertFalse(k.offered(0, duke));
        assertFalse(k.offered(0, fly));
        assertFalse(k.offered(0, dyce));
        k.hand("Speedroid Red-Eyed Dice", 0);
        k.hand("Lunalight White Rabbit", 0);
        k.mon("Speedroid Red-Eyed Dice", 0);
        k.mon("Lunalight Purple Butterfly", 0);
        k.extra("Hi-Speedroid Puzzle", 0);
        k.sync();
        assertTrue(k.offered(0, duke, "grave_daiko"));
        assertTrue(k.offered(0, fly, "grave_butterfly"));
        assertTrue(k.offered(0, dyce, "grave_dyce"));
        assertFalse(k.offered(1, duke));
    }

    @Test
    void targetsShineAndHandStaysHidden() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance fly = k.hand("Lunalight Purple Butterfly", 0), cat = k.mon("Lunalight Blue Cat", 0), elf = k.mon("Mystical Elf", 0),
                sheep = k.hand("Lunalight Black Sheep", 0);
        k.deck("Polymerization", 0);
        k.sync();
        assertEquals(List.of(cat.uid), k.highlighted(0, fly));
        assertTrue(k.offered(0, sheep, "sheep_poly"));
        assertFalse(k.offered(0, sheep, "sheep_recover"));
        assertTrue(k.w.seen(1, fly.uid).hidden(), "main cachée");
        k.act(0, fly, cat);
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(fly));
        assertEquals(2600, k.atk(cat));
    }
}
