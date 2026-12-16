package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** SOD : Muko (répond à un effet déclaré drawsCards : les cartes piochées par ce maillon sont défaussées). */
class SodMukoTest {

    @Test
    void mukoDiscardsTheCardsDrawnByPotOfGreed() {
        RealDuel d = new RealDuel();
        CardInstance muko = d.setCard("Muko", 0);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance pot = d.hand("Pot of Greed", 1);
        int hand = d.handSize(1) - 1, grave = d.graveSize(1);
        d.activate(1, pot);
        d.activate(0, muko);
        d.settle();
        assertEquals(hand, d.handSize(1), "les 2 cartes piochées sont défaussées");
        assertEquals(grave + 3, d.graveSize(1), "Pot of Greed + 2 cartes piochées");
    }

    @Test
    void mukoOnlyAnswersADrawingEffect() {
        RealDuel d = new RealDuel();
        CardInstance muko = d.setCard("Muko", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Hinotama", 1));
        assertTrue(d.offer(0, muko).isEmpty(), "Hinotama ne fait pas piocher");
        d.settle();
        int hand = d.handSize(1);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.settle();
        assertEquals(hand + 2, d.handSize(1), "sans Muko : pioche normale (contrôle du test)");
    }
}
