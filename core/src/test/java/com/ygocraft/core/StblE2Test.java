package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot E STBL : Naturia. */
class StblE2Test {
    private static long monsters(RealDuel d, int p) { return d.where(p, ZoneType.MONSTER_ZONE, c -> true).size(); }

    @Test
    void cherriesSummonTwoFaceDownWhenDestroyedByOpponent() {
        RealDuel d = turn(4);
        CardInstance c = d.monster("Naturia Cherries", 0), skull = d.monster("Summoned Skull", 1);
        CardInstance a = d.deck("Naturia Cherries", 0), b = d.deck("Naturia Cherries", 0);
        attack(d, skull, c);
        fire(d, c);
        pick(d, a, b);
        d.settle();
        assertEquals(2, monsters(d, 0));
        assertFalse(now(d, a).isFaceUp());
    }

    @Test
    void cherriesIgnoreOwnDestruction() {
        RealDuel d = turn(3);
        CardInstance c = d.monster("Naturia Cherries", 0), hole = d.hand("Dark Hole", 0);
        d.deck("Naturia Cherries", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(0, monsters(d, 0));
    }

    @Test
    void cherriesTriggerOnOpponentSpell() {
        RealDuel d = turn(4);
        CardInstance c = d.monster("Naturia Cherries", 0), hole = d.hand("Dark Hole", 1), a = d.deck("Naturia Cherries", 0);
        d.activate(1, hole);
        d.passAll();
        fire(d, c);
        pick(d, a);
        d.settle();
        assertEquals(1, monsters(d, 0));
    }

    @Test
    void pumpkinNeedsOpponentMonsterAndSummonsFromHand() {
        RealDuel d = turn(3);
        CardInstance p = d.hand("Naturia Pumpkin", 0), n = d.hand("Naturia Cherries", 0);
        d.monster("Beaver Warrior", 1);
        normal(d, 0, p);
        fire(d, p);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, n));
        RealDuel e = turn(3);
        CardInstance p2 = e.hand("Naturia Pumpkin", 0), n2 = e.hand("Naturia Cherries", 0);
        normal(e, 0, p2);
        e.settle();
        assertEquals(ZoneType.HAND, zone(e, n2));
    }

    @Test
    void stagBeetleAnswersDuringItsAttack() {
        RealDuel d = turn(3);
        CardInstance stag = d.monster("Naturia Stag Beetle", 0), wall = d.monster("Kuriboh", 1), trap = d.setCard("Waboku", 1),
                g = d.grave("Naturia Cherries", 0);
        attack(d, stag, wall);
        d.untilOffered(1, trap);
        d.activate(1, trap);
        d.activate(0, stag, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
    }

    @Test
    void stagBeetleNotOutsideItsAttack() {
        RealDuel d = turn(3);
        CardInstance stag = d.monster("Naturia Stag Beetle", 0), pot = d.hand("Pot of Greed", 0);
        d.grave("Naturia Cherries", 0);
        d.activate(0, pot);
        assertFalse(d.canUse(0, stag));
    }

    @Test
    void butterflyNegatesAnAttackByMilling() {
        RealDuel d = turn(4);
        CardInstance b = d.monster("Naturia Butterfly", 0), skull = d.monster("Summoned Skull", 1);
        int deck = d.e.state().player(0).deck().size();
        attack(d, skull, b);
        d.activate(0, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertEquals(deck - 1, d.e.state().player(0).deck().size());
    }

    @Test
    void ladybugTributesForBoostAndComesBackOnNaturiaSynchro() {
        RealDuel d = turn(3);
        CardInstance bug = d.monster("Naturia Ladybug", 0), friend = d.monster("Naturia Stag Beetle", 0);
        d.activate(0, bug, friend);
        d.settle();
        assertEquals(3200, d.atk(friend));
        assertEquals(ZoneType.GRAVEYARD, zone(d, bug));
        CardInstance t2 = d.monster("Naturia Stinkbug", 0), other = d.monster("Naturia Ragweed", 0), beast = extra(d, "Naturia Barkion", 0);
        SynchroTest.synchro(d, beast, t2, other);
        fire(d, bug);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, bug));
    }

    @Test
    void strawberryGainsLevelTimesHundred() {
        RealDuel d = turn(4);
        CardInstance s = d.monster("Naturia Strawberry", 0), skull = d.hand("Summoned Skull", 1), x = d.monster("Kuriboh", 1),
                y = d.monster("Kuriboh", 1);
        normal(d, 1, skull, x);
        fire(d, s, skull);
        d.settle();
        assertEquals(1600 + 600, d.atk(s));
    }

    @Test
    void landoiseNegatesIgnition() {
        RealDuel d = turn(4);
        CardInstance land = d.monster("Naturia Landoise", 0), spell = d.hand("Pot of Greed", 0), hunter = d.monster("Scrap Hunter", 1),
                goblin = d.monster("Scrap Goblin", 1);
        d.deck("Scrap Beast", 1);
        d.activate(1, hunter, goblin);
        d.activate(0, land);
        pick(d, spell);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, hunter));
        assertEquals(ZoneType.GRAVEYARD, zone(d, spell));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, goblin));
    }

    @Test
    void stinkbugNegatesAttackAndEndsBattlePhase() {
        RealDuel d = turn(4);
        CardInstance bug = d.monster("Naturia Stinkbug", 0), friend = d.monster("Naturia Pumpkin", 0), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, friend);
        d.activate(0, bug);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, bug));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, friend));
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void mantisDestroysTheNormalSummoned() {
        RealDuel d = turn(4);
        CardInstance mantis = d.monster("Naturia Mantis", 0), cost = d.hand("Naturia Cherries", 0), beaver = d.hand("Beaver Warrior", 1);
        normal(d, 1, beaver);
        fire(d, mantis);
        pick(d, cost);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
    }

    @Test
    void ragweedDrawsWhenOpponentDrawsOutsideDrawPhase() {
        RealDuel d = turn(4);
        CardInstance weed = d.monster("Naturia Ragweed", 0), pot = d.hand("Pot of Greed", 1);
        int hand = d.handSize(0);
        d.activate(1, pot);
        d.passAll();
        fire(d, weed);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, weed));
        assertEquals(hand + 2, d.handSize(0));
    }

    @Test
    void whiteOakCallsTwoWhenTargetedAndTheyDieAtEndPhase() {
        RealDuel d = turn(4);
        CardInstance oak = d.monster("Naturia White Oak", 0), tribute = d.hand("Tribute to the Doomed", 1), fodder = d.hand("Kuriboh", 1),
                a = d.deck("Naturia Cherries", 0), b = d.deck("Naturia Pumpkin", 0);
        d.activate(1, tribute, oak);
        pick(d, fodder);
        d.activate(0, oak);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        d.endTurn();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a), "pas à la End Phase de l'adversaire");
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void exterioNegatesSpellTrapWithGraveyardAndDeck() {
        RealDuel d = turn(4);
        CardInstance ex = d.monster("Naturia Exterio", 0), g = d.grave("Kuriboh", 0), pot = d.hand("Pot of Greed", 1);
        int hand = d.handSize(1), deck = d.e.state().player(0).deck().size();
        d.activate(1, pot);
        d.activate(0, ex);
        pick(d, g);
        d.settle();
        assertEquals(hand - 1, d.handSize(1));
        assertEquals(deck - 1, d.e.state().player(0).deck().size());
        assertEquals(ZoneType.BANISHED, zone(d, g));
    }

    @Test
    void exterioNeedsAGraveyardCard() {
        RealDuel d = turn(4);
        CardInstance ex = d.monster("Naturia Exterio", 0), pot = d.hand("Pot of Greed", 1);
        d.activate(1, pot);
        assertFalse(d.canUse(0, ex));
    }

    @Test
    void barkionsBarkStopsOpponentTraps() {
        RealDuel d = turn(3);
        CardInstance bark = d.hand("Barkion's Bark", 0), mirror = d.setCard("Mirror Force", 1), beaver = d.monster("Naturia Stag Beetle", 0);
        d.activate(0, bark);
        d.settle();
        attack(d, beaver, null);
        assertFalse(d.canUse(1, mirror));
        d.settle();
        assertEquals(8000 - 2200, d.lp(1));
    }

    @Test
    void leodrakesManeSetsAtkAndNegates() {
        RealDuel d = turn(3);
        CardInstance mane = d.hand("Leodrake's Mane", 0), s = d.monster("Naturia Strawberry", 0);
        d.activate(0, mane, s);
        d.settle();
        assertEquals(3000, d.atk(s));
        d.endTurn();
        assertEquals(1600, d.atk(s));
    }

    @Test
    void fangNegatesAndSendsAHandCard() {
        RealDuel d = turn(4);
        CardInstance fang = d.setCard("Exterio's Fang", 0), n = d.monster("Naturia Pumpkin", 0), pot = d.hand("Pot of Greed", 1);
        int hand = d.handSize(0), theirs = d.handSize(1);
        d.activate(1, pot);
        d.activate(0, fang);
        d.settle();
        assertEquals(hand - 1, d.handSize(0));
        assertEquals(theirs - 1, d.handSize(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, pot));
    }

    @Test
    void fangNeedsNaturiaAndHand() {
        RealDuel d = turn(4);
        CardInstance fang = d.setCard("Exterio's Fang", 0), pot = d.hand("Pot of Greed", 1);
        d.activate(1, pot);
        assertFalse(d.canUse(0, fang), "sans Naturia");
        RealDuel e = turn(4);
        CardInstance fang2 = e.setCard("Exterio's Fang", 0), pot2 = e.hand("Pot of Greed", 1);
        e.monster("Naturia Pumpkin", 0);
        emptyHand(e, 0);
        e.activate(1, pot2);
        assertFalse(e.canUse(0, fang2), "main vide");
    }
}
