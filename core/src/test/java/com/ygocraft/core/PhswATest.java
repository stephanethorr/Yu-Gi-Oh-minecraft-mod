package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** PHSW lot A : Wind-Up, Watt, Pièges. */
class PhswATest {
    private static final String WOLF = "Gene-Warped Warwolf";

    private static RealDuel main() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        return d;
    }

    @Test
    void warriorRaisesLevelAndAtk() {
        RealDuel d = main();
        CardInstance w = d.monster("Wind-Up Warrior", 0), dog = d.monster("Wind-Up Dog", 0);
        d.activate(0, w, dog);
        d.settle();
        assertEquals(4, d.e.effectiveLevel(now(d, dog)));
        assertEquals(1800, d.atk(dog));
        d.assertNeverOffered(0, w);
    }

    @Test
    void knightNegatesAnAttackOnAWindUp() {
        RealDuel d = turn(4);
        CardInstance knight = d.monster("Wind-Up Knight", 0), dog = d.monster("Wind-Up Dog", 0), foe = d.monster(WOLF, 1);
        attack(d, foe, dog);
        fire(d, knight);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dog));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void hunterSendsARandomOpponentCardForATributedWindUp() {
        RealDuel d = main();
        CardInstance h = d.monster("Wind-Up Hunter", 0);
        assertFalse(d.canUse(0, h), "pas d'autre Wind-Up à Sacrifier");
        CardInstance dog = d.monster("Wind-Up Dog", 0);
        int hand = d.handSize(1), grave = d.graveSize(1);
        d.activate(0, h);
        d.passThenPick(dog);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dog));
        assertEquals(hand - 1, d.handSize(1));
        assertEquals(grave + 1, d.graveSize(1));
    }

    @Test
    void batGoesToDefenseAndTakesBackAWindUp() {
        RealDuel d = main();
        CardInstance bat = d.monster("Wind-Up Bat", 0), dead = d.grave("Wind-Up Dog", 0);
        d.activate(0, bat, dead);
        d.settle();
        assertFalse(now(d, bat).position().isAttack());
        assertEquals(ZoneType.HAND, zone(d, dead));
        d.assertNeverOffered(0, bat);
    }

    @Test
    void kittenBouncesAnOpponentMonster() {
        RealDuel d = main();
        CardInstance kitten = d.monster("Wind-Up Kitten", 0), foe = d.monster(WOLF, 1);
        d.activate(0, kitten, foe);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, foe));
    }

    @Test
    void rabbitLeavesUntilYourNextStandby() {
        RealDuel d = main();
        CardInstance rabbit = d.monster("Wind-Up Rabbit", 0);
        d.activate(0, rabbit, rabbit);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, rabbit));
        d.endTurn();
        assertEquals(ZoneType.BANISHED, zone(d, rabbit), "tour adverse");
        d.endTurn();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, rabbit));
    }

    @Test
    void zenmainesDetachesInsteadThenDestroysInTheEndPhase() {
        RealDuel d = main();
        CardInstance a = d.monster("Wind-Up Dog", 0), b = d.monster("Wind-Up Dog", 0), z = extra(d, "Wind-Up Zenmaines", 0);
        d.ok(0, new Action.ProcedureSummon(z.uid, java.util.List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.ok(0, new Action.Select(java.util.List.of(0)));
        d.settle();
        CardInstance foe = d.monster(WOLF, 1);
        attack(d, z, foe);
        for (int i = 0; i < 20 && !(d.decision() instanceof PendingDecision.OpenGameState); i++) {
            if (d.decision() instanceof PendingDecision.SelectCards q) d.ok(q.player(), new Action.Select(q.candidates().subList(0, 1)));
            else d.settleOneForTest();
        }
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, z));
        assertEquals(1, d.e.state().card(z.uid).overlayUnits().size());
        fire(d, z, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void wattcobraAttacksDirectlyAndSearchesAWatt() {
        RealDuel d = main();
        CardInstance cobra = d.monster("Wattcobra", 0), watt = onDeck(d, "Wattkiwi", 0);
        d.monster(WOLF, 1);
        attack(d, cobra, null);
        d.settle();
        assertEquals(7000, d.lp(1));
        assertEquals(ZoneType.HAND, zone(d, watt));
    }

    @Test
    void potholeSquadBlocksTrapsOnItsSummon() {
        RealDuel d = turn(4);
        emptyHand(d, 1);
        CardInstance force = d.setCard("Trap Hole", 0), judgment = d.setCard("Torrential Tribute", 0);
        CardInstance squad = d.hand("Goblin Pothole Squad", 1);
        normal(d, 1, squad);
        d.assertNeverOffered(0, force);
        d.assertNeverOffered(0, judgment);
    }

    @Test
    void potholeSquadOnTheFieldStopsTrapHoleForOtherSummons() {
        RealDuel d = turn(4);
        d.monster("Goblin Pothole Squad", 0);
        CardInstance hole = d.setCard("Trap Hole", 0), force = d.setCard("Torrential Tribute", 0);
        CardInstance wolf = d.hand(WOLF, 1);
        normal(d, 1, wolf);
        assertFalse(d.canUse(0, hole));
        d.untilOffered(0, force);
    }

    @Test
    void lightserpentComesBackWhenDiscarded() {
        RealDuel d = main();
        CardInstance serpent = d.hand("Lightserpent", 0), virus = d.hand("Magic Jammer", 0);
        CardInstance card = d.hand("Graceful Charity", 0);
        d.activate(0, card);
        d.passThenPick(serpent, virus);
        fire(d, serpent);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, serpent));
    }

    @Test
    void lightserpentIsNoSynchroMaterial() {
        RealDuel d = main();
        CardInstance s = d.monster("Lightserpent", 0), tuner = d.monster("Junk Synchron", 0);
        CardInstance sync = extra(d, "Armory Arm", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(sync, tuner, s)).accepted());
    }

    @Test
    void virusBanishesAMonsterToSweepItsType() {
        RealDuel d = main();
        CardInstance virus = d.monster("Tribe-Shocking Virus", 0), food = d.hand(WOLF, 0);
        CardInstance beast = d.monster(WOLF, 1), other = d.monster("Summoned Skull", 1);
        d.activate(0, virus);
        d.passThenPick(food);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, food));
        assertEquals(ZoneType.GRAVEYARD, zone(d, beast));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
        d.assertNeverOffered(0, virus);
    }

    @Test
    void acornoNeedsAPineconoInHand() {
        RealDuel d = main();
        CardInstance acorno = d.hand("Acorno", 0);
        assertFalse(d.canUse(0, acorno));
        CardInstance pine = d.hand("Pinecono", 0);
        d.activate(0, acorno);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, acorno));
        assertEquals(ZoneType.GRAVEYARD, zone(d, pine));
    }

    @Test
    void creepyConeyBurnsPerNormalMonster() {
        RealDuel d = main();
        CardInstance coney = d.monster("Creepy Coney", 0, DOWN);
        d.monster(WOLF, 0);
        d.monster("Beaver Warrior", 0);
        d.monster("Wind-Up Dog", 0);
        d.ok(0, new Action.FlipSummon(coney.uid));
        d.settle();
        assertEquals(6000, d.lp(1));
    }

    @Test
    void zenmailfunctionRevivesInDefenseNegated() {
        RealDuel d = main();
        CardInstance dead = d.grave("Wind-Up Dog", 0), spell = d.hand("Zenmailfunction", 0);
        d.activate(0, spell, dead);
        d.settle();
        assertFalse(now(d, dead).position().isAttack());
        d.assertNeverOffered(0, now(d, dead));
        CardInstance skull = d.hand("Summoned Skull", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(skull.uid, java.util.List.of(dead.uid))).accepted());
    }

    @Test
    void zenmairchSwapsAWindUpWithOneOfTheSameLevel() {
        RealDuel d = main();
        CardInstance dog = d.monster("Wind-Up Dog", 0), hunter = d.hand("Wind-Up Hunter", 0), four = d.hand("Wind-Up Soldier", 0);
        CardInstance t = d.setCard("Zenmairch", 0);
        d.activate(0, t, dog);
        TdgsKitA.answer(d, hunter);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, hunter));
        assertEquals(ZoneType.HAND, zone(d, dog));
        assertEquals(ZoneType.HAND, zone(d, four));
    }

    @Test
    void wattcancelNegatesASummonForAWatt() {
        RealDuel d = turn(4);
        CardInstance cancel = d.setCard("Wattcancel", 0), watt = d.hand("Wattkiwi", 0), wolf = d.hand(WOLF, 1);
        normal(d, 1, wolf);
        d.activate(0, cancel);
        d.passThenPick(watt);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wolf));
        assertEquals(ZoneType.GRAVEYARD, zone(d, watt));
    }

    @Test
    void deepDarkTrapHoleBanishesABigEffectMonsterSpecialSummoned() {
        RealDuel d = turn(4);
        CardInstance hole = d.setCard("Deep Dark Trap Hole", 0);
        CardInstance dragon = d.hand("Cyber Dragon", 1);
        emptyHand(d, 0);
        d.monster(WOLF, 0);
        procedure(d, 1, dragon);
        d.untilOffered(0, hole);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, dragon));
    }

    @Test
    void poisonousWindsStopsAndWeakensWindMonsters() {
        RealDuel d = main();
        CardInstance wind = d.monster("Wind-Up Juggler", 0), winds = d.hand("Poisonous Winds", 0);
        d.activate(0, winds);
        d.settle();
        assertEquals(1200, d.atk(wind));
        CardInstance revive = d.grave("Wind-Up Bat", 0), reborn = d.hand("Monster Reborn", 0);
        assertTrue(d.offer(0, reborn).map(a -> !a.targetCandidates().contains(revive.uid)).orElse(true));
    }

    @Test
    void attrafficControlStopsAttacksWithThreeMonsters() {
        RealDuel d = turn(4);
        field(d, "Attraffic Control", 0);
        CardInstance a = d.monster(WOLF, 1);
        d.monster(WOLF, 1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        CardInstance third = d.monster(WOLF, 1);
        assertFalse(d.submit(1, new Action.DeclareAttack(third.uid, Action.DeclareAttack.DIRECT)).accepted());
    }
}
