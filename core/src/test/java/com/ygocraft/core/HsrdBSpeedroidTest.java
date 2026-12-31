package com.ygocraft.core;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

/** High-Speed Riders, lot B : les Speedroid. */
class HsrdBSpeedroidTest {

    @Test
    void terrortopFromHandOnlyWithNoMonsterThenSearchesOncePerTurn() {
        RealDuel d = turn(1);
        CardInstance top = d.hand("Speedroid Terrortop", 0), yoyo = d.deck("Speedroid Double Yoyo", 0);
        CardInstance other = d.deck("Speedroid Terrortop", 0);
        d.ok(0, new Action.ProcedureSummon(top.uid, java.util.List.of(), Action.ANY_ZONE));
        d.passAll();
        fire(d, top);
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertFalse(q.candidates().contains(other.uid), "pas un autre Terrortop");
        pick(d, yoyo);
        assertEquals(ZoneType.HAND, zone(d, yoyo));

        CardInstance second = d.hand("Speedroid Terrortop", 0);
        assertFalse(tryProcedure(d, 0, second), "vous contrôlez un monstre");
    }

    @Test
    void terrortopSearchesOnNormalSummonAndNotWithoutTarget() {
        RealDuel d = turn(1);
        CardInstance top = d.hand("Speedroid Terrortop", 0);
        normal(d, 0, top);
        d.settle();
        assertEquals(0, d.where(0, ZoneType.HAND, c -> c.data.name().startsWith("Speedroid")).size());
        assertTrue(d.decision() instanceof PendingDecision.OpenGameState);
    }

    @Test
    void triEyedDiceNegatesOnlyOnOpponentsTurn() {
        RealDuel d = turn(1);
        CardInstance dice = d.grave("Speedroid Tri-Eyed Dice", 0);
        d.assertNeverOffered(0, dice);
        d.advanceTo(2, Phase.MAIN1);
        CardInstance foe = d.monster("Gemini Elf", 1);
        attack(d, foe, null);
        d.windowFor(0);
        d.activate(0, dice, "grave_tridice");
        d.settle();
        assertEquals(8000, d.lp(0));
        assertEquals(ZoneType.BANISHED, zone(d, dice));
    }

    @Test
    void triEyedDiceBeforeTheAttackNegatesTheNextOne() {
        RealDuel d = turn(2);
        CardInstance dice = d.grave("Speedroid Tri-Eyed Dice", 0), foe = d.monster("Gemini Elf", 1);
        d.ok(1, new Action.NextPhase());
        d.windowFor(0);
        d.activate(0, dice, "grave_tridice");
        d.passAll();
        assertEquals(Phase.BATTLE, d.e.state().phase());
        d.ok(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000, d.lp(0));
    }

