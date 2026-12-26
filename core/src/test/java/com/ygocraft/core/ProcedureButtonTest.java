package com.ygocraft.core;

import com.ygocraft.engine.state.DuelView;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Une procédure « sans matériel » n'a de bouton (marqueur PROCEDURE) que si sa condition est remplie. */
class ProcedureButtonTest {
    @Test
    void cyberDragonShowsItsButtonOnlyWhenOnlyTheOpponentHasMonsters() {
        RealDuel d = new RealDuel();
        var dragon = d.hand("Cyber Dragon", 0);
        assertFalse(offered(d, dragon.uid), "Terrain adverse vide : pas de bouton");
        d.monster("Vorse Raider", 1);
        assertTrue(offered(d, dragon.uid));
    }

    private static boolean offered(RealDuel d, int uid) {
        return d.e.viewFor(0).markersOf(uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE));
    }
}
