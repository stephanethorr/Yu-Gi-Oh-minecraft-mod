package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** SECE lot F : les Qliphort. */
class SeceFQliTest {

    private static CardInstance scale(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.SPELL_TRAP_ZONE, p, PlayerState.PENDULUM_LEFT);
        c.setFaceUp(true);
        return c;
    }

    private static void endTurnOffering(RealDuel d, CardInstance c) {
        d.ok(0, new Action.NextPhase());
        d.toTrigger(c);
    }

    @Test
    void monolithDrawsOnePerQliTributedThisTurn() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance mono = scale(d, "Qliphort Monolith", 0);
        CardInstance a = d.monster("Qliphort Scout", 0), b = d.monster("Qliphort Disk", 0);
        CardInstance apo = d.hand("Qliphort Stealth", 0);
        normal(d, 0, apo, a, b);
        d.settle();
        int before = d.handSize(0);
        fire(d, mono);
        d.passAll();
        assertEquals(before + 2, d.handSize(0));
    }

    @Test
    void monolithDoesNothingWithoutQliTributes() {
        RealDuel d = turn(3);
        CardInstance mono = scale(d, "Qliphort Monolith", 0);
        CardInstance t = d.monster("Celtic Guardian", 0);
        normal(d, 0, d.hand("Cyber Dragon", 0), t);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.assertNeverOffered(0, mono);
    }

    @Test
    void monolithCountsQliTributedToSet() {
        RealDuel d = turn(3);
        CardInstance mono = scale(d, "Qliphort Monolith", 0);
        CardInstance t = d.monster("Qliphort Scout", 0), hidden = d.hand("Cyber Dragon", 0);
        d.ok(0, new Action.SetMonster(hidden.uid, java.util.List.of(t.uid)));
        d.settle();
        int before = d.handSize(0);
        fire(d, mono);
        d.passAll();
        assertEquals(before + 1, d.handSize(0));
    }

    @Test
    void pendulumLockAllowsOnlyQliSpecialSummons() {
        RealDuel d = turn(3);
        scale(d, "Qliphort Monolith", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0), dead = d.grave("Celtic Guardian", 0);
        assertTrue(d.offer(0, reborn).isEmpty() || !d.offer(0, reborn).get().targetCandidates().contains(dead.uid));
    }

    @Test
    void cephalopodNormalSummonedWithoutTributeAndShrinksAsScale() {
        RealDuel d = turn(3);
        CardInstance c = d.hand("Qliphort Cephalopod", 0);
        normal(d, 0, c);
        d.settle();
        assertEquals(4, d.e.effectiveLevel(now(d, c)));
        assertEquals(1800, d.atk(c));
        RealDuel s = turn(3);
        scale(s, "Qliphort Cephalopod", 0);
        CardInstance foe = s.monster("Celtic Guardian", 1), mine = s.monster("Celtic Guardian", 0);
        assertEquals(1100, s.atk(foe));
        assertEquals(1400, s.atk(mine));
    }

    @Test
    void cephalopodTributeSummonedByQliGainsAndBurnsTheGraveDifference() {
        RealDuel d = turn(3);
        CardInstance t1 = d.monster("Qliphort Scout", 0), t2 = d.monster("Celtic Guardian", 0);
        for (int i = 0; i < 5; i++) d.grave("Kuriboh", 1);
        CardInstance c = d.hand("Qliphort Cephalopod", 0);
        normal(d, 0, c, t1, t2);
        fire(d, c);
        d.passAll();
        // Scout (Pendule) va à l'Extra Deck : mon Cimetière n'a que le Guardian → (5 - 1) x 300
        assertEquals(8000 + 1200, d.lp(0));
        assertEquals(8000 - 1200, d.lp(1));
        assertEquals(7, d.e.effectiveLevel(now(d, c)));
    }

    @Test
    void cephalopodEffectNotOfferedWithoutQliOrWithoutGap() {
        RealDuel d = turn(3);
        CardInstance t1 = d.monster("Celtic Guardian", 0), t2 = d.monster("Mystical Elf", 0);
        for (int i = 0; i < 5; i++) d.grave("Kuriboh", 1);
        CardInstance c = d.hand("Qliphort Cephalopod", 0);
        normal(d, 0, c, t1, t2);
        d.assertNeverOffered(0, c);
        RealDuel e = turn(3);
        CardInstance q = e.monster("Qliphort Scout", 0), r = e.monster("Qliphort Disk", 0), x = e.hand("Qliphort Cephalopod", 0);
        normal(e, 0, x, q, r);
        e.assertNeverOffered(0, x);
    }

    @Test
    void stealthBouncesACardAndCannotBeAnsweredByOpponent() {
        RealDuel d = turn(3);
        CardInstance t1 = d.monster("Qliphort Scout", 0), t2 = d.monster("Celtic Guardian", 0);
        CardInstance foe = d.monster("Cyber Dragon", 1), trap = d.setCard("Mirror Force", 1), answer = d.setCard("Compulsory Evacuation Device", 1);
        CardInstance c = d.hand("Qliphort Stealth", 0);
        normal(d, 0, c, t1, t2);
        fire(d, c, trap);
        assertFalse(d.canUse(1, answer), "l'adversaire ne peut pas répondre");
        d.passAll();
        assertEquals(ZoneType.HAND, zone(d, trap));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, foe));
    }

    @Test
    void stealthAsScaleBoostsQliOnly() {
        RealDuel d = turn(3);
        scale(d, "Qliphort Stealth", 0);
        CardInstance q = d.monster("Qliphort Scout", 0), o = d.monster("Celtic Guardian", 0), foe = d.monster("Qliphort Scout", 1);
        assertEquals(1300, d.atk(q));
        assertEquals(1400, d.atk(o));
        assertEquals(1000, d.atk(foe));
    }

    @Test
    void skybaseNeedsThreeQliTributesAndStealsUntilEndPhase() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Qliphort Scout", 0), b = d.monster("Qliphort Disk", 0), x = d.monster("Celtic Guardian", 0);
        CardInstance sky = d.hand("Apoqliphort Skybase", 0);
        assertFalse(d.submit(0, new Action.NormalSummon(sky.uid, java.util.List.of(a.uid, b.uid, x.uid))).accepted(), "Sacrifice non Qli");
        CardInstance c = d.monster("Qliphort Carrier", 0);
        normal(d, 0, sky, a, b, c);
        d.settle();
        CardInstance foe = d.monster("Cyber Dragon", 1);
        d.activate(0, sky, foe);
        d.passAll();
        assertEquals(0, now(d, foe).controller());
        d.ok(0, new Action.NextPhase());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(1, now(d, foe).controller());
    }

    @Test
    void skybaseIsImmuneToSpellsAndLowerLevelMonsters() {
        RealDuel d = turn(3);
        CardInstance a = d.monster("Qliphort Scout", 0), b = d.monster("Qliphort Disk", 0), c = d.monster("Qliphort Carrier", 0);
        CardInstance sky = d.hand("Apoqliphort Skybase", 0);
        normal(d, 0, sky, a, b, c);
        d.settle();
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sky));
        CardInstance reborn = d.hand("Monster Reborn", 0), dead = d.grave("Apoqliphort Skybase", 0);
        assertTrue(d.offer(0, reborn).map(o -> !o.targetCandidates().contains(dead.uid)).orElse(true), "jamais Invoqué Spécialement");
    }

    private static boolean banished(RealDuel d, CardInstance c) { return zone(d, c) == ZoneType.BANISHED; }

    @Test
    void reqliateNegatesLowNormalSummonsUntilEndOfTurn() {
        RealDuel d = turn(3);
        CardInstance q = d.monster("Qliphort Scout", 0);
        CardInstance trap = d.setCard("Re-qliate", 0);
        trap.setFaceUp(true);
        CardInstance knight = d.hand("Command Knight", 0);   // +400 ATK à vos Guerriers, lui compris
        CardInstance mate = d.monster("Celtic Guardian", 0);
        normal(d, 0, knight);
        d.settle();
        assertEquals(1400, d.atk(mate), "effet annulé jusqu'à la fin du tour");
        d.endTurn();
        assertEquals(1800, d.atk(mate));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, q));
    }

    @Test
    void reqliateNegatesAndBanishesBigSpecialSummons() {
        RealDuel d = turn(3);
        d.monster("Qliphort Scout", 0);
        CardInstance trap = d.setCard("Re-qliate", 0);
        trap.setFaceUp(true);
        CardInstance dead = d.grave("Cyber Dragon", 0), reborn = d.hand("Monster Reborn", 0);
        d.activate(0, reborn, dead);
        d.settle();
        CardInstance dd = now(d, dead);
        assertEquals(ZoneType.MONSTER_ZONE, dd.zone());
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        assertTrue(banished(d, dead), "bannie en quittant le Terrain");
    }

    @Test
    void reqliateIgnoresHighNormalAndLowSpecialSummons() {
        RealDuel d = turn(3);
        d.monster("Qliphort Scout", 0);
        d.setCard("Re-qliate", 0).setFaceUp(true);
        CardInstance dead = d.grave("Celtic Guardian", 0);
        d.activate(0, d.hand("Monster Reborn", 0), dead);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dead), "pas bannie : Niveau 4");
    }

    @Test
    void reqliateLeavesWithoutAnotherQli() {
        RealDuel d = turn(3);
        CardInstance trap = d.setCard("Re-qliate", 0), other = d.setCard("Re-qliate", 0);
        d.activate(0, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, other));
    }
}
