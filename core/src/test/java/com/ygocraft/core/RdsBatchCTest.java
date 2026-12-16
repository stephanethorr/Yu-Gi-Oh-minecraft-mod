package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.PgdBatchATest.option;
import static org.junit.jupiter.api.Assertions.*;

/** RDS, lot C : auras, Element Magician / Saurus, Homunculus, Ballista, Ultimate Insect LV3, Nightmare Penguin. */
class RdsBatchCTest {

    @Test
    void harpieLady1PowersUpEveryWindMonster() {
        RealDuel d = new RealDuel();
        CardInstance h1 = d.monster("Harpie Lady 1", 0);
        CardInstance foe = d.monster("Harpie Lady", 1);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertEquals(1600, d.atk(h1));
        assertEquals(1300 + 300, d.atk(foe), "aussi les monstres WIND adverses");
        assertEquals(800, d.atk(elf));
    }

    @Test
    void harpieLady1CountsAsHarpieLadyForElegantEgotist() {
        RealDuel d = new RealDuel();
        d.monster("Harpie Lady 1", 0);
        d.deck("Harpie Lady Sisters", 0);
        CardInstance egotist = d.hand("Elegant Egotist", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertTrue(d.offer(0, egotist).isPresent());
    }

    @Test
    void perfectMachineKingGainsForEachOtherMachine() {
        RealDuel d = new RealDuel();
        CardInstance k1 = d.monster("Perfect Machine King", 0);
        d.monster("Perfect Machine King", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertEquals(2700 + 500, d.atk(k1));
    }

    @Test
    void nightmarePenguinBouncesWhenFlippedAndPowersUpWater() {
        RealDuel d = new RealDuel();
        CardInstance penguin = d.monster("Nightmare Penguin", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(penguin.uid));
        d.settle();
        assertEquals(ZoneType.HAND, d.e.state().card(elf.uid).zone());
        assertEquals(900 + 200, d.atk(penguin));
    }

    @Test
    void elementSaurusGainsWithFireAndElementMagicianAttacksAgainWithWind() {
        RealDuel d = new RealDuel();
        CardInstance saurus = d.monster("Element Saurus", 0);
        d.monster("Hinotama Soul", 0);
        CardInstance magician = d.monster("Element Magician", 0);
        d.monster("Harpie Lady", 0);
        CardInstance a = d.monster("Silver Fang", 1), b = d.monster("Celtic Guardian", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertEquals(2000, d.atk(saurus));
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(magician.uid, a.uid));
        d.settle();
        d.ok(0, new Action.DeclareAttack(magician.uid, b.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, b.zone(), "2e attaque grâce au monstre WIND");
    }

    @Test
    void homunculusChangesItsAttribute() {
        RealDuel d = new RealDuel();
        CardInstance homunculus = d.monster("Homunculus the Alchemic Being", 0);
        d.monster("Harpie Lady 1", 0);                                    // +300 aux WIND : témoin de l'Attribut
        d.advanceTo(1, Phase.MAIN1);
        assertEquals(1800, d.atk(homunculus));
        d.activate(0, homunculus);
        d.passAll();
        option(d, "ygocraft.attribute.wind");
        d.settle();
        assertEquals(2100, d.atk(homunculus));
        assertTrue(d.offer(0, homunculus).isEmpty(), "une fois par tour");
    }

    @Test
    void ballistaBreaksAFaceDownDefender() {
        RealDuel d = new RealDuel();
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        CardInstance ballista = d.hand("Ballista of Rampart Smashing", 0);
        CardInstance elf = d.monster("Mystical Elf", 1, BattlePosition.FACE_DOWN_DEFENSE);   // DEF 2000
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, ballista, beaver);
        d.settle();
        assertEquals(1200, d.atk(beaver), "rien hors du calcul des dommages");
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(beaver.uid, elf.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(elf.uid).zone());
    }

    @Test
    void ultimateInsectLv3WeakensOpponentsOnlyWhenSummonedByLv1() {
        RealDuel d = new RealDuel();
        CardInstance lv1 = d.monster("Ultimate Insect LV1", 0);
        d.deck("Ultimate Insect LV3", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.toTrigger(lv1);
        PgdBatchDTest.fire(d, lv1, "lv");
        d.settle();
        assertNotNull(d.onField(0, "Ultimate Insect LV3"));
        assertEquals(800 - 300, d.atk(elf));
    }

    @Test
    void ultimateInsectLv3PlacedOtherwiseDoesNotWeaken() {
        RealDuel d = new RealDuel();
        d.monster("Ultimate Insect LV3", 0);
        CardInstance elf = d.monster("Mystical Elf", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertEquals(800, d.atk(elf));
    }
}
