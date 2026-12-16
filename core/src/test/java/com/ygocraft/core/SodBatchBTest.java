package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** SOD, lot B : recruteurs, FLIP, destructions et dommages simples. */
class SodBatchBTest {

    private static int count(RealDuel d, int p, ZoneType z, String name) {
        return d.where(p, z, c -> c.data.name().equals(name)).size();
    }

    @Test
    void maskedDragonRecruitsADragonWhenDestroyedByBattle() {
        RealDuel d = new RealDuel();
        CardInstance masked = d.monster("Masked Dragon", 0);
        d.deck("Masked Dragon", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, masked.uid));
        d.toTrigger(masked);
        PgdBatchDTest.fire(d, masked, "recruit");
        d.settle();
        assertEquals(1, count(d, 0, ZoneType.MONSTER_ZONE, "Masked Dragon"));
    }

    @Test
    void howlingInsectRecruitsAnInsect() {
        RealDuel d = new RealDuel();
        CardInstance bug = d.monster("Howling Insect", 0);
        d.deck("Howling Insect", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(skull.uid, bug.uid));
        d.toTrigger(bug);
        PgdBatchDTest.fire(d, bug, "recruit");
        d.settle();
        assertEquals(1, count(d, 0, ZoneType.MONSTER_ZONE, "Howling Insect"));
    }

    @Test
    void blackDragonsChickSummonsRedEyesFromHand() {
        RealDuel d = new RealDuel();
        CardInstance chick = d.monster("Black Dragon's Chick", 0);
        d.hand("Red-Eyes Black Dragon", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, chick, "chick");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, chick.zone());
        assertEquals(1, count(d, 0, ZoneType.MONSTER_ZONE, "Red-Eyes Black Dragon"));
    }

    @Test
    void blackDragonsChickNeedsRedEyesInHand() {
        RealDuel d = new RealDuel();
        CardInstance chick = d.monster("Black Dragon's Chick", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(0, chick, "chick").isEmpty());
    }

    @Test
    void mobiusDestroysUpToTwoSpellTrapsWhenTributeSummoned() {
        RealDuel d = new RealDuel();
        CardInstance mobius = d.hand("Mobius the Frost Monarch", 0);
        CardInstance fodder = d.monster("Celtic Guardian", 0);
        CardInstance t1 = d.setCard("Trap Hole", 1), t2 = d.setCard("Trap Hole", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(mobius.uid, List.of(fodder.uid), -1));
        d.toTrigger(mobius);
        PgdBatchDTest.fire(d, mobius, "mobius", t1, t2);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, t1.zone());
        assertEquals(ZoneType.GRAVEYARD, t2.zone());
    }

    @Test
    void noblemanEaterBugDestroysTwoMonstersWhenFlipped() {
        RealDuel d = new RealDuel();
        CardInstance bug = d.monster("Nobleman-Eater Bug", 0, BattlePosition.FACE_DOWN_DEFENSE);
        d.monster("Summoned Skull", 1);
        d.monster("Mystical Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(bug.uid));
        d.settle();
        assertEquals(2, d.where(1, ZoneType.GRAVEYARD, c -> c.data.isMonster()).size()
                + d.where(0, ZoneType.GRAVEYARD, c -> c.data.isMonster()).size());
    }

    @Test
    void hadeHaneReturnsMonstersToTheirOwnersHand() {
        RealDuel d = new RealDuel();
        CardInstance hade = d.monster("Hade-Hane", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(hade.uid));
        d.toTrigger(hade);
        PgdBatchDTest.fire(d, hade, "flip");
        d.passAll();
        var q = LodBatchBTest.question(d);
        d.ok(q.player(), new Action.Select(List.of(skull.uid)));
        d.settle();
        assertEquals(1, count(d, 1, ZoneType.HAND, "Summoned Skull"));
    }

    @Test
    void rafflesiaSeductionTakesControlUntilEndOfTurn() {
        RealDuel d = new RealDuel();
        CardInstance raf = d.monster("Rafflesia Seduction", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(raf.uid));
        d.settle();
        assertEquals(0, skull.controller());
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1, d.e.state().card(skull.uid) == null ? 1 : d.e.state().card(skull.uid).controller());
    }

    @Test
    void hammerShotDestroysTheStrongestAttackPositionMonster() {
        RealDuel d = new RealDuel();
        CardInstance skull = d.monster("Summoned Skull", 1);
        CardInstance wall = d.monster("Red-Eyes Black Dragon", 1, BattlePosition.FACE_UP_DEFENSE);   // plus fort mais en Défense
        CardInstance shot = d.hand("Hammer Shot", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, shot);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, skull.zone());
        assertEquals(ZoneType.MONSTER_ZONE, wall.zone());
    }

    @Test
    void darkFactoryReturnsTwoNormalMonsters() {
        RealDuel d = new RealDuel();
        CardInstance a = d.grave("Mystical Elf", 0), b = d.grave("Celtic Guardian", 0);
        CardInstance factory = d.hand("Dark Factory of Mass Production", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, factory, a, b);
        d.settle();
        assertEquals(1, count(d, 0, ZoneType.HAND, "Mystical Elf"));
        assertEquals(1, count(d, 0, ZoneType.HAND, "Celtic Guardian"));
    }

    @Test
    void cemetaryBombCountsTheOpponentsGraveyard() {
        RealDuel d = new RealDuel();
        d.grave("Mystical Elf", 1);
        d.grave("Celtic Guardian", 1);
        d.grave("Celtic Guardian", 0);
        CardInstance bomb = d.setCard("Cemetary Bomb", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, bomb);
        d.settle();
        assertEquals(8000 - 200, d.lp(1));
    }

    @Test
    void infernoFireBlastBurnsAndStopsRedEyesFromAttacking() {
        RealDuel d = new RealDuel();
        CardInstance reb = d.monster("Red-Eyes Black Dragon", 0);
        CardInstance blast = d.hand("Inferno Fire Blast", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, blast, reb);
        d.settle();
        assertEquals(8000 - 2400, d.lp(1));
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(reb.uid, Action.DeclareAttack.DIRECT)).accepted());
    }
}
