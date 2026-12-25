package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot E STBL : Jurrac, Cursed Bill, Swift Scarecrow, Heat Wave, White Elephant's Gift. */
class StblE3Test {
    private static long monsters(RealDuel d, int p) { return d.where(p, ZoneType.MONSTER_ZONE, c -> true).size(); }

    @Test
    void dinoDrawsTwoInEndPhaseAfterAKill() {
        RealDuel d = turn(3);
        CardInstance dino = d.monster("Jurrac Dino", 0), prey = d.monster("Kuriboh", 1), food = d.monster("Jurrac Aeolo", 0);
        attack(d, dino, prey);
        d.passAll();
        d.settle();
        int deck = d.e.state().player(0).deck().size();
        fire(d, dino);
        pick(d, food);
        d.settle();
        assertEquals(deck - 2, d.e.state().player(0).deck().size());
        assertEquals(ZoneType.GRAVEYARD, zone(d, food));
    }

    @Test
    void gallimDestroysTheKillerUnlessOpponentDiscards() {
        RealDuel d = turn(4);
        CardInstance gallim = d.monster("Jurrac Gallim", 0), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, gallim);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        RealDuel e = turn(4);
        CardInstance g2 = e.monster("Jurrac Gallim", 0), s2 = e.monster("Summoned Skull", 1), pay = e.hand("Kuriboh", 1);
        attack(e, s2, g2);
        var q = untilQuestion(e);
        e.ok(q.player(), new Action.Select(java.util.List.of(pay.uid)));
        e.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(e, s2));
        assertEquals(ZoneType.GRAVEYARD, zone(e, pay));
    }

    @Test
    void aeoloRevivesASmallJurrac() {
        RealDuel d = turn(3);
        CardInstance aeolo = d.monster("Jurrac Aeolo", 0), dino = d.grave("Jurrac Dino", 0), big = d.grave("Jurrac Herra", 0),
                other = d.grave("Jurrac Aeolo", 0);
        assertThrows(AssertionError.class, () -> d.activate(0, aeolo, big));
        assertThrows(AssertionError.class, () -> d.activate(0, aeolo, other));
        d.activate(0, aeolo, dino);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dino));
        assertEquals(ZoneType.GRAVEYARD, zone(d, aeolo));
    }

    @Test
    void herraComesFromHandWhenADefenseJurracDies() {
        RealDuel d = turn(4);
        CardInstance herra = d.hand("Jurrac Herra", 0), dino = d.monster("Jurrac Dino", 0, DEF), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, dino);
        fire(d, herra);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, herra));
    }

    @Test
    void herraFromGraveyardButNotForAttackPosition() {
        RealDuel d = turn(4);
        CardInstance herra = d.grave("Jurrac Herra", 0), dino = d.monster("Jurrac Dino", 0, DEF), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, dino);
        fire(d, herra);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, herra));
        RealDuel e = turn(4);
        CardInstance h2 = e.hand("Jurrac Herra", 0), atk = e.monster("Jurrac Dino", 0), s2 = e.monster("Summoned Skull", 1);
        attack(e, s2, atk);
        e.settle();
        assertEquals(ZoneType.HAND, zone(e, h2));
    }

    @Test
    void meteorWipesEverythingAndRevivesATuner() {
        RealDuel d = turn(3);
        CardInstance tuner = d.monster("Jurrac Gallim", 0), a = d.monster("Sabersaurus", 0), c = d.monster("Sabersaurus", 0),
                beaver = d.monster("Beaver Warrior", 0), meteor = extra(d, "Jurrac Meteor", 0), enemy = d.monster("Summoned Skull", 1),
                trap = d.setCard("Mirror Force", 1);
        assertFalse(d.submit(0, SynchroTest.summonOf(meteor, tuner, a, beaver)).accepted(), "non Dinosaure");
        d.e.state().moveCard(beaver, ZoneType.GRAVEYARD, 0, -1);
        SynchroTest.synchro(d, meteor, tuner, a, c);
        var q = untilQuestion(d);
        d.ok(q.player(), new Action.Select(java.util.List.of(tuner.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tuner));
        assertEquals(ZoneType.GRAVEYARD, zone(d, meteor));
        assertEquals(ZoneType.GRAVEYARD, zone(d, enemy));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(1, monsters(d, 0));
    }

    @Test
    void cursedBillBurnsTheEquippedMonstersController() {
        RealDuel d = turn(3);
        CardInstance bill = d.hand("Cursed Bill", 0), foe = d.monster("Summoned Skull", 1), hole = d.hand("Dark Hole", 0);
        d.activate(0, bill, foe);
        d.settle();
        d.activate(0, hole);
        d.settle();
        assertEquals(8000 - 1200, d.lp(1));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void cursedBillDoesNothingIfOnlyTheBillIsDestroyed() {
        RealDuel d = turn(3);
        CardInstance bill = d.hand("Cursed Bill", 0), foe = d.monster("Summoned Skull", 1), mst = d.hand("Mystical Space Typhoon", 0);
        d.activate(0, bill, foe);
        d.settle();
        d.activate(0, mst, bill);
        d.settle();
        assertEquals(8000, d.lp(1));
    }

    @Test
    void scarecrowStopsADirectAttack() {
        RealDuel d = turn(4);
        CardInstance crow = d.hand("Swift Scarecrow", 0), skull = d.monster("Summoned Skull", 1);
        attack(d, skull, null);
        d.activate(0, crow);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
        assertEquals(ZoneType.GRAVEYARD, zone(d, crow));
    }

    @Test
    void heatWaveOnlyAtStartAndStopsEffectMonsters() {
        RealDuel d = turn(3);
        CardInstance wave = d.hand("Heat Wave", 0), effect = d.hand("Scrap Beast", 0), vanilla = d.hand("Summoned Skull", 0),
                x = d.monster("Beaver Warrior", 0);
        d.activate(0, wave);
        d.settle();
        assertFalse(tryNormal(d, 0, effect));
        assertTrue(d.submit(0, new Action.SetMonster(effect.uid, java.util.List.of())).accepted(), "Poser reste permis");
        d.endTurn();
        CardInstance theirs = d.hand("Man-Eater Bug", 1);
        assertFalse(tryNormal(d, 1, theirs));
        d.endTurn();
        CardInstance again = d.hand("Scrap Goblin", 0);
        assertTrue(tryNormal(d, 0, again), "après votre Draw Phase suivante");
    }

    @Test
    void heatWaveNotAfterAnotherAction() {
        RealDuel d = turn(3);
        CardInstance wave = d.hand("Heat Wave", 0), pot = d.hand("Pot of Greed", 0);
        d.activate(0, pot);
        d.settle();
        assertFalse(d.canUse(0, wave));
    }

    @Test
    void elephantsGiftSendsAVanillaToDraw() {
        RealDuel d = turn(3);
        CardInstance gift = d.hand("White Elephant's Gift", 0), effect = d.monster("Man-Eater Bug", 0);
        assertFalse(d.canUse(0, gift), "monstre à effet seulement");
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        int hand = d.handSize(0);
        d.activate(0, gift);
        pick(d, beaver);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, beaver));
        assertEquals(hand - 1 + 2, d.handSize(0));
    }
}
