package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** ORCS / PRC1 lot B : le reste. */
class OrcsBOtherTest {

    @Test
    void gravityWarriorGainsAtkAndForcesADefenderToAttack() {
        RealDuel d = turn(1);
        d.monster("Celtic Guardian", 1);
        d.monster("Mystical Elf", 1, DEF);
        d.monster("Sangan", 1, DOWN);
        CardInstance gravity = extra(d, "Gravity Warrior", 0);
        CardInstance tuner = d.monster("Junk Synchron", 0), other = d.monster("Giant Germ", 0);
        CardInstance third = d.monster("Armed Ninja", 0);
        d.synchro(0, gravity, tuner, other, third);
        d.settle();
        assertEquals(2100 + 600, d.atk(gravity), "2 monstres face recto en face");
        d.advanceTo(2, Phase.MAIN1);
        CardInstance elf = d.onField(1, "Mystical Elf");
        d.ok(1, new Action.NextPhase());
        d.windowFor(0);
        d.activate(0, now(d, gravity), elf);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, elf).position());
        d.ok(1, new Action.NextPhase());        // quitter la Battle Phase : l'attaque obligatoire est imposée
        d.settle();
        assertEquals(8000 - (2700 - 800), d.lp(1));
    }

    @Test
    void reverseBusterOnlyHitsFaceDownAndLocksSpellTraps() {
        RealDuel d = turn(3);
        CardInstance buster = d.monster("Reverse Buster", 0);
        CardInstance up = d.monster("Mystical Elf", 1, DEF);
        CardInstance down = d.monster("Sangan", 1, DOWN);
        CardInstance trap = d.setCard("Mirror Force", 1);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(buster.uid, up.uid)).accepted(), "face recto");
        assertFalse(d.submit(0, new Action.DeclareAttack(buster.uid, Action.DeclareAttack.DIRECT)).accepted(), "directe");
        d.ok(0, new Action.DeclareAttack(buster.uid, down.uid));
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(1, trap), "aucune Magie/Piège pendant l'attaque");
            d.ok(w.player(), new Action.Pass());
        }
        fire(d, buster);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, down));
    }

    @Test
    void chowLenDeclaredSpellLeavesATrapUsable() {
        RealDuel d = turn(3);
        CardInstance chow = d.monster("Chow Len the Prophet", 0);
        CardInstance trap = d.setCard("Mirror Force", 1);
        d.activate(0, chow, trap);
        option(d, 0);
        d.passAll();
        pick(d, trap);
        attack(d, chow, null);
        d.windowFor(1);
        assertTrue(d.canUse(1, trap));
    }

    @Test
    void chowLenBlocksTheTrapThisTurn() {
        RealDuel d = turn(3);
        CardInstance chow = d.monster("Chow Len the Prophet", 0);
        CardInstance trap = d.setCard("Mirror Force", 1);
        d.activate(0, chow, trap);
        option(d, 1);
        d.passAll();
        pick(d, trap);
        attack(d, chow, null);
        for (int i = 0; i < 10 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            assertFalse(d.canUse(1, trap));
            d.ok(w.player(), new Action.Pass());
        }
        assertEquals(8000 - 1800, d.lp(1));
    }

    @Test
    void doubleDefenderNegatesWithTwoDefenders() {
        RealDuel d = turn(2);
        CardInstance attacker = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance a = d.monster("Mystical Elf", 0, DEF);
        CardInstance card = d.setCard("Double Defender", 0);
        card.setFaceUp(true);
        attack(d, attacker, a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a), "un seul défenseur");
        CardInstance b = d.monster("Mystical Elf", 0, DEF), c = d.monster("Sangan", 0, DEF);
        CardInstance attacker2 = d.monster("Blue-Eyes White Dragon", 1);
        d.ok(1, new Action.DeclareAttack(attacker2.uid, b.uid));
        fire(d, card, attacker2);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
    }

    @Test
    void counterforceInflictsTheDifferenceWhenAnAttackOnAnAttackerIsNegated() {
        RealDuel d = turn(2);
        CardInstance attacker = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance target = d.monster("Strike Ninja", 0);
        CardInstance cylinder = d.setCard("Magic Cylinder", 0);
        CardInstance counter = d.setCard("Counterforce", 0);
        attack(d, attacker, target);
        d.windowFor(0);
        d.activate(0, cylinder, attacker);
        d.untilOffered(0, counter);
        d.activate(0, counter);
        d.settle();
        assertEquals(8000 - 3000 - 1300, d.lp(1));
    }

    @Test
    void counterforceAfterNegationInTheBattleStepAndNotOnDirectAttacks() {
        RealDuel d = turn(2);
        CardInstance attacker = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance target = d.monster("Mystical Elf", 0);
        d.monster("Mystical Elf", 0, DEF);
        d.monster("Sangan", 0, DEF);
        CardInstance dd = d.setCard("Double Defender", 0);
        dd.setFaceUp(true);
        CardInstance counter = d.setCard("Counterforce", 0);
        attack(d, attacker, target);
        fire(d, dd, attacker);
        d.untilOffered(0, counter);
        d.activate(0, counter);
        d.settle();
        assertEquals(8000 - 2200, d.lp(1));
        RealDuel d2 = turn(2);
        CardInstance a2 = d2.monster("Blue-Eyes White Dragon", 1);
        CardInstance ninja = d2.grave("Aqua Armor Ninja", 0);
        d2.grave("Strike Ninja", 0);
        CardInstance counter2 = d2.setCard("Counterforce", 0);
        attack(d2, a2, null);
        fire(d2, ninja, a2);
        d2.assertNeverOffered(0, counter2);
    }

    @Test
    void starLightGivesTheSameLevel() {
        RealDuel d = turn(1);
        CardInstance frost = d.monster("Frostosaurus", 0);             // 2600/1700, Niveau 6
        CardInstance same = d.monster("Ryu Kokki", 0);                 // 2400/2000
        CardInstance elf = d.monster("Mystical Elf", 0);               // 800/2000 : même DEF que Ryu Kokki
        CardInstance star = d.hand("Star Light, Star Bright", 0);
        d.activate(0, star, same);
        d.settle();
        assertEquals(6, d.e.effectiveLevel(elf));
        assertEquals(6, d.e.effectiveLevel(same));
        assertEquals(6, d.e.effectiveLevel(frost));
        d.endTurn();
        assertEquals(4, d.e.effectiveLevel(elf), "jusqu'à la End Phase");
    }

    @Test
    void daniponSearchesASmallInsect() {
        RealDuel d = turn(2);
        CardInstance attacker = d.monster("Celtic Guardian", 1);
        CardInstance danipon = d.monster("Danipon", 0);
        CardInstance bee = d.deck("Danipon", 0);
        attack(d, attacker, danipon);
        fire(d, danipon);
        pick(d, bee);
        assertEquals(ZoneType.HAND, zone(d, bee));
    }

    @Test
    void armoredBeeHalvesUntilTheEndPhase() {
        RealDuel d = turn(1);
        CardInstance bee = d.monster("Armored Bee", 0);
        CardInstance dragon = d.monster("Blue-Eyes White Dragon", 1);
        d.activate(0, bee, dragon);
        d.settle();
        assertEquals(1500, d.atk(dragon));
        assertFalse(d.canUse(0, bee));
        d.endTurn();
        assertEquals(3000, d.atk(dragon));
    }

    @Test
    void whiteNightQueenDestroysASetCardAndCannotBeSpecialSummoned() {
        RealDuel d = turn(1);
        CardInstance queen = d.monster("White Night Queen", 0);
        CardInstance set = d.setCard("Trap Hole", 1);
        CardInstance down = d.monster("Sangan", 1, DOWN);
        d.activate(0, queen, down);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, down));
        assertFalse(d.canUse(0, queen), "une fois par tour");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, set));
        CardInstance dead = d.grave("White Night Queen", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        var offer = d.offer(0, reborn);
        assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(dead.uid));
    }

    @Test
    void creepingDarknessBanishesTwoAndSearchesALevelFour() {
        RealDuel d = turn(1);
        CardInstance card = d.hand("Creeping Darkness", 0);
        CardInstance wanted = d.deck("Gagaga Magician", 0);
        d.deck("Dark Magician", 0);
        CardInstance a = d.grave("Sangan", 0);
        assertFalse(d.canUse(0, card), "un seul TÉNÈBRES");
        CardInstance b = d.grave("Giant Germ", 0);
        d.activate(0, card);
        pick(d, a, b);
        d.passAll();
        pick(d, wanted);
        assertEquals(ZoneType.HAND, zone(d, wanted));
        assertEquals(ZoneType.BANISHED, zone(d, a));
        assertEquals(ZoneType.BANISHED, zone(d, b));
    }
}
