package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Produits spéciaux, lot G (fin 2003). */
class SpecialBatchGTest {
    @Test
    void antiSpellFragranceForbidsSpellsFromHand() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance pot = d.hand("Pot of Greed", 0);
        assertTrue(d.offer(0, pot).isPresent());
        CardInstance smell = d.setCard("Anti-Spell Fragrance", 0);
        d.activate(0, smell);
        d.passAll();
        d.settle();
        assertFalse(d.offer(0, pot).isPresent());
    }

    @Test
    void thousandKnivesNeedsDarkMagician() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance foe = d.monster("Beaver Warrior", 1), knives = d.hand("Thousand Knives", 0);
        assertFalse(d.offer(0, knives).isPresent());
        d.monster("Dark Magician", 0);
        d.activate(0, knives, foe);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, foe.zone());
    }
}
