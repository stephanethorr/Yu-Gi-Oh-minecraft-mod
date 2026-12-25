package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Audit 8 : ce que l'écran doit apprendre du serveur. */
class Audit8Test {
    private static boolean marked(RealDuel d, CardInstance c, String key) {
        return d.e.viewFor(0).markersOf(c.uid).stream().anyMatch(m -> m.key().equals(key));
    }

    @Test
    void graphaIsOfferedToTheScreenFromTheGraveyardOnlyForItsOwner() {
        RealDuel d = new RealDuel();
        CardInstance grapha = d.grave("Grapha, Dragon Lord of Dark World", 0);
        assertTrue(marked(d, grapha, DuelView.Marker.GRAVE_PROCEDURE));
        assertTrue(d.e.viewFor(1).markersOf(grapha.uid).isEmpty());
    }

    @Test
    void oneTributeIsAnnouncedOnlyWithTheRightMonster() {
        RealDuel d = new RealDuel();
        CardInstance princess = d.hand("Blizzard Princess", 0), girastag = d.hand("Steelswarm Girastag", 0);
        d.monster("Beaver Warrior", 0);
        assertFalse(marked(d, princess, DuelView.Marker.ONE_TRIBUTE));
        assertFalse(marked(d, girastag, DuelView.Marker.ONE_TRIBUTE));
        d.monster("Dark Magician", 0);
        d.monster("Steelswarm Scout", 0);
        assertTrue(marked(d, princess, DuelView.Marker.ONE_TRIBUTE));
        assertTrue(marked(d, girastag, DuelView.Marker.ONE_TRIBUTE));
    }
}
