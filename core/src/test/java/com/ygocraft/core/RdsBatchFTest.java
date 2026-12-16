package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** RDS, lot F : dommages (Pikeru's Circle of Enchantment, Chain Burst). */
class RdsBatchFTest {

    @Test
    void pikerusCircleZeroesEffectDamageThisTurn() {
        RealDuel d = new RealDuel();
        CardInstance circle = d.setCard("Pikeru's Circle of Enchantment", 0);
        CardInstance ookazi = d.hand("Ookazi", 1), ookazi2 = d.hand("Ookazi", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, ookazi);
        d.activate(0, circle);
        d.settle();
        assertEquals(8000, d.lp(0));
        d.activate(1, ookazi2);
        d.settle();
        assertEquals(8000, d.lp(0), "jusqu'à la fin du tour");
    }

    @Test
    void chainBurstHurtsWhoeverActivatesATrap() {
        RealDuel d = new RealDuel();
        CardInstance burst = d.setCard("Chain Burst", 0);
        CardInstance barrier = d.setCard("Astral Barrier", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, burst);
        d.settle();
        assertEquals(8000, d.lp(0), "sa propre activation ne compte pas");
        d.activate(0, barrier);
        d.settle();
        assertEquals(7000, d.lp(0), "1000 après la résolution d'Astral Barrier");
    }
}
