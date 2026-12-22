package com.ygocraft.core;

import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Produits spéciaux, lot E (MP1). */
class SpecialBatchETest {
    @Test
    void darkPiercingLightRevealsHiddenMonsters() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance hidden = d.monster("Beaver Warrior", 1, BattlePosition.FACE_DOWN_DEFENSE);
        d.activate(0, d.hand("Dark-Piercing Light", 0));
        d.passAll();
        d.settle();
        assertTrue(hidden.isFaceUp());
    }
}
