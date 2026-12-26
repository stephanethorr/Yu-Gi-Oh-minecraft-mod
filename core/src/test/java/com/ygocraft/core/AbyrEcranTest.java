package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.AbyrATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Revue écran : ce que le serveur dit à l'écran pour ne pas montrer un bouton refusé au clic. */
class AbyrEcranTest {
    @Test
    void swallowButtonOnlyWithThreeFireFormations() {
        RealDuel d = main();
        CardInstance swallow = d.hand("Brotherhood of the Fire Fist - Swallow", 0);
        assertTrue(marked(d, swallow, DuelView.Marker.PROCEDURE_BLOCKED), "aucune Formation : pas de bouton");
        for (int i = 0; i < 3; i++) d.setCard("Fire Formation - Tenki", 0).setFaceUp(true);
        assertFalse(marked(d, swallow, DuelView.Marker.PROCEDURE_BLOCKED));
        assertTrue(marked(d, swallow, DuelView.Marker.PROCEDURE));
    }

    @Test
    void lionEmperorHidesTheNormalSummonOfTheRecalledName() {
        RealDuel d = main();
        CardInstance lion = xyz(d, "Brotherhood of the Fire Fist - Lion Emperor", 0, "Kuriboh", "Kuriboh");
        CardInstance dragon = d.grave("Brotherhood of the Fire Fist - Dragon", 0);
        d.activate(0, lion, dragon);
        d.settle();
        assertTrue(marked(d, dragon, DuelView.Marker.NO_NORMAL_SUMMON));
        assertFalse(d.submit(0, new Action.NormalSummon(dragon.uid, java.util.List.of(), Action.ANY_ZONE)).accepted());
    }

    @Test
    void snowdustButtonOnlyWithFourIceCounters() {
        RealDuel d = turn(1);
        CardInstance dragon = d.hand("Snowdust Dragon", 0);
        d.monster("Celtic Guardian", 1);
        d.monster("Aqua Madoor", 0);
        assertTrue(marked(d, dragon, DuelView.Marker.PROCEDURE_BLOCKED));
        for (int i = 0; i < 3; i++) AbyrGTest.snowfall(d);
        assertFalse(marked(d, dragon, DuelView.Marker.PROCEDURE_BLOCKED));
    }

    private static boolean marked(RealDuel d, CardInstance c, String key) {
        return d.e.viewFor(0).markersOf(c.uid).stream().anyMatch(m -> m.key().equals(key));
    }
}
