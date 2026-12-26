package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.AbyrATest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** NUMH lot C : un comportement par carte, plus les cas limites. */
class NumhCTest {
    static final String COWBOY = "Gagaga Cowboy", LEVIATHAN = "Number 17: Leviathan Dragon";

    @Test
    void chakraIsRitualSummonedByItsOwnSpell() {
        RealDuel d = main();
        CardInstance spell = d.hand("Resurrection of Chakra", 0), chakra = d.hand("Chakra", 0), a = d.hand(ELF, 0), b = d.monster(ELF, 0);
        d.activate(0, spell);
        pick(d, chakra);
        ritualWith(d, a, b);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, chakra));
        RealDuel x = main();
        x.hand("Chakra", 0);
        x.hand("Kuriboh", 0);
        assertFalse(x.canUse(0, x.hand("Resurrection of Chakra", 0)), "Niveau total < 7");
    }

    @Test
    void stoicChallengeAddsAtkDoublesMonsterBattleDamageAndDestroysItsMonsterWhenItLeaves() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance host = xyz(d, COWBOY, 0, ELF, ELF), foe = d.monster("Kuriboh", 1);   // 1500 + 2*600
        CardInstance eq = d.equip("Stoic Challenge", 0, host);
        assertEquals(2700, d.atk(host));
        assertFalse(d.canUse(0, host), "ses effets ne peuvent pas être activés");
        CardInstance second = d.hand("Stoic Challenge", 0);
        assertFalse(d.canUse(0, second), "un seul « Stoic Challenge » contrôlé");
        attack(d, host, foe);
        d.settle();
        assertEquals(8000 - 2 * (2700 - 300), d.lp(1));
        // fin du tour adverse : envoyée au Cimetière, le monstre équipé est détruit
        d.advanceTo(4, Phase.MAIN1);
        d.advanceTo(5, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, eq));
        assertEquals(ZoneType.GRAVEYARD, zone(d, host));
    }

    @Test
    void stoicChallengeNeedsAnXyzWithMaterialAndDoesNotDoubleDirectAttacks() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        emptyHand(d, 1);
        d.monster(COWBOY, 0).markProperlySummoned();
        assertFalse(d.canUse(0, d.hand("Stoic Challenge", 0)), "sans Matériel");
        CardInstance host = xyz(d, COWBOY, 0, ELF);
        d.equip("Stoic Challenge", 0, host);
        attack(d, host, null);
        d.settle();
        assertEquals(8000 - 2100, d.lp(1));
    }

    @Test
    void ultimatrainerNeedsAnXyzMaterialToDrawAndCannotBeTargeted() {
        RealDuel d = main();
        CardInstance coach = xyz(d, "CXyz Coach Lord Ultimatrainer", 0, COWBOY, ELF);
        d.deck(ELF, 0);
        CardInstance target = d.hand("Fissure", 1);
        d.activate(0, coach, "coach");
        pick(d, coach.overlayUnits().get(1));
        finish(d);
        assertEquals(1, d.handSize(0));
        assertEquals(8000 - 800, d.lp(1), "c'était un monstre");
        assertFalse(offered(d, 0, coach, "coach"), "une fois par tour");
        CardInstance plain = xyz(d, "CXyz Coach Lord Ultimatrainer", 0, ELF);
        assertFalse(offered(d, 0, plain, "coach"), "sans Monstre Xyz en Matériel");
        CardInstance hole = d.hand("Change of Heart", 0);
        d.hand("Monster Reborn", 0);
        assertFalse(d.offer(1, target).map(a -> a.targetCandidates().contains(coach.uid)).orElse(false));
    }

    @Test
    void unformedVoidGainsTheirXyzAttackInTheirMainPhaseOnly() {
        RealDuel d = turn(2);
        emptyHand(d, 0);
        emptyHand(d, 1);
        CardInstance mine = xyz(d, "Unformed Void", 0, ELF, ELF, ELF);
        xyz(d, LEVIATHAN, 1, ELF);
        normal(d, 1, d.hand("Kuriboh", 1));
        d.windowFor(0);
        d.activate(0, mine, "absorb");
        d.ok(0, new Action.Select(List.of(mine.overlayUnits().get(0).uid)));
        finish(d);
        d.settle();
        assertEquals(2000, d.atk(mine));
        RealDuel x = main();
        CardInstance v = xyz(x, "Unformed Void", 0, ELF);
        xyz(x, LEVIATHAN, 1, ELF);
        assertFalse(offered(x, 0, v, "absorb"), "pas à votre tour");
    }

    @Test
    void overlayCaptureDetachesEverythingAndAttachesItselfAsMaterial() {
        RealDuel d = main();
        CardInstance mine = xyz(d, COWBOY, 0), foe = xyz(d, LEVIATHAN, 1, ELF, ELF);
        CardInstance spell = d.hand("Overlay Capture", 0);
        d.activate(0, spell, foe, mine);
        finish(d);
        d.settle();
        assertEquals(0, now(d, foe).overlayUnits().size());
        assertEquals(1, now(d, mine).overlayUnits().size());
        assertEquals(ZoneType.OVERLAY, zone(d, spell), "la Magie devient Matériel");
    }

    @Test
    void butterspyOnlyComesWhenYouNormalSummonAWarriorAndCannotBeNormalSummoned() {
        RealDuel d = main();
        CardInstance fly = d.hand("Blue Mountain Butterspy", 0), warrior = d.hand("Gaia The Fierce Knight", 0);
        assertFalse(tryNormal(d, 0, fly), "ne peut pas être Invoqué Normalement");
        assertFalse(d.submit(0, new Action.SetMonster(fly.uid, List.of())).accepted(), "ni Posé");
        CardInstance t = d.monster(ELF, 0);
        CardInstance small = d.hand("Celtic Guardian", 0);
        normal(d, 0, small);
        fire(d, fly);
        finish(d);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fly));
        RealDuel x = main();
        CardInstance f2 = x.hand("Blue Mountain Butterspy", 0), elf = x.hand(ELF, 0);
        normal(x, 0, elf);
        x.settle();
        assertEquals(ZoneType.HAND, zone(x, f2), "Gemini Elf n'est pas Guerrier");
    }

    @Test
    void stoicChallengeFallsWithItsMonsterWhenItRunsOutOfMaterials() {
        RealDuel d = main();
        CardInstance host = xyz(d, LEVIATHAN, 0, ELF);
        CardInstance eq = d.hand("Stoic Challenge", 0);
        d.activate(0, eq, host);
        d.settle();
        d.e.state().moveCard(host.overlayUnits().get(0), ZoneType.GRAVEYARD, 0, -1);
        d.monster(ELF, 1);
        normal(d, 0, d.hand("Kuriboh", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, eq));
        assertEquals(ZoneType.GRAVEYARD, zone(d, host));
    }

    @Test
    void overlayCaptureFizzlesIfTheirMonsterLeftBeforeResolution() {
        RealDuel d = main();
        CardInstance mine = xyz(d, COWBOY, 0), foe = xyz(d, LEVIATHAN, 1, ELF);
        CardInstance spell = d.hand("Overlay Capture", 0);
        d.activate(0, spell, foe, mine);
        d.e.state().moveCard(foe, ZoneType.GRAVEYARD, 1, -1);
        d.settle();
        assertEquals(0, now(d, mine).overlayUnits().size());
        assertEquals(ZoneType.GRAVEYARD, zone(d, spell));
    }
}
