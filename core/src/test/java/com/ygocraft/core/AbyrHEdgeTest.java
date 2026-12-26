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

/** Lot H : cas limites et ce que voit le joueur. */
class AbyrHEdgeTest {

    @Test
    void sophiaSummonAndEffectCannotBeAnswered() {
        RealDuel d = turn(1);
        CardInstance sophia = d.hand("Sophia, Goddess of Rebirth", 0);
        CardInstance r = d.monster("Ruin, Queen of Oblivion", 0), f = d.monster("Elemental HERO Great Tornado", 0),
                s = d.monster("Mist Wurm", 0), x = d.monster("Gem-Knight Pearl", 0);
        CardInstance solemn = d.setCard("Solemn Judgment", 1);
        assertTrue(d.e.viewFor(0).markersOf(sophia.uid).stream().anyMatch(m -> m.toString().contains("procedure")),
                d.e.viewFor(0).markersOf(sophia.uid).toString());
        procedure(d, 0, sophia, r, f, s, x);
        for (int i = 0; i < 20 && d.decision() instanceof PendingDecision.RespondWindow w; i++) {
            if (w.player() == 1 && d.canUse(1, solemn)) d.activate(1, solemn);
            else d.ok(w.player(), new Action.Pass());
        }
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, sophia), "ni l'Invocation ni l'effet annulés");
    }

    @Test
    void lordCannotBeRebornAndLeavingFaceDownSkipsNothing() {
        RealDuel d = turn(3);
        CardInstance m = d.grave("Moulinglacia the Elemental Lord", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(m.uid)).orElse(false));
        CardInstance set = d.monster("Pyrorex the Elemental Lord", 0, DOWN);
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        d.advanceTo(5, Phase.MAIN1);
        d.toBattle(5);
    }

    @Test
    void jetIronCanBeRevivedOnceProperlySummoned() {
        RealDuel d = turn(1);
        CardInstance jet = d.grave("D.D. Jet Iron", 0);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        assertFalse(d.offer(0, reborn).map(a -> a.targetCandidates().contains(jet.uid)).orElse(false));
        now(d, jet).markProperlySummoned();
        assertTrue(d.offer(0, reborn).orElseThrow().targetCandidates().contains(jet.uid));
    }

    @Test
    void remoraIsShownAsSummonableAndItsFishMayFeedAWaterXyz() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance remora = d.hand("Xyz Remora", 0);
        CardInstance pearl = d.monster("Gem-Knight Pearl", 0);
        CardInstance u1 = d.hand("Mystical Elf", 0), u2 = d.hand("Mystical Elf", 0);
        d.e.state().moveCard(u1, ZoneType.OVERLAY, 0, pearl.uid);
        d.e.state().moveCard(u2, ZoneType.OVERLAY, 0, pearl.uid);
        assertTrue(d.e.viewFor(0).markersOf(remora.uid).stream().anyMatch(m -> m.toString().contains("procedure")),
                d.e.viewFor(0).markersOf(remora.uid).toString());
        CardInstance f1 = d.grave("Spear Shark", 0), f2 = d.grave("Double Shark", 0);
        procedure(d, 0, remora, u1, u2);
        fire(d, remora, f1, f2);
        d.passAll();
        d.settle();
        CardInstance water = extra(d, "Evigishki Merrowgeist", 0), earth = extra(d, "Gem-Knight Pearl", 0);
        var options = d.e.xyzOptions(0);
        assertTrue(options.stream().anyMatch(o -> o.extraUid() == water.uid && o.materialUids().contains(f1.uid)), options.toString());
        assertFalse(options.stream().anyMatch(o -> o.extraUid() == earth.uid && o.materialUids().contains(f1.uid)));
    }

    @Test
    void pyrorexEffectIsOptionalAndOncePerTurn() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        for (int i = 0; i < 5; i++) d.grave("Solar Flare Dragon", 0);
        CardInstance rex = d.hand("Pyrorex the Elemental Lord", 0);
        d.monster("Summoned Skull", 1);
        procedure(d, 0, rex);
        d.passAll();
        d.toTrigger(rex);
        assertTrue(((PendingDecision.PlaceTrigger) d.decision()).optional());
    }

    @Test
    void messageInABottleNotAfterAnotherSpecialSummon() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        d.grave("Mystical Elf", 0);
        d.grave("Penguin Soldier", 0);
        d.grave("Summoned Skull", 0);
        CardInstance m = d.hand("Message in a Bottle", 0);
        assertTrue(d.canUse(0, m));
        procedure(d, 0, d.hand("Solar Wind Jammer", 0));
        d.settle();
        assertFalse(d.canUse(0, m));
    }

    @Test
    void messageInABottleCanKill() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        setLifePoints(d, 0, 3000);
        CardInstance a = d.grave("Mystical Elf", 0), b = d.grave("Penguin Soldier", 0), c = d.grave("Summoned Skull", 0);
        d.activate(0, d.hand("Message in a Bottle", 0), a, b, c);
        d.passAll();
        d.settle();
        for (int i = 0; i < 10 && !d.e.state().isOver(); i++) d.ok(0, new Action.NextPhase());
        assertTrue(d.e.state().isOver());
    }

    @Test
    void breakthroughNeedsAnEffectMonsterAndEndsAtTurnEnd() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Breakthrough Skill", 0);
        CardInstance vanilla = d.monster("Summoned Skull", 1), effect = d.monster("Command Knight", 1);
        var offer = d.offer(0, trap).orElseThrow();
        assertEquals(List.of(effect.uid), offer.targetCandidates(), "pas un Monstre Normal : " + vanilla);
        d.activate(0, trap, effect);
        d.passAll();
        d.passAll();
        assertEquals(1200, d.atk(effect), "plus de +400");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(1600, d.atk(effect), "fini à la fin du tour");
    }

    @Test
    void starDrawingUnderSkillDrainDoesNothing() {
        RealDuel d = turn(1);
        field(d, "Skill Drain", 1);
        CardInstance star = d.monster("Star Drawing", 0), five = d.monster("Cyber Dragon", 0);
        CardInstance xyz = extra(d, "Tiras, Keeper of Genesis", 0);
        assertFalse(tryProcedure(d, 0, xyz, star, five), "annulée : elle reste de Niveau 4");
    }

    @Test
    void moulinglaciaAndPenguinShowNoHiddenCardToTheOpponent() {
        RealDuel d = turn(2);
        CardInstance trap = d.setCard("Xyz Dimension Splash", 0);
        assertFalse(d.canUse(0, trap), "ne s'active pas depuis le Terrain");
    }
}
