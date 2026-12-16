package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** IOC, 24h-2 — combat et restrictions de monstres. */
class IocBatchBTest {

    private static boolean attacks(RealDuel d, CardInstance atk, CardInstance target) {
        return d.submit(0, new Action.DeclareAttack(atk.uid, target == null ? Action.DeclareAttack.DIRECT : target.uid)).accepted();
    }

    private static RealDuel battle() {
        RealDuel d = new RealDuel();
        return d;
    }

    private static void umi(RealDuel d) {
        CardInstance umi = d.hand("Umi", 1);
        d.e.state().moveCard(umi, ZoneType.FIELD_ZONE, 1, 0);
        umi.setFaceUp(true);
    }

    @Test
    void piercingDamageToDefensePositionMonsters() {
        RealDuel d = battle();
        CardInstance ox = d.monster("Enraged Battle Ox", 0), tri = d.monster("Dark Driceratops", 0);
        CardInstance a = d.monster("Hayabusa Knight", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance b = d.monster("Hayabusa Knight", 1, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(ox.uid, a.uid));
        d.settle();
        assertEquals(8000 - 1000, d.lp(1), "1700 - 700 de DEF");
        d.ok(0, new Action.DeclareAttack(tri.uid, b.uid));
        d.settle();
        assertEquals(8000 - 1000 - 1700, d.lp(1), "2400 - 700 de DEF");
    }

    @Test
    void directAttackConditions() {
        RealDuel d = battle();
        CardInstance tyranno = d.monster("Black Tyranno", 0), drillago = d.monster("Drillago", 0);
        CardInstance def = d.monster("Hayabusa Knight", 1, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        assertTrue(attacks(d, tyranno, null), "seulement des monstres en Défense : attaque directe");
        d.settle();
        assertFalse(attacks(d, drillago, null), "Hayabusa Knight (1000 ATK) n'est pas ≥ 1600");
        d.e.state().moveCard(def, ZoneType.GRAVEYARD, 1, -1);
        d.monster("Gemini Elf", 1);
        assertTrue(attacks(d, drillago, null), "seulement un monstre face recto de 1900 ATK");
    }

    @Test
    void umiMakesBugrothDirectAndFishUnaffectedBySpells() {
        RealDuel d = battle();
        CardInstance bug = d.monster("Amphibious Bugroth MK-3", 0);
        CardInstance fish = d.monster("Torpedo Fish", 1), shell = d.monster("Cannonball Spear Shellfish", 1);
        d.monster("Hayabusa Knight", 1);
        d.hand("Dark Hole", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        assertFalse(attacks(d, bug, null), "pas d'Umi : pas d'attaque directe");
        umi(d);
        assertTrue(attacks(d, bug, null), "Umi face recto");
        d.settle();
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, fish.zone());
        assertEquals(ZoneType.MONSTER_ZONE, shell.zone());
    }

    @Test
    void matazaMakesTwoAttacks() {
        RealDuel d = battle();
        CardInstance mataza = d.monster("Mataza the Zapper", 0);
        CardInstance a = d.monster("Hayabusa Knight", 1), b = d.monster("Mystical Elf", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(mataza.uid, a.uid));
        d.settle();
        assertTrue(attacks(d, mataza, b), "2e attaque");
    }

    @Test
    void berserkGorillaIsDestroyedInDefensePositionAndMustAttack() {
        RealDuel d = battle();
        CardInstance gorilla = d.monster("Berserk Gorilla", 0, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, gorilla.zone());
    }

    @Test
    void desKangarooDestroysWeakerAttackersOnly() {
        RealDuel d = battle();
        CardInstance kanga = d.monster("Des Kangaroo", 1, BattlePosition.FACE_UP_DEFENSE);        // DEF 1700
        CardInstance weak = d.monster("Beaver Warrior", 0), strong = d.monster("Summoned Skull", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(weak.uid, kanga.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, weak.zone(), "ATK 1200 < DEF 1700");
        d.ok(0, new Action.DeclareAttack(strong.uid, kanga.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, kanga.zone());
        assertEquals(ZoneType.MONSTER_ZONE, strong.zone());
    }

    @Test
    void invaderOfDarknessStopsTheOpponentsQuickPlaySpells() {
        RealDuel d = battle();
        d.monster("Invader of Darkness", 0);
        CardInstance mst = d.hand("Mystical Space Typhoon", 1), ring = d.hand("Dark Hole", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.canUse(1, mst), "Quick-Play adverse bloquée");
        assertTrue(d.canUse(1, ring), "une Magie Normale reste possible");
    }

    @Test
    void getsuFuhmaDestroysAFiendThatSurvivedTheBattle() {
        RealDuel d = battle();
        CardInstance fuhma = d.monster("Getsu Fuhma", 0);
        CardInstance trainer = d.monster("D.D. Trainer", 1, BattlePosition.FACE_UP_DEFENSE);       // DEF 2000 > 1700
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(fuhma.uid, trainer.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, trainer.zone());
        assertEquals(ZoneType.MONSTER_ZONE, fuhma.zone());
    }

    @Test
    void hyperHammerheadReturnsTheSurvivorToTheHand() {
        RealDuel d = battle();
        CardInstance head = d.monster("Hyper Hammerhead", 0);
        CardInstance spirit = d.monster("Earthbound Spirit", 1, BattlePosition.FACE_UP_DEFENSE);   // DEF 2000 > 1500
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(head.uid, spirit.uid));
        d.settle();
        assertEquals(ZoneType.HAND, spirit.zone());
    }

    @Test
    void prickleFairyProtectsInsectsAndForcesDefense() {
        RealDuel d = battle();
        CardInstance fairy = d.monster("Prickle Fairy", 1, BattlePosition.FACE_UP_DEFENSE);
        CardInstance bug = d.monster("Basic Insect", 1);
        CardInstance beaver = d.monster("Beaver Warrior", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        assertFalse(attacks(d, beaver, bug), "pas d'attaque contre un Insecte");
        d.ok(0, new Action.DeclareAttack(beaver.uid, fairy.uid));
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, beaver.position());
    }
}
