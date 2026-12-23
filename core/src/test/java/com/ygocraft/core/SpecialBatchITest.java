package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Produits spéciaux, lot I (printemps 2004). */
class SpecialBatchITest {
    @Test
    void knightsTitleBringsTheKnightWhoDestroys() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance magician = d.monster("Dark Magician", 0), foe = d.monster("Beaver Warrior", 1);
        CardInstance knight = d.deck("Dark Magician Knight", 0);
        d.activate(0, d.hand("Knight's Title", 0));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, magician.zone());
        assertEquals(ZoneType.MONSTER_ZONE, knight.zone());
    }

    @Test
    void machineKingCountsItself() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance king = d.monster("Machine King", 0);
        assertEquals(2300, d.atk(king));
    }
}
