package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Audit de fidélité : IOC et RDS, Attributs déclarés à l'activation. */
class AuditIocRdsTest {

    @Test
    void dnaTransplantDeclaresAtActivation() {
        RealDuel d = new RealDuel();
        CardInstance dna = d.setCard("DNA Transplant", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, dna);
        assertTrue(d.decision().toString().contains("declare_attribute"), d.decision().toString());
    }

    @Test
    void homunculusDeclaresAtActivation() {
        RealDuel d = new RealDuel();
        CardInstance h = d.monster("Homunculus the Alchemic Being", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, h);
        assertTrue(d.decision().toString().contains("declare_attribute"), d.decision().toString());
    }
}
