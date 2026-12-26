package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.summon.MaterialRules;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchDTest.fire;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Cosmo Blazer, lot G : un test de comportement par carte (et cas limites). */
class CblzGTest {
    /** Invocation Xyz (Attaque) par les règles, puis fenêtres passées. */
    private static CardInstance xyz(RealDuel d, int p, String name, CardInstance... mats) {
        CardInstance x = extra(d, name, p);
        d.ok(p, SynchroTest.summonOf(x, mats));
        d.ok(p, new Action.Select(List.of(0)));
        return x;
    }

    private static void attach(RealDuel d, CardInstance x, String name) {
        CardInstance unit = d.hand(name, 0);
        d.e.state().moveCard(unit, ZoneType.OVERLAY, x.controller(), x.uid);
    }

    @Test
    void caliburnBoostsHealsAndReequips() {
        RealDuel d = turn(1);
        CardInstance gawayn = d.monster("Noble Knight Gawayn", 0), artorigus = d.monster("Noble Knight Artorigus", 0);
        CardInstance sword = d.equip("Noble Arms - Caliburn", 0, gawayn);
        assertEquals(1900 + 500, d.atk(gawayn));
        CardInstance second = d.hand("Noble Arms - Caliburn", 0);
        assertFalse(d.canUse(0, second), "1 seule Caliburn");
        d.activate(0, sword, "cali_heal");
        d.settle();
        assertEquals(8500, d.lp(0));
        assertTrue(d.offer(0, sword, "cali_heal").isEmpty(), "une fois par tour");
        d.activate(0, d.hand("Mystical Space Typhoon", 0), sword);
        d.passAll();
        fire(d, now(d, sword), "cali_return", artorigus);
        d.settle();
        assertEquals(artorigus.uid, now(d, sword).equippedToUid());
        assertEquals(1800 + 500, d.atk(artorigus));
    }

