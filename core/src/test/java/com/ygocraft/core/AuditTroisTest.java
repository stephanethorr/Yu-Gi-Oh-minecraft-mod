package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Audit 3 (cartes depuis LODT) : bugs corrigés. */
class AuditTroisTest {

    @Test
    void faultrollAndKashaAskNoMaterial() {
        RealDuel d = new RealDuel();
        CardInstance faultroll = d.hand("XX-Saber Faultroll", 0), kasha = d.hand("Kasha", 0);
        d.advanceTo(1, Phase.MAIN1);
        for (CardInstance c : List.of(faultroll, kasha))
            assertTrue(d.e.viewFor(0).markersOf(c.uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE)), c.data.name());
        d.monster("X-Saber Galahad", 0);
        d.monster("X-Saber Airbellum", 0);
        d.ok(0, new Action.ProcedureSummon(faultroll.uid, List.of(), Action.ANY_ZONE));
        assertNotNull(d.onField(0, "XX-Saber Faultroll"));
    }

    @Test
    void jesterLordDoesNotCountTheFieldSpell() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance jester = d.monster("Jester Lord", 0);
        d.setCard("Mirror Force", 0);
        CardInstance field = d.hand("Ancient Forest", 0);
        d.activate(0, field);
        d.passAll();
        assertEquals(1000, d.atk(jester));
    }

    /** Bone Temple Block : l'adversaire n'a plus rien à choisir ; la question de position ne doit pas être prise pour une carte. */
    @Test
    void boneTempleBlockWithOnlyOneSideToRevive() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance trap = d.setCard("Bone Temple Block", 0);
        CardInstance kuriboh = d.hand("Summoned Skull", 0);
        d.grave("Gemini Elf", 1);
        CardInstance mine = d.grave("Mystic Horseman", 0);
        d.activate(0, trap);
        d.choose(kuriboh);
        d.e.state().moveCard(mine, com.ygocraft.engine.state.ZoneType.BANISHED, 0, -1);   // mon Cimetière vidé en réponse
        d.settle();
        assertNotNull(d.onField(1, "Gemini Elf"), "le monstre du Cimetière adverse revient chez moi");
    }
}
