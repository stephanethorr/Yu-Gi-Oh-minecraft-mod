package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Cosmo Blazer (et Message in a Bottle), lot H. */
class CblzHTest {

    @Test
    void pyrorexDestroysAndBothTakeHalfTheOriginalAtk() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        for (int i = 0; i < 5; i++) d.grave("UFO Turtle", 0);
        CardInstance rex = d.hand("Pyrorex the Elemental Lord", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        procedure(d, 0, rex);
        d.passAll();
        fire(d, rex, skull);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertEquals(8000 - 1250, d.lp(0));
        assertEquals(8000 - 1250, d.lp(1));
    }

    @Test
    void redDustonCannotBeTributedNorUsedAsMaterialAndBurnsItsController() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance red = d.monster("Red Duston", 0);
        assertFalse(tryNormal(d, 0, d.hand("Summoned Skull", 0)) );
        assertFalse(d.submit(0, new Action.NormalSummon(d.hand("Summoned Skull", 0).uid, List.of(red.uid))).accepted());
        assertFalse(MaterialRules.xyz(RealDuel.card("Gem-Knight Pearl"), List.of(RealDuel.card("Red Duston"), RealDuel.card("Red Duston"))));
        assertTrue(MaterialRules.neverFusionMaterial(RealDuel.card("Red Duston")));
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settle();
        assertEquals(7500, d.lp(0));
    }

    @Test
    void redDustonOnlyOneFaceUp() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        d.monster("Red Duston", 0);
        assertFalse(tryNormal(d, 0, d.hand("Red Duston", 0)));
    }

    @Test
    void gladiusOnlyWithOneOtherBlackwingFaceUpAndSurvivesOnce() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance g = d.hand("Blackwing - Gladius the Midnight Sun", 0);
        assertFalse(tryProcedure(d, 0, g));
        CardInstance other = d.monster("Blackwing - Damascus the Polar Night", 0);
        d.monster("Mystical Elf", 0, DOWN);
        procedure(d, 0, g);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        d.advanceTo(4, Phase.MAIN1);
        attack(d, d.monster("Summoned Skull", 1), g);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, g));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, other));
    }

    @Test
    void damascusDiscardsForFiveHundredInTheDamageStep() {
        RealDuel d = turn(3);
        CardInstance wing = d.monster("Blackwing - Gladius the Midnight Sun", 0);
        CardInstance dam = d.hand("Blackwing - Damascus the Polar Night", 0);
        d.activate(0, dam, wing);
        d.passAll();
        assertEquals(1300, d.atk(wing));
        assertEquals(ZoneType.GRAVEYARD, zone(d, dam));
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(800, d.atk(wing));
    }

    @Test
    void remoraDetachesAndRevivesTwoFish() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance remora = d.hand("Xyz Remora", 0);
        assertFalse(tryProcedure(d, 0, remora));
        CardInstance pearl = d.monster("Gem-Knight Pearl", 0);
        CardInstance u1 = d.hand("Mystical Elf", 0), u2 = d.hand("Mystical Elf", 0);
        d.e.state().moveCard(u1, ZoneType.OVERLAY, 0, pearl.uid);
        d.e.state().moveCard(u2, ZoneType.OVERLAY, 0, pearl.uid);
        CardInstance f1 = d.grave("Spear Shark", 0), f2 = d.grave("Double Shark", 0);
        procedure(d, 0, remora, u1, u2);
        assertEquals(ZoneType.GRAVEYARD, zone(d, u1));
        fire(d, remora, f1, f2);
        d.passAll();
        d.settle();
        assertEquals(DEF, now(d, f1).position());
        assertTrue(d.e.viewFor(0) != null);
        assertFalse(d.submit(0, new Action.ChangePosition(f1.uid)).accepted());
        // Xyz d'un monstre EAU permis, sinon non
        var wind = extra(d, "Gem-Knight Pearl", 0);
        assertFalse(d.e.xyzOptions(0).stream().anyMatch(o -> o.materialUids().contains(f1.uid) && o.extraUid() == wind.uid));
        var water = extra(d, "Black Ray Lancer", 0);
        assertFalse(d.e.xyzOptions(0).stream().anyMatch(o -> o.extraUid() == water.uid && o.materialUids().contains(f1.uid)
                && o.materialUids().size() > 3));
    }

    @Test
    void volcannonDestroysBothAndBurns() {
        RealDuel d = turn(1);
        CardInstance a = d.monster("Cyber Dragon", 0), b = d.monster("Solar Flare Dragon", 0);
        CardInstance v = extra(d, "Ignition Beast Volcannon", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        CardInstance poly = d.hand("Polymerization", 0);
        d.activate(0, poly);
        d.passAll();
        d.choose(v);
        d.choose(a, b);
        option(d, 0);
        fire(d, v, skull);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertEquals(ZoneType.GRAVEYARD, zone(d, v));
        assertEquals(8000 - 2500, d.lp(1));
    }

    @Test
    void inariComesBackAtYourNextStandbyAfterACardEffect() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance inari = d.hand("Inari Fire", 0);
        assertFalse(tryProcedure(d, 0, inari));
        d.monster("Dark Magician", 0);
        procedure(d, 0, inari);
        d.settle();
        d.activate(0, d.hand("Dark Hole", 0));
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, inari));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, inari));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, inari));
    }

    @Test
    void shiryuOneTributeAndBurnsEachEndPhase() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance s = d.hand("Pyrotech Mech - Shiryu", 0);
        normal(d, 0, s, d.monster("Mystical Elf", 0));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(7000, d.lp(0));
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(6000, d.lp(0));
    }

    @Test
    void starDrawingCountsAsFiveAndTheXyzDraws() {
        RealDuel d = turn(1);
        CardInstance star = d.monster("Star Drawing", 0);
        CardInstance five = d.monster("Cyber Dragon", 0);
        CardInstance xyz = extra(d, "Tiras, Keeper of Genesis", 0);
        int hand = d.handSize(0);
        procedure(d, 0, xyz, star, five);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, xyz));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void leotaurGainsOnlyInTheDamageStepAgainstNonNormal() {
        for (String foe : new String[]{"Man-Eater Bug", "Giant Soldier of Stone"}) {
            RealDuel d = turn(3);
            CardInstance leo = d.monster("Leotaur", 0);
            CardInstance target = d.monster(foe, 1, DEF);
            assertEquals(1500, d.atk(leo));
            attack(d, leo, target);
            d.passAll();
            d.settle();
            assertEquals(foe.equals("Man-Eater Bug") ? ZoneType.GRAVEYARD : ZoneType.MONSTER_ZONE, zone(d, target));
        }
    }

    @Test
    void dimensionSplashOnlyWhenBanishedWhileSet() {
        RealDuel d = turn(1);
        CardInstance splash = d.setCard("Xyz Dimension Splash", 0);
        d.assertNeverOffered(0, splash);
        CardInstance a = d.deck("White Night Dragon", 0), b = d.deck("Ice Master", 0);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Nobleman of Extermination", 1), splash);
        d.passAll();
        fire(d, splash);
        d.passAll();
        d.choose(a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, b));
        assertTrue(d.e.state().card(a.uid) != null);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void breakthroughNegatesFromTheFieldThenFromTheGraveyardNextTurn() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Breakthrough Skill", 0);
        CardInstance gravity = d.monster("Marauding Captain", 1);
        d.activate(0, trap, gravity);
        d.passAll();
        d.settle();
        assertTrue(d.e.state().card(gravity.uid) != null);
        assertFalse(d.canUse(0, trap), "pas le tour où elle est allée au Cimetière");
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, trap, "grave_negate", gravity);
        d.passAll();
        assertEquals(ZoneType.BANISHED, zone(d, trap));
    }

    @Test
    void breakthroughNegationEndsWhenTheMonsterIsFlippedDown() {
        RealDuel d = turn(1);
        CardInstance trap = d.setCard("Breakthrough Skill", 0), moon = d.hand("Book of Moon", 0);
        CardInstance foe = d.monster("Marauding Captain", 1);
        d.activate(0, trap, foe);
        d.passAll();
        d.settle();
        assertTrue(Dt07bCTest.negated(d, d.e.state().card(foe.uid)));
        d.activate(0, moon, foe);
        d.passAll();
        d.e.state().card(foe.uid).setPosition(com.ygocraft.engine.state.BattlePosition.FACE_UP_ATTACK);
        d.e.state().card(foe.uid).setFaceUp(true);
        assertFalse(Dt07bCTest.negated(d, d.e.state().card(foe.uid)));
    }

    @Test
    void messageInABottleSummonsThreeAndCostsFourThousandWithoutXyz() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance a = d.grave("Mystical Elf", 0), b = d.grave("Penguin Soldier", 0), c = d.grave("Summoned Skull", 0);
        CardInstance m = d.hand("Message in a Bottle", 0);
        d.activate(0, m, a, b, c);
        d.passAll();
        d.settle();
        assertEquals(0, d.atk(c));
        assertFalse(tryProcedure(d, 0, d.hand("Cyber Dragon", 0)));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(4000, d.lp(0));
    }

    @Test
    void messageInABottleNoLossWhenYouXyzSummon() {
        RealDuel d = turn(1);
        emptyHand(d, 0);
        CardInstance a = d.grave("Mystical Elf", 0), b = d.grave("Giant Soldier of Stone", 0), c = d.grave("Cyber Dragon", 0),
                e = d.grave("Penguin Soldier", 0);
        CardInstance four = d.monster("Gemini Elf", 0);
        CardInstance pearl = extra(d, "Gem-Knight Pearl", 0);
        d.activate(0, d.hand("Message in a Bottle", 0), a, c, e);
        d.passAll();
        d.settle();
        procedure(d, 0, pearl, a, four);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(8000, d.lp(0));
    }
}
