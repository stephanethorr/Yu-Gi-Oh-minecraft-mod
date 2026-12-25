package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.ExvcBMeklordTest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Extreme Victory, lot B : Magies et Pièges. */
class ExvcBSpellsTest {
    static final String NISAMU = ExvcBCardsTest.NISAMU;

    @Test
    void fortissimoSummonsOneArmyPerTurn() {
        RealDuel d = turn(3);
        CardInstance field = field(d, "Fortissimo the Mobile Fortress", 0);
        assertFalse(d.canUse(0, field));
        CardInstance a = d.hand(WISEL, 0);
        d.hand(SKIEL_A, 0);
        d.activate(0, field);
        d.passAll();
        d.ok(0, new Action.Select(java.util.List.of(a.uid)));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        assertFalse(d.canUse(0, field));
    }

    @Test
    void boonDrawsTwoOnlyWithExactlyTwoMeklordsAndSkipsBattle() {
        RealDuel d = turn(3);
        CardInstance boon = d.hand("Boon of the Meklord Emperor", 0);
        d.monster(WISEL, 0);
        assertFalse(d.canUse(0, boon));
        d.monster(SKIEL_A, 1);
        CardInstance third = d.monster("Kuriboh", 1);
        assertFalse(d.canUse(0, boon), "un autre monstre face recto");
        d.e.state().moveCard(third, ZoneType.GRAVEYARD, 1, -1);
        int hand = d.handSize(0);
        d.activate(0, boon);
        d.passAll();
        assertEquals(hand - 1 + 2, d.handSize(0));
        d.ok(0, new Action.NextPhase());
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void resoluteArmyProtectsAttackPositionArmiesAndNegatesThem() {
        RealDuel d = turn(3);
        CardInstance wisel = d.monster(WISEL, 0), granel = d.monster(GRANEL_A, 0, DEF);
        field(d, "The Resolute Meklord Army", 0);
        assertEquals(1800, d.atk(wisel), "effet annulé");
        assertEquals(1700, d.atk(granel), "en Défense : pas concerné");
        d.endTurn();
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(skull.uid, wisel.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wisel));
        assertEquals(8000 - 700, d.lp(0));
    }

    @Test
    void rebootShufflesAMeklordFromHandToGetAMeklordCardBack() {
        RealDuel d = turn(3);
        CardInstance reboot = d.hand("Reboot", 0);
        CardInstance target = d.grave("Meklord Factory", 0);
        assertFalse(d.canUse(0, reboot), "pas de Meklord en main");
        CardInstance inHand = d.hand(WISEL, 0);
        d.activate(0, reboot, target);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, target));
        assertTrue(d.where(0, ZoneType.HAND, c -> c.data.name().equals(WISEL)).isEmpty());
        assertEquals(1, d.where(0, ZoneType.DECK, c -> c.data.name().equals(WISEL)).size());
    }

    @Test
    void runawayKarakuriBoostsAndNegatesUntilEndPhase() {
        RealDuel d = turn(3);
        CardInstance nisamu = d.monster(NISAMU, 0);
        CardInstance spell = d.hand("Runaway Karakuri", 0);
        d.activate(0, spell, nisamu);
        d.passAll();
        assertEquals(2400, d.atk(nisamu));
        d.endTurn();
        assertEquals(1400, d.atk(nisamu));
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(skull.uid, nisamu.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, nisamu));
    }

    @Test
    void powerUpAdapterEquipsAMorphtronicAndGivesItsAtkToAnother() {
        RealDuel d = turn(3);
        CardInstance celfon = d.monster("Morphtronic Boarden", 0);
        CardInstance elf = d.monster("Gemini Elf", 0);
        CardInstance trap = d.setCard("Power-Up Adapter", 0);
        d.activate(0, trap, celfon);
        d.passAll();
        d.ok(0, new Action.Select(java.util.List.of(elf.uid)));
        d.settle();
        assertEquals(1900 + 500, d.atk(elf));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(celfon.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void chaosInfinityRaisesEveryDefenseMonsterAndBorrowsAMeklord() {
        RealDuel d = turn(3);
        CardInstance mine = d.monster("Battle Ox", 0, DEF), theirs = d.monster("Giant Soldier of Stone", 1, DOWN);
        theirs.setFaceUp(false);
        CardInstance trap = d.setCard("Chaos Infinity", 0);
        assertFalse(d.canUse(0, trap), "aucun Meklord");
        CardInstance wisel = d.grave(WISEL, 0);
        d.activate(0, trap);
        d.passAll();
        d.ok(0, new Action.Select(java.util.List.of(wisel.uid)));
        d.settle();
        assertEquals(ATK, now(d, mine).position());
        assertEquals(ATK, now(d, theirs).position());
        assertTrue(now(d, theirs).isFaceUp());
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wisel));
        assertEquals(1800, d.atk(wisel));
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wisel));
    }

    @Test
    void mektimedBlastDestroysOneOfEachSide() {
        RealDuel d = turn(3);
        CardInstance wisel = d.monster(WISEL, 0), skull = d.monster("Summoned Skull", 1);
        CardInstance trap = d.setCard("Mektimed Blast", 0);
        d.activate(0, trap, wisel, skull);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, wisel));
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
    }

    @Test
    void meklordFactoryRecoversAnArmyAndDestroysTheAttackedMeklord() {
        RealDuel d = turn(3);
        CardInstance wisel = d.monster(WISEL, 0);
        CardInstance army = d.grave(SKIEL_A, 0);
        CardInstance trap = d.setCard("Meklord Factory", 0);
        d.endTurn();
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(skull.uid, wisel.uid));
        d.activate(0, trap, army);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, army));
        assertEquals(ZoneType.GRAVEYARD, zone(d, wisel));
        assertEquals(8000, d.lp(0));
    }

    @Test
    void cashShedNegatesOnlyOpponentCardsWhileADefenseKarakuriStands() {
        RealDuel d = turn(3);
        CardInstance nisamu = d.monster(NISAMU, 0);
        CardInstance shed = d.setCard("Karakuri Cash Shed", 0);
        d.endTurn();
        CardInstance hinotama = d.setCard("Hinotama", 1);
        d.activate(1, hinotama);
        assertFalse(d.canUse(0, shed), "pas en Défense");
        d.passAll();
        nisamu.setPosition(DEF);
        CardInstance second = d.setCard("Hinotama", 1);
        d.activate(1, second);
        d.activate(0, shed);
        d.passAll();
        assertEquals(7500, d.lp(0));
        assertEquals(ZoneType.GRAVEYARD, zone(d, second));
    }
}
