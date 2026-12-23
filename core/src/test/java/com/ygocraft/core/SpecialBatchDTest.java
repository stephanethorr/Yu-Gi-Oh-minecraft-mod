package com.ygocraft.core;

import java.util.List;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Produits spéciaux, lot D (TP2, EDS, FMR). */
class SpecialBatchDTest {
    @Test
    void exileOfTheWickedDestroysFiendsOnly() {
        RealDuel d = SpecialBatchATest.main();
        d.monster("Summoned Skull", 0);
        d.monster("Beaver Warrior", 1);
        d.activate(0, d.hand("Exile of the Wicked", 0));
        d.passAll();
        d.settle();
        assertNull(d.onField(0, "Summoned Skull"));
        assertNotNull(d.onField(1, "Beaver Warrior"));
    }

    @Test
    void callOfTheGraveStopsMonsterReborn() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance dead = d.grave("Summoned Skull", 0);
        CardInstance call = d.setCard("Call of the Grave", 1);
        d.activate(0, d.hand("Monster Reborn", 0), dead);
        d.activate(1, call);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, dead.zone());
    }

    @Test
    void gracefulDiceRaisesByTheDie() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance m = d.monster("Beaver Warrior", 0);
        int atk = d.atk(m);
        d.activate(0, d.hand("Graceful Dice", 0));
        d.passAll();
        d.settle();
        int gain = d.atk(m) - atk;
        assertTrue(gain >= 100 && gain <= 600 && gain % 100 == 0, "gain " + gain);
    }

    @Test
    void metalmorphEquipsAndBringsOutBlackMetal() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance red = d.monster("Red-Eyes Black Dragon", 0);
        CardInstance metal = d.deck("Red-Eyes Black Metal Dragon", 0);
        CardInstance morph = d.setCard("Metalmorph", 0);
        d.activate(0, morph, red);
        d.passAll();
        d.settle();
        assertEquals(2700, d.atk(red));
        // procédure d'Invocation depuis le Deck : pas de Chaîne
        d.ok(0, new Action.ProcedureSummon(Action.ProcedureSummon.FROM_DECK, List.of(), Action.ANY_ZONE));
        d.ok(0, new Action.Select(List.of(metal.uid)));
        d.ok(0, new Action.Select(List.of(red.uid)));
        assertTrue(d.e.state().chain().isEmpty());
        assertEquals(ZoneType.GRAVEYARD, red.zone());
        assertEquals(ZoneType.GRAVEYARD, morph.zone());
    }
}
