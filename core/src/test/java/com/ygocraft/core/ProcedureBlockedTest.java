package com.ygocraft.core;

import com.ygocraft.engine.state.DuelView;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Une procédure impossible (condition ou matériels absents) est marquée bloquée : pas de bouton à l'écran. */
class ProcedureBlockedTest {
    @Test
    void cyberDragonIsBlockedUntilOnlyTheOpponentHasMonsters() {
        RealDuel d = new RealDuel();
        var dragon = d.hand("Cyber Dragon", 0);
        assertTrue(blocked(d, dragon.uid));
        d.monster("Vorse Raider", 1);
        assertFalse(blocked(d, dragon.uid));
    }

    @Test
    void galaxyEyesIsBlockedWithoutTwoStrongTributes() {
        RealDuel d = new RealDuel();
        var dragon = d.hand("Galaxy-Eyes Photon Dragon", 0);
        d.monster("Blue-Eyes White Dragon", 0);
        assertTrue(blocked(d, dragon.uid));
        d.monster("Blue-Eyes White Dragon", 0);
        assertFalse(blocked(d, dragon.uid));
    }

    private static boolean blocked(RealDuel d, int uid) {
        return d.e.viewFor(0).markersOf(uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE_BLOCKED));
    }
}
