package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Photon Shockwave, lot B. */
class PhswBCardsTest {

    @Test
    void naturiaMarronSendsFromDeckAndRecycles() {
        RealDuel d = turn(1);
        CardInstance marron = d.hand("Naturia Marron", 0), beetle = onDeck(d, "Naturia Beetle", 0);
        normal(d, 0, marron);
        fire(d, marron);
        d.passThenPick(beetle);
        assertEquals(ZoneType.GRAVEYARD, zone(d, beetle));
        CardInstance rock = d.grave("Naturia Rock", 0);
        int hand = d.handSize(0);
        d.activate(0, marron, "harvest", beetle, rock);
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
        assertEquals(0, d.e.state().player(0).graveyard().stream().filter(c -> c.data.name().startsWith("Naturia")).count(), "les deux mélangées");
        assertTrue(d.offer(0, marron, "harvest").isEmpty(), "une fois par tour");
    }

    @Test
    void naturiaMarronNeedsTwoNaturiaInGraveyard() {
        RealDuel d = turn(1);
        CardInstance marron = d.monster("Naturia Marron", 0);
        d.grave("Naturia Rock", 0);
        d.grave("Beaver Warrior", 0);
        assertTrue(d.offer(0, marron, "harvest").isEmpty());
    }

    @Test
    void priorProcedureLocksHighLevelsAndRelaysAMonster() {
        RealDuel d = turn(1);
        CardInstance prior = d.hand("Prior of the Ice Barrier", 0);
        assertFalse(tryProcedure(d, 0, prior), "aucun Ice Barrier");
        d.monster("Cryomancer of the Ice Barrier", 0);
        procedure(d, 0, prior);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, prior));
        CardInstance big = d.grave("General Raiho of the Ice Barrier", 0), small = d.grave("Blizzed, Defender of the Ice Barrier", 0);
        assertFalse(d.offer(0, prior, "relay").orElseThrow().targetCandidates().contains(big.uid), "Niveau 6 bloqué ce tour");
        d.activate(0, prior, "relay", small);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, prior), "coût : Sacrifice");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
    }

    @Test
    void priorCannotTargetAnotherPrior() {
        RealDuel d = turn(1);
        CardInstance prior = d.monster("Prior of the Ice Barrier", 0);
        d.grave("Prior of the Ice Barrier", 0);
        assertTrue(d.offer(0, prior, "relay").isEmpty());
    }

    @Test
    void vylonOhmReturnsTheEquipAtTheNextStandby() {
        RealDuel d = turn(1);
        CardInstance equip = d.grave("Vylon Filament", 0), ohm = d.hand("Vylon Ohm", 0);
        normal(d, 0, ohm);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, equip));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.BANISHED, zone(d, equip), "Standby adverse : pas encore");
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.HAND, zone(d, equip));
    }

    @Test
    void dualSlasherAttacksTwiceAndPierces() {
        RealDuel d = turn(3);
        CardInstance slasher = d.monster("Laval Dual Slasher", 0);
        CardInstance wall = d.monster("Beaver Warrior", 1, DEF), wall2 = d.monster("Beaver Warrior", 1, DEF);
        for (int i = 0; i < 3; i++) d.grave("Laval Miller", 0);
        int lp = d.lp(1);
        attack(d, slasher, wall);
        d.settle();
        assertEquals(lp - (2400 - 1500), d.lp(1), "perforant");
        d.ok(0, new Action.DeclareAttack(slasher.uid, wall2.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall2));
        assertFalse(d.submit(0, new Action.DeclareAttack(slasher.uid, Action.DeclareAttack.DIRECT)).accepted(), "une seule relance");
    }

    @Test
    void dualSlasherWithOneLavalDoesNothingSpecial() {
        RealDuel d = turn(3);
        CardInstance slasher = d.monster("Laval Dual Slasher", 0);
        CardInstance wall = d.monster("Beaver Warrior", 1, DEF), wall2 = d.monster("Beaver Warrior", 1, DEF);
        d.grave("Laval Miller", 0);
        int lp = d.lp(1);
        attack(d, slasher, wall);
        d.settle();
        assertEquals(lp, d.lp(1));
        assertFalse(d.submit(0, new Action.DeclareAttack(slasher.uid, wall2.uid)).accepted());
    }

    @Test
    void gemTurtleFlipSearchesGemKnightFusion() {
        RealDuel d = turn(3);
        CardInstance turtle = d.monster("Gem-Turtle", 1, DOWN), fusion = onDeck(d, "Gem-Knight Fusion", 1);
        attack(d, d.monster("Beaver Warrior", 0), turtle);
        d.toTrigger(turtle);
        fire(d, turtle);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, fusion));
    }

    @Test
    void lancelordWithoutTributeGoesAwayAtTheEndPhaseAndRecoversBanishedFire() {
        RealDuel d = turn(1);
        CardInstance lord = d.hand("Laval Lancelord", 0), fire = d.banished("Laval Miller", 0);
        normal(d, 0, lord);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lord));
        for (int i = 0; i < 6 && d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.OpenGameState; i++)
            d.ok(0, new Action.NextPhase());
        for (int i = 0; i < 20 && zone(d, lord) != ZoneType.GRAVEYARD; i++) d.settleOneForTest();
        assertEquals(ZoneType.GRAVEYARD, zone(d, lord));
        assertEquals(ZoneType.BANISHED, zone(d, fire), "envoyée, pas détruite");
    }

    @Test
    void lancelordDestroyedRecoversBanishedFire() {
        RealDuel d = turn(2);
        CardInstance lord = d.monster("Laval Lancelord", 0), fire = d.banished("Laval Miller", 0);
        CardInstance raigeki = d.hand("Raigeki", 1);
        d.activate(1, raigeki);
        d.passAll();
        fire(d, lord, fire);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, fire));
    }

    @Test
    void gishkiBeastRevivesInDefense() {
        RealDuel d = turn(1);
        CardInstance ariel = d.grave("Gishki Ariel", 0), beast = d.hand("Gishki Beast", 0);
        normal(d, 0, beast);
        fire(d, beast, ariel);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ariel));
        assertTrue(now(d, ariel).position().isDefense());
    }

    @Test
    void emeraldBanishesItselfAndANormalMonsterForAGemKnightFusion() {
        RealDuel d = turn(1);
        CardInstance emerald = d.monster("Gem-Knight Emerald", 0), vanilla = d.monster("Gem-Knight Garnet", 0);
        CardInstance ruby = d.grave("Gem-Knight Ruby", 0);
        d.e.state().card(ruby.uid).markProperlySummoned();
        d.activate(0, emerald, "trade", ruby);
        pick(d, vanilla);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, emerald));
        assertEquals(ZoneType.BANISHED, zone(d, vanilla));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ruby));
    }

    @Test
    void emeraldNeedsANormalMonster() {
        RealDuel d = turn(1);
        CardInstance emerald = d.monster("Gem-Knight Emerald", 0);
        d.monster("Gem-Armadillo", 0);
        CardInstance ruby = d.grave("Gem-Knight Ruby", 0);
        d.e.state().card(ruby.uid).markProperlySummoned();
        assertTrue(d.offer(0, emerald, "trade").isEmpty());
    }
}
