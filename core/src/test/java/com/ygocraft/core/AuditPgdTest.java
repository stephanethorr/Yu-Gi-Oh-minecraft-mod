package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Audit de fidélité : PGD. */
class AuditPgdTest {

    private static void declaresAtActivation(String card, String prompt) {
        RealDuel d = new RealDuel();
        d.monster("Cannon Soldier", 0);
        CardInstance c = d.hand(card, 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, c);
        assertTrue(d.decision().toString().contains(prompt), d.decision().toString());
    }

    @Test
    void choicesAreMadeAtActivation() {
        declaresAtActivation("Dark Designator", "declare_name");
        declaresAtActivation("Pyramid Energy", "pyramid_energy");
    }
}
