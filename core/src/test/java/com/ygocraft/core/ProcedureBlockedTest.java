package com.ygocraft.core;

import com.ygocraft.engine.state.DuelView;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Une procédure « sans matériel » dont la condition n'est pas remplie est marquée bloquée : pas de bouton à l'écran. */
class ProcedureBlockedTest {
    @Test
    void cyberDragonIsBlockedUntilOnlyTheOpponentHasMonsters() {
        RealDuel d = new RealDuel();
        var dragon = d.hand("Cyber Dragon", 0);
        assertTrue(blocked(d, dragon.uid));
        d.monster("Vorse Raider", 1);
        assertFalse(blocked(d, dragon.uid));
    }

    private static boolean blocked(RealDuel d, int uid) {
        return d.e.viewFor(0).markersOf(uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE_BLOCKED));
    }
}
