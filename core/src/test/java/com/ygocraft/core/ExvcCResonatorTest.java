package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** EXVC, lot C : les « Resonator » et les Magies/Pièges de Red Dragon Archfiend. */
class ExvcCResonatorTest {
    private static final String RDA = "Red Dragon Archfiend";

    @Test
    void forceResonatorSendsItselfAndLocksMonsterTargetingDuringTheAttack() {
        RealDuel d = turn(3);
        CardInstance force = d.monster("Force Resonator", 0), a = d.monster("Gemini Elf", 0);
        CardInstance foe = d.monster("Sangan", 1), trap = d.setCard("Raigeki Break", 1);
        d.activate(0, force, a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, force));
        attack(d, a, foe);
        // l'adversaire ne peut cibler aucun monstre : Raigeki Break ne vise plus que des Magies/Pièges
        assertTrue(d.offer(1, trap).map(o -> !o.targetCandidates().contains(a.uid) && !o.targetCandidates().contains(foe.uid)).orElse(true));
        d.settle();
        // l'attaque finie, les monstres redeviennent ciblables
        d.advanceTo(4, Phase.MAIN1);
        assertTrue(d.offer(1, trap).orElseThrow().targetCandidates().contains(a.uid));
    }

    @Test
    void forceResonatorLockOnlyAppliesToThatAttacker() {
        RealDuel d = turn(3);
        CardInstance force = d.monster("Force Resonator", 0), a = d.monster("Gemini Elf", 0), b = d.monster("Beaver Warrior", 0);
        CardInstance trap = d.setCard("Raigeki Break", 1);
        d.activate(0, force, a);
        d.settle();
        attack(d, b, null);
        assertTrue(d.offer(1, trap).orElseThrow().targetCandidates().contains(b.uid));
    }

    @Test
    void forceResonatorNeedsAnotherFaceUpMonster() {
        RealDuel d = turn(3);
        CardInstance force = d.monster("Force Resonator", 0);
        assertFalse(d.canUse(0, force));
    }

    @Test
    void clockResonatorSurvivesOnceEachTurnInDefense() {
        RealDuel d = turn(3);
        CardInstance clock = d.monster("Clock Resonator", 0, DEF);
        CardInstance hole = d.hand("Dark Hole", 0), hole2 = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, clock), "1re destruction absorbée");
        d.activate(0, hole2);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, clock), "une seule fois par tour");
    }

    @Test
    void clockResonatorBattleAndEffectShareTheShieldAndAttackPositionHasNone() {
        RealDuel d = turn(4);
        CardInstance clock = d.monster("Clock Resonator", 0, DEF), elf = d.monster("Gemini Elf", 1), hole = d.hand("Dark Hole", 1);
        attack(d, elf, clock);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, clock));
        d.ok(1, new Action.NextPhase());
        d.settle();
        d.activate(1, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, clock), "bouclier déjà usé au combat");

        RealDuel up = turn(3);
        CardInstance attacking = up.monster("Clock Resonator", 0), h = up.hand("Dark Hole", 0);
        up.activate(0, h);
        up.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(up, attacking));
    }

    @Test
    void resonatorCallSearchesAResonator() {
        RealDuel d = turn(3);
        CardInstance call = d.hand("Resonator Call", 0);
        assertFalse(d.canUse(0, call), "aucun Resonator dans le Deck");
        CardInstance dark = onDeck(d, "Dark Resonator", 0);
        d.activateAndPick(0, call, dark);
        assertEquals(ZoneType.HAND, zone(d, now(d, dark)));
    }

    @Test
    void resonantDestructionDestroysWhenAResonatorIsSynchroMaterial() {
        RealDuel d = turn(3);
        CardInstance spell = d.setCard("Resonant Destruction", 0);
        d.activate(0, spell);
        d.settle();
        CardInstance tuner = d.monster("Dark Resonator", 0), elf = d.monster("Gemini Elf", 0);
        CardInstance victim = d.monster("Sangan", 1), rose = extra(d, "Black Rose Dragon", 0);
        SynchroTest.synchro(d, rose, tuner, elf);
        for (int i = 0; i < 20 && !(d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.PlaceTrigger); i++) d.settleOneForTest();
        var t = (com.ygocraft.engine.decision.PendingDecision.PlaceTrigger) d.decision();
        if (t.trigger().uid() == spell.uid) d.ok(0, new Action.Activate(spell.uid, t.trigger().effectKey(), java.util.List.of(victim.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, victim));
    }

    @Test
    void resonantDestructionLeavesAtYourSecondEndPhase() {
        RealDuel d = turn(3);
        CardInstance spell = d.setCard("Resonant Destruction", 0);
        d.activate(0, spell);
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, spell));
        d.advanceTo(6, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, spell));
    }

    @Test
    void redCarpetRevivesUpToTwoResonators() {
        RealDuel d = turn(3);
        CardInstance carpet = d.setCard("Red Carpet", 0), one = d.grave("Dark Resonator", 0), two = d.grave("Clock Resonator", 0);
        assertFalse(d.canUse(0, carpet), "pas de Synchro Dragon");
        d.monster(RDA, 1);
        d.activate(0, carpet, one, two);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, one));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, two));
    }

    @Test
    void redCarpetIsLimitedByFreeZonesAndIgnoresNonDragonSynchro() {
        RealDuel d = turn(3);
        CardInstance carpet = d.setCard("Red Carpet", 0), one = d.grave("Dark Resonator", 0), two = d.grave("Clock Resonator", 0);
        d.monster("Junk Warrior", 0);
        assertFalse(d.canUse(0, carpet), "Synchro Guerrier");
        d.monster(RDA, 0);
        for (int i = 0; i < 2; i++) d.monster("Beaver Warrior", 0);
        assertFalse(d.offer(0, carpet).orElseThrow().maxTargets() < 1);
        assertFalse(d.submit(0, new Action.Activate(carpet.uid, "activate", java.util.List.of(one.uid, two.uid))).accepted(),
                "une seule zone libre");
    }

    @Test
    void scarletSecurityDestroysAllOpposingSpellTraps() {
        RealDuel d = turn(3);
        CardInstance sec = d.hand("Scarlet Security", 0), a = d.setCard("Mirror Force", 1), b = d.setCard("Trap Hole", 1);
        CardInstance mine = d.setCard("Raigeki Break", 0);
        assertFalse(d.canUse(0, sec), "pas de Red Dragon Archfiend");
        d.monster(RDA, 0);
        d.activate(0, sec);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, mine));
    }

    @Test
    void redDragonVaseDrawsAndForbidsSummonsUntilTheOpponentsTurnEnds() {
        RealDuel d = turn(3);
        d.monster(RDA, 0);
        CardInstance vase = d.hand("Red Dragon Vase", 0), elf = d.hand("Gemini Elf", 0);
        int hand = d.handSize(0);
        d.activate(0, vase);
        d.settle();
        assertEquals(hand - 1 + 2, d.handSize(0));
        assertFalse(tryNormal(d, 0, elf));
        d.advanceTo(5, Phase.MAIN1);
        assertTrue(tryNormal(d, 0, elf), "libre après le tour adverse");
    }

    @Test
    void redDragonVaseCannotBeActivatedAfterASummon() {
        RealDuel d = turn(3);
        d.monster(RDA, 0);
        CardInstance vase = d.hand("Red Dragon Vase", 0), elf = d.hand("Gemini Elf", 0);
        normal(d, 0, elf);
        d.settle();
        assertFalse(d.canUse(0, vase));
    }
}