    @Test
    void doubleYoyoRevivesLevel3OrLowerSpeedroidOnNormalSummonOnly() {
        RealDuel d = turn(1);
        CardInstance top = d.grave("Speedroid Terrortop", 0), big = d.grave("Speedroid Razorang", 0);
        CardInstance other = d.grave("Gemini Elf", 0), yoyo = d.hand("Speedroid Double Yoyo", 0);
        normal(d, 0, yoyo);
        d.toTrigger(yoyo);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        assertEquals(java.util.List.of(top.uid), t.trigger().targetCandidates());
        d.ok(0, new Action.Activate(yoyo.uid, t.trigger().effectKey(), java.util.List.of(top.uid)));
        d.passAll();
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, top));
        assertEquals(ZoneType.GRAVEYARD, zone(d, big));
    }

    @Test
    void doubleYoyoTargetRemovedBeforeResolution() {
        RealDuel d = turn(1);
        CardInstance top = d.grave("Speedroid Terrortop", 0), yoyo = d.hand("Speedroid Double Yoyo", 0);
        normal(d, 0, yoyo);
        fire(d, yoyo, top);
        d.e.state().moveCard(now(d, top), ZoneType.BANISHED, 0, -1);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, top));
    }

    @Test
    void razorangCannotAttackWhenNormalSummonedButCanWhenSetAndFlipped() {
        RealDuel d = turn(3);
        CardInstance r = d.hand("Speedroid Razorang", 0);
        normal(d, 0, r);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(r.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.advanceTo(5, Phase.BATTLE);
        d.ok(0, new Action.DeclareAttack(r.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(6000, d.lp(1));
    }

    @Test
    void razorangGoesToDefenseAndWeakensForTheTurn() {
        RealDuel d = turn(1);
        CardInstance r = d.monster("Speedroid Razorang", 0), foe = d.monster("Gemini Elf", 1);
        d.activate(0, r, "razorang", foe);
        d.settle();
        assertEquals(DEF, now(d, r).position());
        assertEquals(1100, d.atk(foe));
        assertTrue(d.offer(0, r, "razorang").isEmpty(), "1 par tour et plus en Attaque");
        d.endTurn();
        assertEquals(1900, d.atk(foe));
    }

    @Test
    void menkoSpecialSummonsOnDirectAttackAndTurnsEveryAttackerDown() {
        RealDuel d = turn(2);
        CardInstance menko = d.hand("Speedroid Menko", 0);
        CardInstance a = d.monster("Gemini Elf", 1), b = d.monster("Mystic Horseman", 1);
        attack(d, a, null);
        fire(d, menko);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, menko));
        assertEquals(ATK, now(d, menko).position());
        assertEquals(DEF, now(d, a).position());
        assertEquals(DEF, now(d, b).position());
        assertEquals(8000, d.lp(0), "l'attaque n'a pas lieu");
    }

    @Test
    void menkoNotOfferedWhenAMonsterIsAttackedOrOnOwnAttack() {
        RealDuel d = turn(2);
        CardInstance menko = d.hand("Speedroid Menko", 0), wall = d.monster("Gaia The Fierce Knight", 0);
        CardInstance a = d.monster("Gemini Elf", 1);
        attack(d, a, wall);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, menko));
    }

    @Test
    void taketomborgNeedsAWindMonsterAndSummonsOnce() {
        RealDuel d = turn(1);
        CardInstance t = d.hand("Speedroid Taketomborg", 0), t2 = d.hand("Speedroid Taketomborg", 0);
        assertFalse(tryProcedure(d, 0, t));
        d.monster("Speedroid Terrortop", 0);
        procedure(d, 0, t);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t));
        assertFalse(tryProcedure(d, 0, t2), "une seule Invocation Spéciale de ce nom par tour");
    }

    @Test
    void taketomborgTributesForASpeedroidTunerAndLocksToWind() {
        RealDuel d = turn(1);
        CardInstance t = d.monster("Speedroid Taketomborg", 0), tuner = d.deck("Speedroid Red-Eyed Dice", 0);
        CardInstance notTuner = d.deck("Speedroid Double Yoyo", 0);
        d.activate(0, t, "taketomborg");
        assertEquals(ZoneType.GRAVEYARD, zone(d, t), "Sacrifice = coût");
        d.passAll();
        var q = (PendingDecision.SelectCards) d.decision();
        assertFalse(q.candidates().contains(notTuner.uid));
        pick(d, tuner);
        option(d, 0);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tuner));
        CardInstance res = d.hand("Synkron Resonator", 0);
        d.monster("Stardust Dragon", 0);
        assertFalse(tryProcedure(d, 0, res), "seuls des monstres VENT");
    }

    @Test
    void ohajikidRevivesATunerAndSynchroSummonsAWindSynchro() {
        RealDuel d = turn(1);
        CardInstance red = d.grave("Red Resonator", 1), o = d.hand("Speedroid Ohajikid", 0);
        CardInstance chanbara = extra(d, "Hi-Speedroid Chanbara", 0);
        normal(d, 0, o);
        fire(d, o, red);
        d.passAll();
        for (int i = 0; i < 6 && d.decision() instanceof PendingDecision.SelectCards s; i++) d.ok(s.player(), new Action.Select(s.candidates().subList(0, s.min())));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, chanbara));
        assertEquals(ZoneType.GRAVEYARD, zone(d, o));
        assertEquals(1, now(d, red).owner, "le Syntoniseur adverse retourne au Cimetière adverse");
        assertEquals(ZoneType.GRAVEYARD, zone(d, red));
    }

    @Test
    void ohajikidNotOfferedWithoutAMatchingSynchro() {
        RealDuel d = turn(1);
        d.grave("Red Resonator", 0);
        CardInstance o = d.hand("Speedroid Ohajikid", 0);
        normal(d, 0, o);
        d.passAll();
        assertTrue(d.decision() instanceof PendingDecision.OpenGameState, d.decision().toString());
    }

    @Test
    void redEyedDiceChangesLevelUntilEndOfTurn() {
        RealDuel d = turn(1);
        CardInstance yoyo = d.monster("Speedroid Double Yoyo", 0), dice = d.hand("Speedroid Red-Eyed Dice", 0);
        normal(d, 0, dice);
        d.toTrigger(dice);
        var t = (PendingDecision.PlaceTrigger) d.decision();
        d.ok(0, new Action.Activate(dice.uid, t.trigger().effectKey(), java.util.List.of()));
        var q = (PendingDecision.SelectCards) d.decision();
        assertEquals(5, q.candidates().size(), "1 à 6 sauf 4, le Niveau actuel du Yoyo");
        d.ok(q.player(), new Action.Select(java.util.List.of(q.candidates().get(4))));
        pick(d, yoyo);
        d.settle();
        assertEquals(6, d.e.effectiveLevel(now(d, yoyo)));
        d.endTurn();
        assertEquals(4, d.e.effectiveLevel(now(d, yoyo)));
    }
}
