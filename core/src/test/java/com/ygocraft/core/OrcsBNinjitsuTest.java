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

/** ORCS lot B : les Arts Ninjitsu et White Dragon Ninja. */
class OrcsBNinjitsuTest {

    @Test
    void alchemyDestroysTheOtherArtsAndDrawsTwo() {
        RealDuel d = turn(1);
        CardInstance a = d.setCard("Ninjitsu Art of Transformation", 0), b = d.setCard("Ninjitsu Art of Decoy", 0);
        a.setFaceUp(true);
        b.setFaceUp(true);
        CardInstance alchemy = d.hand("Armor Ninjitsu Art of Alchemy", 0);
        int before = d.handSize(0);
        d.activate(0, alchemy);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(before - 1 + 2, d.handSize(0));
    }

    @Test
    void alchemyNeedsAnotherFaceUpArt() {
        RealDuel d = turn(1);
        CardInstance alchemy = d.hand("Armor Ninjitsu Art of Alchemy", 0);
        assertFalse(d.canUse(0, alchemy));
        d.setCard("Ninjitsu Art of Decoy", 0);
        assertFalse(d.canUse(0, alchemy), "face verso");
    }

    @Test
    void freezingNegatesTheAttackEndsBattleAndLocksPositions() {
        RealDuel d = turn(2);
        CardInstance attacker = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance other = d.monster("Celtic Guardian", 1);
        CardInstance ninja = d.monster("Strike Ninja", 0);
        CardInstance freezing = d.setCard("Armor Ninjitsu Art of Freezing", 0);
        attack(d, attacker, ninja);
        d.windowFor(0);
        d.activate(0, freezing);
        d.settle();
        assertEquals(Phase.MAIN2, d.e.state().phase());
        assertEquals(8000, d.lp(0));
        assertTrue(now(d, freezing).isFaceUp());
        assertFalse(d.submit(1, new Action.ChangePosition(other.uid)).accepted(), "position bloquée");
        d.e.state().moveCard(ninja, ZoneType.GRAVEYARD, 0, -1);
        assertTrue(d.submit(1, new Action.ChangePosition(other.uid)).accepted(), "sans Ninja, plus de blocage");
    }

    @Test
    void freezingNeedsANinja() {
        RealDuel d = turn(2);
        CardInstance attacker = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance freezing = d.setCard("Armor Ninjitsu Art of Freezing", 0);
        attack(d, attacker, null);
        d.assertNeverOffered(0, freezing);
    }

    @Test
    void rustMistHalvesSpecialSummonedOpponentMonsters() {
        RealDuel d = turn(2);
        d.monster("Strike Ninja", 0);
        CardInstance mist = d.setCard("Armor Ninjitsu Art of Rust Mist", 0);
        mist.setFaceUp(true);
        CardInstance dragon = d.grave("Blue-Eyes White Dragon", 1);
        CardInstance reborn = d.hand("Monster Reborn", 1);
        d.activate(1, reborn, dragon);
        d.settle();
        assertEquals(1500, d.atk(dragon));
        d.endTurn();
        assertEquals(1500, d.atk(dragon), "permanent");
    }

    @Test
    void rustMistIgnoresNormalSummonsAndNeedsANinja() {
        RealDuel d = turn(2);
        CardInstance mist = d.setCard("Armor Ninjitsu Art of Rust Mist", 0);
        mist.setFaceUp(true);
        CardInstance dragon = d.grave("Blue-Eyes White Dragon", 1);
        CardInstance reborn = d.hand("Monster Reborn", 1);
        d.activate(1, reborn, dragon);
        d.settle();
        assertEquals(3000, d.atk(dragon), "aucun Ninja");
        d.monster("Strike Ninja", 0);
        CardInstance guardian = d.hand("Celtic Guardian", 1);
        normal(d, 1, guardian);
        d.settle();
        assertEquals(1400, d.atk(guardian), "Invocation Normale");
    }

