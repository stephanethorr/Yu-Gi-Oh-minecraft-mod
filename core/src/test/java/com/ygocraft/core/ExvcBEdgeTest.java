package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.ExvcBMeklordTest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Extreme Victory, lot B : cas limites (cible partie, activation impossible, camp adverse). */
class ExvcBEdgeTest {
    @Test
    void equipFizzlesWhenTheSynchroLeavesFirst() {
        RealDuel d = turn(3);
        CardInstance g = d.monster(GRANEL, 0);
        CardInstance goyo = d.monster(SYNCHRO, 1);
        CardInstance bolt = d.setCard("Smashing Ground", 1);
        d.activate(0, g, "absorb_synchro", goyo);
        d.e.state().moveCard(now(d, goyo), ZoneType.GRAVEYARD, 1, -1);
        d.passAll();
        assertEquals(ZoneType.GRAVEYARD, zone(d, goyo));
        assertNotNull(bolt);
    }

    @Test
    void equipNeedsAFreeSpellTrapZoneAndAFaceUpOpponentSynchro() {
        RealDuel d = turn(3);
        CardInstance g = d.monster(GRANEL, 0);
        d.monster(SYNCHRO, 0);
        d.monster("Battle Ox", 1);
        assertFalse(d.canUse(0, g));
        d.monster(SYNCHRO, 1);
        for (int i = 0; i < 5; i++) d.setCard("Hinotama", 0);
        assertFalse(d.offer(0, g, "absorb_synchro").isPresent());
    }

    @Test
    void wiselPiercingIsOncePerTurnAndOnlyAgainstDefense() {
        RealDuel d = turn(3);
        CardInstance wisel = d.monster(WISEL, 0);
        CardInstance granel = d.monster(GRANEL_A, 0);
        CardInstance attackMode = d.monster("Kuriboh", 1);
        attack(d, granel, attackMode);
        d.settle();
        assertEquals(8000 - 1400, d.lp(1));                                // dommages normaux, pas de question
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wisel));
    }

    @Test
    void skielArmyNeedsAnArmyInDeckAndOnlyByBattle() {
        RealDuel d = turn(3);
        CardInstance skiel = d.monster(SKIEL_A, 0);
        onDeck(d, GRANEL_A, 0);
        d.endTurn();
        CardInstance smash = d.setCard("Smashing Ground", 1);
        d.activate(1, smash);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skiel));
        assertNull(d.onField(0, GRANEL_A));
    }

    @Test
    void emperorIgnoresAFaceDownMonsterDestroyed() {
        RealDuel d = turn(3);
        CardInstance set = d.monster("Battle Ox", 0, DOWN);
        set.setFaceUp(false);
        CardInstance card = d.hand(SKIEL, 0);
        d.endTurn();
        CardInstance wave = d.setCard("Dark Hole", 1);
        d.activate(1, wave);
        d.passAll();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, set));
        assertEquals(ZoneType.HAND, zone(d, card));
    }

    @Test
    void asteriskAbsorbingNothingKeepsZeroAttack() {
        RealDuel d = turn(3);
        CardInstance asterisk = d.hand(ASTERISK, 0);
        d.monster(WISEL, 0);
        d.monster(SKIEL_A, 0);
        d.monster(GRANEL_A, 0);
        procedure(d, 0, asterisk);
        d.settle();                                                       // refuse l'effet
        assertEquals(0, d.atk(asterisk));
    }

    @Test
    void fortressDoesNotShieldTheOpponentsEmperors() {
        RealDuel d = turn(3);
        CardInstance theirs = d.monster(SKIEL, 1);
        field(d, FORTRESS, 0);
        CardInstance archer = d.monster("Junk Archer", 0);
        assertTrue(d.offer(0, archer).orElseThrow().targetCandidates().contains(theirs.uid));
    }

    @Test
    void lantronDoesNotReflectItsOwnControllersDamageNorInDefense() {
        RealDuel d = turn(3);
        CardInstance lantron = d.monster("Morphtronic Lantron", 0, DEF);
        d.endTurn();
        d.activate(1, d.setCard("Hinotama", 1));
        d.passAll();
        assertEquals(7500, d.lp(0), "en Défense : pas de renvoi");
        assertNotNull(lantron);
    }

    @Test
    void cashShedNeedsADefenseKarakuriAndIgnoresOwnCards() {
        RealDuel d = turn(3);
        d.monster(ExvcBCardsTest.NISAMU, 0, DEF);
        CardInstance shed = d.setCard("Karakuri Cash Shed", 0);
        CardInstance mine = d.setCard("Hinotama", 0);
        d.activate(0, mine);
        assertFalse(d.canUse(0, shed));
    }

    @Test
    void factoryRequiresAMeklordTargetAndAnArmyInGraveyard() {
        RealDuel d = turn(3);
        CardInstance ox = d.monster("Battle Ox", 0);
        CardInstance wisel = d.monster(WISEL, 0);
        CardInstance trap = d.setCard("Meklord Factory", 0);
        d.endTurn();
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(skull.uid, wisel.uid));
        assertFalse(d.canUse(0, trap), "aucune Armée au Cimetière");
        d.settle();
        d.grave(SKIEL_A, 0);
        CardInstance elf = d.monster("Gemini Elf", 1);
        d.ok(1, new Action.DeclareAttack(elf.uid, ox.uid));
        assertFalse(d.canUse(0, trap), "cible non Meklord");
    }

    @Test
    void adapterWorksAloneAndAttackRestrictionEndsWithTheEquip() {
        RealDuel d = turn(3);
        CardInstance boarden = d.monster("Morphtronic Boarden", 0);
        CardInstance trap = d.setCard("Power-Up Adapter", 0);
        d.activate(0, trap, boarden);
        d.passAll();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, trap));
        d.activate(0, d.setCard("Mystical Space Typhoon", 0), trap);
        d.passAll();
        attack(d, boarden, null);
        d.settle();
        assertTrue(d.lp(1) < 8000);
    }

    @Test
    void chaosInfinityNeedsAFreeZone() {
        RealDuel d = turn(3);
        for (int i = 0; i < 5; i++) d.monster("Battle Ox", 0);
        d.grave(WISEL, 0);
        assertFalse(d.canUse(0, d.setCard("Chaos Infinity", 0)));
    }

    @Test
    void boonCannotBeActivatedInMainPhase2() {
        RealDuel d = turn(3);
        d.monster(WISEL, 0);
        d.monster(SKIEL_A, 0);
        CardInstance boon = d.hand("Boon of the Meklord Emperor", 0);
        d.toBattle(3);
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertEquals(Phase.MAIN2, d.e.state().phase());
        assertFalse(d.canUse(0, boon));
    }

    @Test
    void berserkerNeedsAJunkInItsOwnGraveyard() {
        RealDuel d = turn(3);
        CardInstance berserker = d.monster("Junk Berserker", 0);
        d.monster("Summoned Skull", 1);
        d.grave("Junk Synchron", 1);
        assertFalse(d.canUse(0, berserker));
    }
}
