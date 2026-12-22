package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Produits spéciaux, lot C (Tournament Pack 1). */
class SpecialBatchCTest {
    @Test
    void blueMedicineAndRaimeiChangeLifePoints() {
        RealDuel d = SpecialBatchATest.main();
        int mine = d.lp(0), theirs = d.lp(1);
        d.activate(0, d.hand("Blue Medicine", 0));
        d.passAll();
        d.activate(0, d.hand("Raimei", 0));
        d.passAll();
        assertEquals(mine + 400, d.lp(0));
        assertEquals(theirs - 300, d.lp(1));
    }

    @Test
    void wodanCountsPlantsOnBothSides() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance wodan = d.monster("Wodan the Resident of the Forest", 0);
        d.monster("Firegrass", 0);
        d.monster("Firegrass", 1);
        assertEquals(1100, d.atk(wodan));
    }

    @Test
    void cockroachKnightReturnsToTheTopOfTheDeck() {
        RealDuel d = SpecialBatchATest.main();
        d.monster("Cockroach Knight", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settle();
        assertNull(d.onField(0, "Cockroach Knight"));
        assertEquals("Cockroach Knight", d.e.state().player(0).deck().getFirst().data.name());
    }

    @Test
    void whiteHoleSavesOnlyItsControllersMonsters() {
        RealDuel d = SpecialBatchATest.main();
        d.monster("Beaver Warrior", 0);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        CardInstance hole = d.setCard("White Hole", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.activate(1, hole);
        d.passAll();
        assertNotNull(d.onField(1, "Celtic Guardian"));
        assertEquals(ZoneType.MONSTER_ZONE, foe.zone());
        assertNull(d.onField(0, "Beaver Warrior"));
    }
}
