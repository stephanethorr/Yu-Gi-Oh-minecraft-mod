package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Produits spéciaux, lot F (2003). */
class SpecialBatchFTest {
    @Test
    void scapegoatFillsFourZones() {
        RealDuel d = SpecialBatchATest.main();
        d.activate(0, d.hand("Scapegoat", 0));
        d.passAll();
        d.settle();
        assertEquals(4, d.e.state().player(0).monsters().size());
    }

@Test
void gracefulCharityDrawsThreeThenDiscardsTwo() {
    RealDuel d = SpecialBatchATest.main();
    CardInstance charity = d.hand("Graceful Charity", 0);
    int hand = d.e.state().player(0).hand().size() - 1, grave = d.graveSize(0);
    d.activate(0, charity);
    d.passAll();
    d.settle();
    assertEquals(hand + 1, d.e.state().player(0).hand().size());
    assertEquals(grave + 3, d.graveSize(0));
}

@Test
void featherDusterSparesOwnCards() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance mine = d.setCard("Trap Hole", 0), theirs = d.setCard("Trap Hole", 1);
        d.activate(0, d.hand("Harpie's Feather Duster", 0));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, mine.zone());
        assertEquals(ZoneType.GRAVEYARD, theirs.zone());
    }

    @Test
    void antiRaigekiTurnsItBack() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance mine = d.monster("Beaver Warrior", 0), foe = d.monster("Celtic Guardian", 1);
        CardInstance anti = d.setCard("Anti Raigeki", 1);
        d.activate(0, d.hand("Raigeki", 0));
        d.activate(1, anti);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, foe.zone());
        assertEquals(ZoneType.GRAVEYARD, mine.zone());
    }

    @Test
    void royalDecreeNegatesTrapHole() {
        RealDuel d = SpecialBatchATest.main();
        CardInstance decree = d.setCard("Royal Decree", 0);
        d.activate(0, decree);
        d.passAll();
        d.settle();
        CardInstance hole = d.setCard("Trap Hole", 1), axe = d.hand("Axe Raider", 0);
        d.ok(0, new com.ygocraft.engine.action.Action.NormalSummon(axe.uid, java.util.List.of()));
        d.activate(1, hole, axe);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, axe.zone(), "Trap Hole annulé");
    }
}