    @Test
    void superTransformationSwapsAndBanishesWithTheTrap() {
        RealDuel d = turn(1);
        CardInstance ninja = d.monster("Strike Ninja", 0);
        CardInstance foe = d.monster("Celtic Guardian", 1);
        CardInstance frost = d.deck("Frostosaurus", 0);
        CardInstance eyes = d.deck("Blue-Eyes White Dragon", 0);
        CardInstance trap = d.setCard("Ninjitsu Art of Super-Transformation", 0);
        d.activate(0, trap, ninja, foe);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertTrue(q.candidates().contains(eyes.uid), "Niveau 8 ≤ 4 + 4");
        d.ok(0, new Action.Select(java.util.List.of(frost.uid)));
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, ninja));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, frost));
        CardInstance storm = d.hand("Heavy Storm", 0);
        d.activate(0, storm);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, frost));
    }

    @Test
    void superTransformationNeedsAMatchingMonsterInTheDeck() {
        RealDuel d = turn(1);
        d.monster("Strike Ninja", 0);
        d.monster("Celtic Guardian", 1);
        CardInstance trap = d.setCard("Ninjitsu Art of Super-Transformation", 0);
        assertFalse(d.canUse(0, trap), "aucun Dragon / Dinosaure / Serpent de Mer");
    }

    @Test
    void duplicationTributesAndSummonsNinjasThenDestroysThem() {
        RealDuel d = turn(1);
        CardInstance hanzo = d.monster("Senior Silver Ninja", 0);       // Niveau 6
        CardInstance strike = d.deck("Strike Ninja", 0), white = d.deck("White Ninja", 0), armed = d.deck("Armed Ninja", 0);
        CardInstance crimson = d.deck("Crimson Ninja", 0);
        CardInstance trap = d.setCard("Ninjitsu Art of Duplication", 0);
        d.activate(0, trap);
        pick(d, hanzo);
        d.passAll();
        pick(d, strike);                                                  // 4 → reste 2
        option(d, 1);
        var q = (PendingDecision.SelectCards) d.decision();
        assertFalse(q.candidates().contains(white.uid), "Niveau 4 > 2");
        d.ok(0, new Action.Select(java.util.List.of(armed.uid)));
        option(d, 0);
        d.ok(0, new Action.Select(java.util.List.of(crimson.uid)));
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, hanzo));
        assertFalse(now(d, strike).isFaceUp());
        assertEquals(BattlePosition.FACE_UP_ATTACK, now(d, armed).position());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, crimson));
        assertEquals(ZoneType.DECK, zone(d, white));
        CardInstance storm = d.hand("Heavy Storm", 0);
        d.activate(0, storm);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, strike));
        assertEquals(ZoneType.GRAVEYARD, zone(d, armed));
        assertEquals(ZoneType.GRAVEYARD, zone(d, crimson));
    }

    @Test
    void duplicationSummonsWhiteDragonNinjaAndItCannotBeRevived() {
        RealDuel d = turn(1);
        CardInstance white = d.deck("White Dragon Ninja", 0);
        d.deck("Armed Ninja", 0);
        CardInstance big = d.monster("Senior Silver Ninja", 0);
        CardInstance trap = d.setCard("Ninjitsu Art of Duplication", 0);
        d.activate(0, trap);
        pick(d, big);
        d.settle();
        assertEquals(ZoneType.DECK, zone(d, white), "Niveau 7 > 6");
        CardInstance dead = d.grave("White Dragon Ninja", 0);
        dead.markProperlySummoned();
        CardInstance reborn = d.hand("Monster Reborn", 0);
        var offer = d.offer(0, reborn);
        assertTrue(offer.isEmpty() || !offer.get().targetCandidates().contains(dead.uid), "seulement par un Art Ninjitsu");
    }

    @Test
    void whiteDragonIsNormalSummonedAndShieldsSpellTraps() {
        RealDuel d = turn(1);
        CardInstance a = d.monster("Celtic Guardian", 0), b = d.monster("Mystical Elf", 0);
        CardInstance white = d.hand("White Dragon Ninja", 0);
        normal(d, 0, white, a, b);
        d.settle();
        CardInstance mine = d.setCard("Trap Hole", 0), theirs = d.setCard("Mirror Force", 1);
        CardInstance storm = d.hand("Heavy Storm", 0);
        d.activate(0, storm);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine), "à moi : protégé");
        assertEquals(ZoneType.GRAVEYARD, zone(d, theirs), "à l'adversaire : détruit");
    }
}
