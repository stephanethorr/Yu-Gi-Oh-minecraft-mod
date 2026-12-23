package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Audit de fidélité : LON. */
class AuditLonTest {

    @Test
    void scrollDeclaresItsAttributeAtActivation() {
        RealDuel d = new RealDuel();
        CardInstance monster = d.monster("Cannon Soldier", 0);
        CardInstance scroll = d.hand("Scroll of Bewitchment", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, scroll, monster);
        assertTrue(d.decision().toString().contains("declare_attribute"), d.decision().toString());
    }
}
