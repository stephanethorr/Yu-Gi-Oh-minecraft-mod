package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Galactic Overlord, lot H. */
class GaovHTest {
    private static int level(RealDuel d, CardInstance c) { return d.e.effectiveLevel(now(d, c)); }

    @Test
    void lightrayGearfriedNeedsFiveDifferentLightsAndNegatesASpell() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance ray = d.hand("Lightray Gearfried", 0);
        for (String n : List.of("Mystical Elf", "Ancient Elf", "Rogue Doll", "Lady of Faith")) d.grave(n, 0);
        d.grave("Mystical Elf", 0);
        assertFalse(tryProcedure(d, 0, ray), "4 noms seulement");
        CardInstance fifth = d.grave("Celtic Guardian", 0);
        d.grave("Wattkid", 0);
        procedure(d, 0, ray);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ray));
        d.endTurn();
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.windowFor(0);
        d.activate(0, ray);
        d.passThenPick(fifth);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ray));
        assertEquals(ZoneType.BANISHED, zone(d, fifth));
    }

    @Test
    void lightrayGearfriedDoesNotNegateNextToANonWarrior() {
        RealDuel d = turn(3);
        CardInstance ray = d.summonedMonster("Lightray Gearfried", 0);
        d.monster("Mystical Elf", 0);
        d.grave("Celtic Guardian", 0);
        d.endTurn();
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.windowFor(0);
        assertFalse(d.canUse(0, ray));
    }

    @Test
    void trialAndTribulationDrawsForOneTribute() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance trial = d.hand("Trial and Tribulation", 0), second = d.hand("Trial and Tribulation", 0);
        d.activate(0, trial);
        d.settle();
        assertFalse(d.canUse(0, second), "une par tour");
        CardInstance big = d.hand("Summoned Skull", 0), food = d.monster("Beaver Warrior", 0);
        normal(d, 0, big, food);
        d.settle();
        int hand = d.handSize(0);
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void trialAndTribulationWithTwoAndThreeTributes() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance trial = d.hand("Trial and Tribulation", 0), back1 = d.grave("Mystical Elf", 0), back2 = d.grave("Ancient Elf", 0);
        d.activate(0, trial);
        d.settle();
        CardInstance big = d.hand("Blue-Eyes White Dragon", 0);
        normal(d, 0, big, d.monster("Beaver Warrior", 0), d.monster("Beaver Warrior", 0));
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(2, d.e.state().player(0).hand().stream().filter(c -> c.data.name().contains("Elf")).count());
    }

    @Test
    void jumboDrillRaisesMachinesPiercesAndDefends() {
        RealDuel d = turn(3);
        CardInstance gradius = d.monster("Gradius", 0), drill = d.hand("Jumbo Drill", 0);
        CardInstance wall = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        normal(d, 0, drill);
        fire(d, drill);
        d.settle();
        assertEquals(5, level(d, drill));
        assertEquals(5, level(d, gradius));
        attack(d, drill, wall);
        d.settle();
        assertEquals(8000 - 300, d.lp(1));
        assertFalse(now(d, drill).position().isAttack());
    }

    @Test
    void tasukeKnightReturnsFromTheGraveyardAndEndsTheBattlePhaseOncePerDuel() {
        RealDuel d = turn(4);
        emptyHand(d, 0);
        CardInstance knight = d.grave("Tasuke Knight", 0), foe = d.monster("Beaver Warrior", 1);
        attack(d, foe, null);
        fire(d, knight);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, knight));
        assertEquals(8000, d.lp(0));
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void tasukeKnightNeedsAnEmptyHand() {
        RealDuel d = turn(4);
        CardInstance knight = d.grave("Tasuke Knight", 0), foe = d.monster("Beaver Warrior", 1);
        attack(d, foe, null);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, knight));
    }

    @Test
    void boundWandBoostsAndBringsItsSpellcasterBack() {
        RealDuel d = turn(3);
        CardInstance elf = d.monster("Mystical Elf", 0), wand = d.equip("Bound Wand", 0, d.e.state().card(elf.uid));
        assertEquals(800 + 400, d.atk(elf));
        CardInstance fissure = d.hand("Fissure", 1);
        d.endTurn();
        d.activate(1, fissure);
        d.passAll();
        fire(d, wand);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, elf));
    }

    @Test
    void boundWandStaysQuietWhenYourOwnEffectDestroys() {
        RealDuel d = turn(3);
        CardInstance elf = d.monster("Mystical Elf", 0), wand = d.equip("Bound Wand", 0, d.e.state().card(elf.uid));
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wand));
        assertEquals(ZoneType.GRAVEYARD, zone(d, elf));
    }

    @Test
    void dimensionSliceBanishesAfterYourSpecialSummonAndOnTheSetTurnForXyz() {
        RealDuel d = turn(3);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1);
        CardInstance slice = d.hand("Dimension Slice", 0);
        d.ok(0, new Action.SetSpellTrap(slice.uid));
        CardInstance u = extra(d, "Number 39: Utopia", 0);
        d.ok(0, new Action.ProcedureSummon(u.uid,
                List.of(d.monster("Gene-Warped Warwolf", 0).uid, d.monster("Gene-Warped Warwolf", 0).uid), Action.ANY_ZONE));
        d.ok(0, new Action.Select(List.of(0)));
        d.untilOffered(0, slice);
        d.activate(0, slice, foe);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, foe));
    }

    @Test
    void dimensionSliceWaitsForANonXyzSummon() {
        RealDuel d = turn(3);
        d.monster("Blue-Eyes White Dragon", 1);
        CardInstance slice = d.hand("Dimension Slice", 0);
        d.ok(0, new Action.SetSpellTrap(slice.uid));
        CardInstance junk = d.hand("Junk Forward", 0);
        procedure(d, 0, junk);
        d.assertNeverOffered(0, slice);
    }

    @Test
    void cameraclopsDestroysOnlyWhatOutDefendsIt() {
        RealDuel d = turn(3);
        CardInstance eye = d.monster("Cameraclops", 0), wall = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);
        attack(d, eye, wall);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wall));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void shiningElfDimsTheOpponentsSummons() {
        RealDuel d = turn(3);
        CardInstance elf = extra(d, "Shining Elf", 0);
        d.ok(0, new Action.ProcedureSummon(elf.uid,
                List.of(d.monster("Ojama Yellow", 0).uid, d.monster("Ojama Black", 0).uid), Action.ANY_ZONE));
        d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        d.endTurn();
        CardInstance foe = d.hand("Gene-Warped Warwolf", 1);
        normal(d, 1, foe);
        fire(d, elf);
        d.settle();
        assertEquals(1500, d.atk(foe));
        assertEquals(1, now(d, elf).overlayUnits().size());
    }

    @Test
    void stormDestroysAsManyOfTheirsAsYours() {
        RealDuel d = turn(3);
        CardInstance storm = d.hand("Storm", 0), mine = d.setCard("Mirror Force", 0);
        CardInstance a = d.setCard("Trap Hole", 1), b = d.setCard("Dust Tornado", 1);
        d.activate(0, storm);
        d.passThenPick(a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, b));
        RealDuel none = turn(3);
        none.setCard("Trap Hole", 1);
        CardInstance alone = none.hand("Storm", 0);
        assertFalse(none.canUse(0, alone), "rien à vous à détruire");
    }

    @Test
    void moonlitPapillonCallsAButterspyWhenSentFromTheField() {
        RealDuel d = turn(3);
        CardInstance moon = d.monster("Moonlit Papillon", 0), spy = d.deck("Morpho Butterspy", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.passAll();
        fire(d, moon);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, spy));
    }

    @Test
    void nitwitOutwitRemovesTheDiscardedAttack() {
        RealDuel d = turn(3);
        CardInstance foe = d.monster("Blue-Eyes White Dragon", 1), trap = d.setCard("Nitwit Outwit", 0), food = d.hand("Gene-Warped Warwolf", 0);
        d.activate(0, trap, foe);
        d.passThenPick(food);
        d.settle();
        assertEquals(1000, d.atk(foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, food));
    }

    @Test
    void fallingCurrentDeclaresALevel() {
        RealDuel d = turn(3);
        CardInstance mine = d.monster("Mystical Elf", 0), spell = d.hand("Falling Current", 0);
        d.monster("Beaver Warrior", 1);
        d.ok(0, new Action.Activate(spell.uid, d.offer(0, spell).orElseThrow().effectKey(), List.of(mine.uid)));
        option(d, 1);
        d.settle();
        assertEquals(2, level(d, mine));
    }

    @Test
    void nitwitOutwitNeedsAMonsterToDiscard() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        d.monster("Beaver Warrior", 1);
        CardInstance trap = d.setCard("Nitwit Outwit", 0);
        assertFalse(d.canUse(0, trap));
    }

    @Test
    void shiningElfDoesNothingToYourOwnSummons() {
        RealDuel d = turn(3);
        CardInstance elf = extra(d, "Shining Elf", 0);
        d.ok(0, new Action.ProcedureSummon(elf.uid,
                List.of(d.monster("Ojama Yellow", 0).uid, d.monster("Ojama Black", 0).uid), Action.ANY_ZONE));
        d.ok(0, new Action.Select(List.of(0)));
        d.settle();
        CardInstance mine = d.hand("Gene-Warped Warwolf", 0);
        normal(d, 0, mine);
        d.settle();
        assertEquals(2000, d.atk(mine));
    }

    @Test
    void jumboDrillTributeSummonedAlsoRaisesLevelsButNotOtherTypes() {
        RealDuel d = turn(3);
        CardInstance elf = d.monster("Mystical Elf", 0), drill = d.hand("Jumbo Drill", 0);
        normal(d, 0, drill);
        fire(d, drill);
        d.settle();
        assertEquals(4, level(d, elf));
    }
}
