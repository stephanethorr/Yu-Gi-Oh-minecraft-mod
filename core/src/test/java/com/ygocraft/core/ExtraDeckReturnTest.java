package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Une Synchro / Xyz / Fusion « renvoyée » dans le Deck ou la main retourne dans l'Extra Deck. */
class ExtraDeckReturnTest {
    @Test
    void phoenixWingSendsASynchroToTheExtraDeckNotTheDeck() {
        for (String name : new String[]{"Stardust Dragon", "Number 39: Utopia", "Thousand-Eyes Restrict"}) {
            RealDuel d = new RealDuel();
            CardInstance foe = d.monster(name, 1);
            d.hand("Celtic Guardian", 0);                       // coût : défausser 1 carte
            CardInstance blast = d.setCard("Phoenix Wing Wind Blast", 0);
            d.activate(0, blast, foe);
            d.settle();
            var p = d.e.state().player(1);
            assertTrue(p.extraDeck().stream().anyMatch(c -> c.data.name().equals(name)), name + " : Extra Deck");
            assertTrue(p.deck().stream().noneMatch(c -> c.data.name().equals(name)), name + " : pas dans le Deck");
        }
    }
}
