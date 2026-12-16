package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Judgment of Anubis répond à toute Magie qui détruit une Magie/Piège : Final Destiny (« all cards on the field ») aussi. */
class FidAnubisTest {

    @Test
    void judgmentOfAnubisAnswersFinalDestiny() {
        RealDuel d = new RealDuel();
        CardInstance anubis = d.setCard("Judgment of Anubis", 0);
        d.hand("Beaver Warrior", 0);
        d.advanceTo(2, Phase.MAIN1);
        while (d.e.state().player(1).hand().size() < 6) d.hand("Beaver Warrior", 1);
        d.activate(1, d.hand("Final Destiny", 1));
        var cost = assertInstanceOf(com.ygocraft.engine.decision.PendingDecision.SelectCards.class, d.decision());
        d.ok(1, new com.ygocraft.engine.action.Action.Select(cost.candidates().subList(0, 5)));
        MfcBatchATerTest.windowFor(d, 0);
        assertTrue(d.canUse(0, anubis), "Final Destiny détruirait la Magie/le Piège posé");
    }
}