    @Test
    void medrautIsNormalUntilArmedThenDarkLevelFiveAndCallsAKnight() {
        RealDuel d = turn(1);
        CardInstance med = d.monster("Noble Knight Medraut", 0);
        assertTrue(med.isNormalMonster());
        CardInstance called = onDeck(d, "Noble Knight Artorigus", 0);
        assertFalse(d.canUse(0, med), "pas d'effet sans Noble Arms");
        CardInstance sword = d.equip("Noble Arms - Caliburn", 0, med);
        assertFalse(now(d, med).isNormalMonster());
        assertEquals(5, d.e.effectiveLevel(now(d, med)));
        d.activate(0, med, "oath");
        d.passThenPick(called, sword);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, called));
        assertFalse(now(d, called).position().isAttack());
        assertEquals(ZoneType.GRAVEYARD, zone(d, sword));
    }

    @Test
    void artorigusXyzSummonsWithKnightsAndCleaves() {
        RealDuel d = turn(1);
        CardInstance a = d.monster("Noble Knight Artorigus", 0), g = d.monster("Noble Knight Gawayn", 0);
        CardInstance cal = d.grave("Noble Arms - Caliburn", 0), gal = d.grave("Noble Arms - Gallatin", 0),
                arf = d.grave("Noble Arms - Arfeudutyr", 0), dup = d.grave("Noble Arms - Caliburn", 0);
        CardInstance king = xyz(d, 0, "Artorigus, King of the Noble Knights", a, g);
        d.toTrigger(king);
        var offered = ((com.ygocraft.engine.decision.PendingDecision.PlaceTrigger) d.decision()).trigger();
        assertEquals(3, offered.maxTargets());
        assertFalse(d.submit(0, new Action.Activate(king.uid, "art_arsenal", List.of(cal.uid, dup.uid))).accepted(), "noms différents");
        fire(d, king, "art_arsenal", cal, gal, arf);
        d.settle();
        for (CardInstance sword : List.of(cal, gal, arf)) assertEquals(king.uid, now(d, sword).equippedToUid(), sword.data.name());
        assertEquals(2000 + 500 + 1000, d.atk(king));
        CardInstance trap = d.setCard("Trap Hole", 1), trap2 = d.setCard("Trap Hole", 1);
        d.activate(0, king, "art_cleave");
        pick(d, now(d, a));
        d.passAll();
        pick(d, trap, trap2);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap2));
    }

    @Test
    void joanLosesAttackOnlyWhileAttackingAndReturnsAWarriorWhenKilled() {
        RealDuel d = turn(3);
        CardInstance joan = d.monster("Noble Knight Joan", 0), foe = d.monster("Judge Man", 1);
        assertEquals(1900, d.atk(joan));
        CardInstance warrior = d.grave("Celtic Guardian", 0), cost = d.hand("Tongyo", 0);
        attack(d, joan, foe);
        d.passAll();
        fire(d, joan, "joan_martyr");
        pick(d, cost);
        pick(d, warrior);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, warrior));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cost));
        assertEquals(8000 - (2200 - 1600), d.lp(0), "1900 - 300 pendant le calcul");
    }

    // ---------------------------------------------------------------- Spell Wall

    @Test
    void spellWallSummonModeSilencesTheOpponentAndStopsDamage() {
        RealDuel d = turn(1);
        CardInstance wall = d.hand("Spell Wall", 0), hole = d.setCard("Trap Hole", 1);
        d.activate(0, wall, "wall#summon");
        d.settle();
        CardInstance mage = d.hand("Aqua Madoor", 0);
        normal(d, 0, mage);
        d.assertNeverOffered(1, hole);
        CardInstance beast = d.hand("Beaver Warrior", 0);
        d.activate(0, d.hand("Ookazi", 0));
        d.settle();
        assertEquals(8000, d.lp(1), "plus de dommages ce tour");
    }

    @Test
    void spellWallAttackModeLocksUntilEndOfDamageStep() {
        RealDuel d = turn(3);
        CardInstance wall = d.hand("Spell Wall", 0), mage = d.monster("Aqua Madoor", 0), foe = d.monster("Tongyo", 1);
        CardInstance mst = d.setCard("Mystical Space Typhoon", 1);
        d.activate(0, wall, "wall#attack", mage);
        d.settle();
        attack(d, mage, foe);
        d.assertNeverOffered(1, mst);
        d.settle();
        assertEquals(8000, d.lp(1), "aucun dommage (combat compris)");
    }

    // ---------------------------------------------------------------- Valkyrian Knight

    @Test
    void valkyrianProtectsOtherWarriorsAndBringsBackABigOne() {
        RealDuel d = turn(2);
        CardInstance valk = d.monster("Valkyrian Knight", 0), ally = d.monster("Celtic Guardian", 0), foe = d.monster("Judge Man", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, ally.uid)).accepted(), "seule Valkyrian Knight est attaquable");
        CardInstance food = d.grave("Gearfried the Iron Knight", 0), big = d.grave("Judge Man", 0);
        d.ok(1, new Action.DeclareAttack(foe.uid, valk.uid));
        d.passAll();
        fire(d, valk, "valkyrie_revive");
        pick(d, food);
        pick(d, big);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, valk));
        assertEquals(ZoneType.BANISHED, zone(d, food));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, big));
    }

    // ---------------------------------------------------------------- Xyz Tribalrivals

    @Test
    void tribalrivalsDestroysTheMonsterThatFoughtMyXyzAndProtectsAgainstEffects() {
        RealDuel d = turn(3);
        CardInstance rivals = d.setCard("Xyz Tribalrivals", 0);
        d.activate(0, rivals);
        d.settle();
        CardInstance mine = d.monster("Snowdust Giant", 0), foe = d.monster("Judge Man", 1), safe = d.monster("Celtic Guardian", 1);
        attach(d, mine, "Aqua Madoor");
        attach(d, mine, "Tongyo");
        d.activate(0, d.hand("Raigeki", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        CardInstance big = d.monster("Summoned Skull", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine), "Xyz à 2 Matériels : pas détruit par un effet");
        CardInstance skull = d.monster("Summoned Skull", 1);
        attack(d, mine, skull);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine), "perd le combat (2200 contre 2500)");
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull), "mais emporte le monstre adverse");
    }

    @Test
    void tribalrivalsNeedsTwoMaterials() {
        RealDuel d = turn(3);
        d.activate(0, d.setCard("Xyz Tribalrivals", 0));
        d.settle();
        CardInstance mine = d.monster("Snowdust Giant", 0), skull = d.monster("Summoned Skull", 1);
        attach(d, mine, "Aqua Madoor");
        attack(d, mine, skull);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, skull));
    }

    // ---------------------------------------------------------------- Dimension Gate

    @Test
    void dimensionGateClosesOnADirectAttackAndReturnsTheMonster() {
        RealDuel d = turn(1);
        CardInstance mine = d.monster("Judge Man", 0), gate = d.setCard("Dimension Gate", 0), foe = d.monster("Celtic Guardian", 1);
        d.activate(0, gate, mine);
        d.settle();
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, Action.DeclareAttack.DIRECT));
        fire(d, now(d, gate), "gate_close");
        d.passAll();
        fire(d, now(d, gate), "gate_open");
        d.passAll();
        pickPosition(d);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, gate));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, mine));
    }

    private static void pickPosition(RealDuel d) {
        if (d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards) option(d, 0);
    }

    // ---------------------------------------------------------------- Infernal Flame Vixen

    @Test
    void vixenNeedsPyroMaterialsBoostsAndBanishesThreeWhenDestroyedBig() {
        RealDuel d = turn(1);
        CardInstance a = d.monster("Gem-Knight Garnet", 0), b = d.monster("Blazing Inpachi", 0);
        CardInstance vixen = xyz(d, 0, "Infernal Flame Vixen", a, b);
        d.settle();
        d.activate(0, vixen, "vixen_flare");
        pick(d, now(d, a));
        d.settle();
        assertEquals(2700, d.atk(vixen));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(2700, d.atk(vixen), "jusqu'à la End Phase adverse");
        CardInstance g1 = d.grave("Celtic Guardian", 1), g2 = d.grave("Tongyo", 1);
        d.activate(1, d.hand("Raigeki", 1));
        d.passAll();
        fire(d, vixen, "vixen_ashes", g1, g2, now(d, a));
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, g1));
        assertEquals(ZoneType.BANISHED, zone(d, a));
    }

    @Test
    void vixenUnder2500DoesNothing() {
        RealDuel d = turn(1);
        CardInstance vixen = d.monster("Infernal Flame Vixen", 0);
        d.grave("Celtic Guardian", 1);
        d.grave("Tongyo", 1);
        d.grave("Judge Man", 1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, vixen));
        assertEquals(3, d.e.state().player(1).graveyard().size());
    }

    // ---------------------------------------------------------------- Garbage Lord, Infernity Archer, Crimson Sunbird

    @Test
    void garbageLordPaysAndOnlyMakesDarkXyz() {
        RealDuel d = turn(1);
        CardInstance lord = d.hand("Garbage Lord", 0);
        procedure(d, 0, lord);
        d.settle();
        assertEquals(6000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lord));
        var dark = RealDuel.card("Number 53: Heart-eartH");
        var light = RealDuel.card("Constellar Pleiades");
        var mats = List.of(RealDuel.card("Garbage Lord"), RealDuel.card("Garbage Lord"), RealDuel.card("Garbage Lord"));
        assertTrue(MaterialRules.xyz(dark, mats));
        assertFalse(MaterialRules.xyz(light, mats.subList(0, 2)));
    }

    @Test
    void infernityArcherAttacksDirectlyWithAnEmptyHandOnly() {
        RealDuel d = turn(3);
        CardInstance archer = d.monster("Infernity Archer", 0);
        d.monster("Judge Man", 1);
        CardInstance held = d.hand("Tongyo", 0);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(archer.uid, Action.DeclareAttack.DIRECT)).accepted());
        for (CardInstance c : List.copyOf(d.e.state().player(0).hand())) d.e.state().moveCard(c, ZoneType.GRAVEYARD, 0, -1);
        d.ok(0, new Action.DeclareAttack(archer.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(6000, d.lp(1));
    }

    @Test
    void crimsonSunbirdFusesFromItsNamedMaterials() {
        var bird = RealDuel.card("Crimson Sunbird");
        assertTrue(MaterialRules.fusion(bird, List.of(RealDuel.card("Faith Bird"), RealDuel.card("Skull Red Bird"))));
        assertFalse(MaterialRules.fusion(bird, List.of(RealDuel.card("Faith Bird"), RealDuel.card("Tongyo"))));
    }
}
