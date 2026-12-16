package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** AST, lot D — règles permanentes de monstres et dommages de combat doublés / annulés. */
class AstBatchDTest {

    /** Le joueur 1 (tour 2) déclare une attaque. */
    private static boolean foeAttacks(RealDuel d, CardInstance atk, CardInstance target) {
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        return d.submit(1, new Action.DeclareAttack(atk.uid, target == null ? Action.DeclareAttack.DIRECT : target.uid)).accepted();
    }

    private static void umi(RealDuel d) {
        CardInstance umi = d.hand("Umi", 1);
        d.e.state().moveCard(umi, ZoneType.FIELD_ZONE, 1, 0);
        umi.setFaceUp(true);
    }

    @Test
    void goblinKingCountsFiendsAndIsProtectedByThem() {
        RealDuel d = new RealDuel();
        CardInstance king = d.monster("Goblin King", 0);
        assertEquals(0, d.e.effectiveAtk(king));
        d.monster("Feral Imp", 0);
        CardInstance foeFiend = d.monster("Summoned Skull", 1);
        assertEquals(2000, d.e.effectiveAtk(king), "2 autres Démons sur le Terrain × 1000");
        assertEquals(2000, d.e.effectiveDef(king));
        assertFalse(foeAttacks(d, foeFiend, king), "protégé tant que vous contrôlez un autre Démon");
    }

