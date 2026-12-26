package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.BattleStep;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Après une chaîne répondant à une déclaration d'attaque, les deux joueurs répondent encore dans la Battle Step. */
class BattleStepWindowTest {

    @Test
    void bothPlayersMayStillRespondAfterTheChain() {
        RealDuel d = turn(3);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 0);
        CardInstance first = d.setCard("Mystical Space Typhoon", 1), second = d.setCard("Mystical Space Typhoon", 1);
        CardInstance armor = d.setCard("Sakuretsu Armor", 1);
        CardInstance fodder = d.setCard("Sakuretsu Armor", 0), mine = d.setCard("Mystical Space Typhoon", 0);
        d.advanceTo(d.e.state().turnNumber(), Phase.BATTLE);
        d.passAll();                                                        // fenêtre de début de Battle Phase
        d.ok(0, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT));
        if (d.e.pendingDecision() instanceof PendingDecision.RespondWindow w && w.player() == 0) d.ok(0, new Action.Pass());
        assertTrue(d.canUse(1, armor), "à la déclaration");
        d.activate(1, first, fodder);
        while (!d.e.state().chain().isEmpty()) d.ok(((PendingDecision.RespondWindow) d.e.pendingDecision()).player(), new Action.Pass());

        assertEquals(BattleStep.BATTLE, d.e.state().battleStep());
        assertEquals(0, ((PendingDecision.RespondWindow) d.e.pendingDecision()).player(), "le joueur du tour d'abord");
        assertTrue(d.canUse(0, mine));
        d.ok(0, new Action.Pass());
        assertEquals(1, ((PendingDecision.RespondWindow) d.e.pendingDecision()).player());
        assertTrue(d.canUse(1, second), "2e effet rapide de la même Battle Step");
        assertFalse(d.canUse(1, armor), "« quand une attaque est déclarée » : passé");
        d.passAll();
        assertEquals(8000 - 3000, d.lp(1), "l'attaque a bien lieu ensuite");
    }
}
