package com.ygocraft.core;

import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Produits spéciaux, lot B (promos DDS). */
class SpecialBatchBTest {
    private static CardInstance faceDown(RealDuel d, String name) {
        CardInstance c = d.monster(name, 1);
        c.setFaceUp(false);
        c.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        return c;
    }

    @Test
    void salamandraBoostsAFireMonsterOnly() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance fire = d.monster("Flame Manipulator", 0);
        d.monster("Beaver Warrior", 0);
        CardInstance equip = d.hand("Salamandra", 0);
        assertEquals(java.util.List.of(fire.uid), d.offer(0, equip).orElseThrow().targetCandidates());
        int atk = d.atk(fire);
        d.activate(0, equip, fire);
        d.passAll();
        assertEquals(atk + 700, d.atk(fire));
    }

    @Test
    void acidTrapHoleDestroysOnlyDefTwoThousandOrLess() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance weak = faceDown(d, "Beaver Warrior"), strong = faceDown(d, "Labyrinth Wall");
        CardInstance first = d.setCard("Acid Trap Hole", 0), second = d.setCard("Acid Trap Hole", 0);
        d.activate(0, first, strong);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, strong.zone());
        assertFalse(strong.isFaceUp());
        d.activate(0, second, weak);
        d.passAll();
        assertEquals(1, d.graveSize(1));
    }
}
