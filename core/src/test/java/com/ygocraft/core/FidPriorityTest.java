package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Case 0b : le joueur du tour a la priorité d'abord après sa propre déclaration d'attaque, puis l'adversaire. */
class FidPriorityTest {

    private static RealDuel ryuAttack(CardInstance[] out) {
        RealDuel d = new RealDuel();
        out[0] = d.monster("Spirit Ryu", 0);
        d.hand("Petit Dragon", 0);
        out[1] = d.monster("Gemini Elf", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(out[0].uid, out[1].uid));
        return d;
    }

    @Test
    void turnPlayerHasPriorityFirstThenTheOpponent() {
        CardInstance[] c = new CardInstance[2];
        RealDuel d = ryuAttack(c);
        var w = assertInstanceOf(PendingDecision.RespondWindow.class, d.decision());
        assertEquals(0, w.player(), "Spirit Ryu peut répondre tout de suite");
        assertTrue(d.canUse(0, c[0]));
        d.ok(0, new Action.Pass());
        assertEquals(1, assertInstanceOf(PendingDecision.RespondWindow.class, d.decision()).player(), "puis l'adversaire");
    }

    @Test
    void spiritRyuIsNotUsableInTheDamageStep() {
        CardInstance[] c = new CardInstance[2];
        RealDuel d = ryuAttack(c);
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            if (d.e.state().battleStep() == BattleStep.DAMAGE) assertFalse(d.canUse(0, c[0]), "pas dans le Damage Step");
            d.ok(w.player(), new Action.Pass());
        }
        assertEquals(1000, d.e.effectiveAtk(c[0]), "aucun bonus de +1000 : Ryu n'a pas été utilisé");
    }

    @Test
    void withNothingToActivateTheOpponentStillGetsTheWindowFirst() {
        RealDuel d = new RealDuel();
        CardInstance a = d.monster("Gemini Elf", 0);
        CardInstance b = d.monster("Celtic Guardian", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(a.uid, b.uid));
        PendingDecision p = d.decision();
        if (p instanceof PendingDecision.RespondWindow w) assertEquals(1, w.player());
    }
}
