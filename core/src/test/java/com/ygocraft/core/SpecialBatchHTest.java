package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Produits spéciaux, lot H (2004). */
class SpecialBatchHTest {
    @Test
    void shadowSpellWeakensItsTarget() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance foe = d.monster("Celtic Guardian", 1), spell = d.setCard("Shadow Spell", 0);
        int atk = d.atk(foe);
        d.activate(0, spell, foe);
        d.passAll();
        d.settle();
        assertEquals(atk - 700, d.atk(foe));
    }
}
