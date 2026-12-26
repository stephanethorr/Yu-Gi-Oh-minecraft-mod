package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Bug vu en jeu : avec un monstre sur le Terrain, l'écran demandait un matériel pour Dark Armed Dragon. */
class NoMaterialProcedureTest {
    @Test
    void darkArmedDragonAsksForNoMaterial() {
        RealDuel d = new RealDuel();
        for (int i = 0; i < 3; i++) d.grave("Sangan", 0);
        d.monster("Beaver Warrior", 0);
        CardInstance dad = d.hand("Dark Armed Dragon", 0), skull = d.hand("Summoned Skull", 0);
        DuelView v = d.e.viewFor(0);
        assertTrue(v.markersOf(dad.uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE) && m.value() == DuelView.Marker.PICK_NOTHING));
        assertTrue(v.markersOf(skull.uid).isEmpty());
        assertTrue(d.e.viewFor(1).markersOf(dad.uid).isEmpty(), "main cachée à l'adversaire");
        d.ok(0, new Action.ProcedureSummon(dad.uid, List.of(), Action.ANY_ZONE));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, d.e.state().card(dad.uid).zone());
    }
}