    @Test
    void goblinKingIsAttackableWithoutAnotherOwnFiend() {
        RealDuel d = new RealDuel();
        CardInstance king = d.monster("Goblin King", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.monster("Beaver Warrior", 0);
        assertTrue(foeAttacks(d, foe, king));
    }

    @Test
    void solarFlareDragonBurnsAtYourEndPhaseAndIsProtectedByPyros() {
        RealDuel d = new RealDuel();
        CardInstance dragon = d.monster("Solar Flare Dragon", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(8000 - 500, d.lp(1), "500 à votre End Phase");
        d.monster("Hinotama Soul", 0);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, dragon.uid)).accepted());
    }

    @Test
    void thebanNightmareGainsAttackWithEmptyHandAndSpellTrapZones() {
        RealDuel d = new RealDuel();
        CardInstance theban = d.monster("Theban Nightmare", 0);
        assertEquals(1500, d.e.effectiveAtk(theban), "main non vide");
        for (CardInstance c : d.e.state().player(0).hand()) d.e.state().moveCard(c, ZoneType.DECK, 0, -1);
        assertEquals(3000, d.e.effectiveAtk(theban));
        d.setCard("Mirror Force", 0);
        assertEquals(1500, d.e.effectiveAtk(theban), "une carte dans la zone Magie/Piège");
    }

    @Test
    void rocketJumperAttacksDirectlyAgainstDefenseMonstersOnly() {
        RealDuel d = new RealDuel();
        CardInstance jumper = d.monster("Rocket Jumper", 0);
        CardInstance def = d.monster("Petit Angel", 1, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        assertTrue(d.submit(0, new Action.DeclareAttack(jumper.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.settle();
        assertEquals(8000 - 1000, d.lp(1));
        assertNotNull(def);
    }

    @Test
    void rocketJumperCannotAttackDirectlyWithAnAttackPositionMonster() {
        RealDuel d = new RealDuel();
        CardInstance jumper = d.monster("Rocket Jumper", 0);
        d.monster("Petit Angel", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        assertFalse(d.submit(0, new Action.DeclareAttack(jumper.uid, Action.DeclareAttack.DIRECT)).accepted());
    }

    @Test
    void mermaidKnightAttacksTwiceOnlyWhileUmiIsFaceUp() {
        RealDuel d = new RealDuel();
        CardInstance knight = d.monster("Mermaid Knight", 0);
        d.monster("Petit Angel", 1, BattlePosition.FACE_UP_DEFENSE);
        d.monster("Petit Angel", 1, BattlePosition.FACE_UP_DEFENSE);
        umi(d);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        List<CardInstance> foes = d.e.state().player(1).monsters();
        d.ok(0, new Action.DeclareAttack(knight.uid, foes.get(0).uid));
        d.settle();
        assertTrue(d.submit(0, new Action.DeclareAttack(knight.uid, foes.get(1).uid)).accepted(), "2e attaque avec Umi");
    }

    @Test
    void mermaidKnightHasASingleAttackWithoutUmi() {
        RealDuel d = new RealDuel();
        CardInstance knight = d.monster("Mermaid Knight", 0);
        d.monster("Petit Angel", 1, BattlePosition.FACE_UP_DEFENSE);
        d.monster("Petit Angel", 1, BattlePosition.FACE_UP_DEFENSE);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        List<CardInstance> foes = d.e.state().player(1).monsters();
        d.ok(0, new Action.DeclareAttack(knight.uid, foes.get(0).uid));
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(knight.uid, foes.get(1).uid)).accepted());
    }

    @Test
    void arcaneArcherTributesAPlantToDestroyASpellOrTrap() {
        RealDuel d = new RealDuel();
        CardInstance archer = d.monster("Arcane Archer of the Forest", 0);
        CardInstance plant = d.monster("Man Eater", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        CardInstance trap = d.setCard("Mirror Force", 1);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, archer, "arrow", trap);
        d.ok(0, new Action.Select(List.of(plant.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, plant.zone());
        assertEquals(ZoneType.GRAVEYARD, trap.zone());
        assertNotNull(foe);
    }

    @Test
    void arcaneArcherCannotBeAttackedWhileAPlantIsOnYourSide() {
        RealDuel d = new RealDuel();
        CardInstance archer = d.monster("Arcane Archer of the Forest", 0);
        d.monster("Man Eater", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        assertFalse(foeAttacks(d, foe, archer));
    }

    @Test
    void boneTowerMillsTwoCardsWhenAZombieIsSpecialSummoned() {
        RealDuel d = new RealDuel();
        d.monster("Soul-Absorbing Bone Tower", 0);
        CardInstance zombie = d.grave("Skull Servant", 0);
        CardInstance revive = d.hand("Monster Reborn", 0);
        d.advanceTo(1, Phase.MAIN1);
        int deck = d.e.state().player(1).deck().size(), gy = d.e.state().player(1).graveyard().size();
        d.activate(0, revive, zombie);
        d.settle();
        assertEquals(deck - 2, d.e.state().player(1).deck().size());
        assertEquals(gy + 2, d.e.state().player(1).graveyard().size());
    }

    @Test
    void gearGolemPaysEightHundredToAttackDirectly() {
        RealDuel d = new RealDuel();
        CardInstance golem = d.monster("Gear Golem the Moving Fortress", 0);
        d.monster("Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, golem, "golem");
        d.settle();
        assertEquals(8000 - 800, d.lp(0));
        d.toBattle(3);
        assertTrue(d.submit(0, new Action.DeclareAttack(golem.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.settle();
        assertEquals(8000 - 800, d.lp(1));
    }

    @Test
    void emissaryOfTheOasisHidesBehindLowNormalsAndCancelsTheirBattleDamage() {
        RealDuel d = new RealDuel();
        CardInstance emissary = d.monster("Emissary of the Oasis", 0);
        CardInstance low = d.monster("Skull Servant", 0);
        CardInstance foe = d.monster("Gemini Elf", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(foe.uid, emissary.uid)).accepted(), "protégé par Skull Servant");
        d.ok(1, new Action.DeclareAttack(foe.uid, low.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, low.zone());
        assertEquals(8000, d.lp(0), "dommage nul : combat avec un Normal de Niveau ≤ 3");
    }

    @Test
    void piranhaArmyDoublesDirectAttackDamage() {
        RealDuel d = new RealDuel();
        CardInstance piranha = d.monster("Piranha Army", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        assertTrue(d.submit(0, new Action.DeclareAttack(piranha.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.settle();
        assertEquals(8000 - 1600, d.lp(1));
    }

    @Test
    void stoneStatueDoublesTheDamageTheAttackerTakes() {
        RealDuel d = new RealDuel();
        CardInstance statue = d.monster("Stone Statue of the Aztecs", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance foe = d.monster("Skull Servant", 1);
        assertTrue(foeAttacks(d, foe, statue));
        d.settle();
        assertEquals(8000 - 2 * (2000 - 300), d.lp(1));
    }

    @Test
    void pikeruHealsFourHundredPerMonsterAtStandby() {
        RealDuel d = new RealDuel();
        d.monster("White Magician Pikeru", 0);
        d.monster("Skull Servant", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(8000 + 800, d.lp(0), "2 monstres : 800 au Standby du tour 3 (le tour 1 n'en a pas)");
    }
}
