package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Return of the Duelist, lot E. */
class ReduETest {
    @Test
    void threeOfAKindDestroysThreeOpposingCards() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance trap = d.setCard("Three of a Kind", 0);
        d.monster("Beaver Warrior", 0);
        d.monster("Beaver Warrior", 0);
        CardInstance a = d.monster("Beaver Warrior", 1), b = d.monster("Beaver Warrior", 1), c = d.setCard("Mirror Force", 1);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.canUse(0, trap), "deux de même nom seulement");
        d.monster("Beaver Warrior", 0);
        d.activate(0, trap, a, b, c);
        d.settle();
        for (CardInstance x : java.util.List.of(a, b, c)) assertEquals(ZoneType.GRAVEYARD, d.e.state().card(x.uid).zone());
    }
}
