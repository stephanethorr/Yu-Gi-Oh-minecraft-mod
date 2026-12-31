package com.ygocraft.core;

import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** BOSH, lot E : Bad Luck Blast, Forbidden Apocrypha. */
class BoshELotTest {
    private static final String BLAST = "Bad Luck Blast", APO = "Forbidden Apocrypha";

    private static RealDuel clean(int t) {
        RealDuel d = turn(t);
        emptyHand(d, 0);
        emptyHand(d, 1);
        return d;
    }

    @Test
    void blastTakesHalfAtkThenInflictsTheSameOncePerTurn() {
        RealDuel d = clean(1);
        CardInstance a = d.setCard(BLAST, 0), b = d.setCard(BLAST, 0), foe = d.monster("Dark Magician", 1);
        int lp0 = d.lp(0), lp1 = d.lp(1);
        d.activate(0, a, "activate", foe);
        d.settle();
        assertEquals(lp0 - 1250, d.lp(0));
        assertEquals(lp1 - 1250, d.lp(1));
        assertFalse(d.canUse(0, b), "une activation par tour");
    }

    @Test
    void blastDestroyedByTheOpponentInflicts1000() {
        RealDuel d = clean(2);
        CardInstance blast = d.setCard(BLAST, 0), typhoon = d.hand("Mystical Space Typhoon", 1);
        int lp1 = d.lp(1);
        d.activate(1, typhoon, "activate", blast);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, blast));
        assertEquals(lp1 - 1000, d.lp(1));
    }

    @Test
    void blastDestroyedByItsOwnerDoesNothing() {
        RealDuel d = clean(1);
        CardInstance blast = d.setCard(BLAST, 0), typhoon = d.hand("Mystical Space Typhoon", 0);
        int lp1 = d.lp(1);
        d.activate(0, typhoon, "activate", blast);
        d.settle();
        assertEquals(lp1, d.lp(1));
    }

    @Test
    void apocryphaNeedsTwoMonstersOfATypeAndSendsOnlyThatType() {
        RealDuel d = clean(1);
        CardInstance apo = d.setCard(APO, 0);
        d.monster("Blue-Eyes Ultimate Dragon", 0);
        assertFalse(d.canUse(0, apo));
        CardInstance mine = d.onField(0, "Blue-Eyes Ultimate Dragon"), theirs = d.monster("Blue-Eyes Ultimate Dragon", 1),
                other = d.monster("Dark Magician", 1);
        d.activate(0, apo, "activate");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    @Test
    void apocryphaDeclaresTheChosenTypeWhenSeveralQualify() {
        RealDuel d = clean(1);
        CardInstance apo = d.setCard(APO, 0);
        CardInstance f1 = d.monster("Blue-Eyes Ultimate Dragon", 0), f2 = d.monster("Blue-Eyes Ultimate Dragon", 1);
        CardInstance x1 = d.monster("Number 17: Leviathan Dragon", 0), x2 = d.monster("Number 17: Leviathan Dragon", 1);
        d.activate(0, apo, "activate");
        assertTrue(d.decision() instanceof PendingDecision.SelectCards, "déclaration à l'activation : " + d.decision());
        option(d, 1);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, x1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, x2));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, f1));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, f2));
    }
}
