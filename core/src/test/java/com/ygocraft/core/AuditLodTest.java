package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Audit de fidélité : LOD. */
class AuditLodTest {

    @Test
    void arrayOfRevealingLightDeclaresAtActivation() {
        RealDuel d = new RealDuel();
        CardInstance array = d.hand("Array of Revealing Light", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, array);
        assertTrue(d.decision().toString().contains("declare_type"), d.decision().toString());
    }
}
