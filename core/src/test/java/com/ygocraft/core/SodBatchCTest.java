package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** SOD, lot C : stats continues ou conditionnelles, Équipements « Equip only to », Ninjitsu Art of Decoy. */
class SodBatchCTest {

    private static int atk(RealDuel d, CardInstance c) { return d.e.effectiveAtk(d.e.state().card(c.uid)); }

    @Test
    void enragedMukaMukaGains400PerCardInHand() {
        RealDuel d = new RealDuel();
        CardInstance muka = d.monster("Enraged Muka Muka", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertEquals(1200 + 400 * d.e.state().player(0).hand().size(), atk(d, muka));
    }

    @Test
    void baseballKidCountsOtherFireMonstersAndBurns() {
        RealDuel d = new RealDuel();
        CardInstance kid = d.monster("Ultimate Baseball Kid", 0);
        CardInstance soul = d.monster("Hinotama Soul", 0);
        d.monster("Fire Princess", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertEquals(500 + 2000, atk(d, kid));
        d.ok(0, new Action.Activate(kid.uid, "burn", List.of()));
        d.ok(0, new Action.Select(List.of(soul.uid)));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, soul.zone());
        assertEquals(8000 - 500, d.lp(1));
        assertEquals(500 + 1000, atk(d, kid));
    }

    @Test
    void penumbralSoldierLadyBeatsALightMonsterInTheDamageStep() {
        RealDuel d = new RealDuel();
        CardInstance lady = d.monster("Penumbral Soldier Lady", 0);      // 2100 (+1000 contre LIGHT)
        CardInstance elf = d.monster("Mystical Elf", 1, BattlePosition.FACE_UP_DEFENSE);   // DEF 2000
        d.advanceTo(1, Phase.MAIN1);
        assertEquals(2100, atk(d, lady));
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(lady.uid, elf.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, elf.zone());
    }

    @Test
    void elementDragonGainsAtkWithFireAndAttacksAgainWithWind() {
        RealDuel d = new RealDuel();
        CardInstance dragon = d.monster("Element Dragon", 0);
        d.monster("Hinotama Soul", 0);
        d.monster("Harpie Lady", 0);
        CardInstance a = d.monster("Silver Fang", 1), b = d.monster("Celtic Guardian", 1);
        d.advanceTo(1, Phase.MAIN1);
        assertEquals(2000, atk(d, dragon));
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(dragon.uid, a.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, a.zone());
        d.ok(0, new Action.DeclareAttack(dragon.uid, b.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, b.zone(), "2e attaque grâce au monstre WIND");
    }

    @Test
    void elementDragonWithoutWindAttacksOnce() {
        RealDuel d = new RealDuel();
        CardInstance dragon = d.monster("Element Dragon", 0);
        CardInstance a = d.monster("Silver Fang", 1), b = d.monster("Celtic Guardian", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(dragon.uid, a.uid));
        d.settle();
        assertFalse(d.submit(0, new Action.DeclareAttack(dragon.uid, b.uid)).accepted());
    }

    @Test
    void elementSoldierNegatesBattleVictimsWithEarthOnTheField() {
        RealDuel d = new RealDuel();
        CardInstance soldier = d.monster("Element Soldier", 0);
        d.monster("Celtic Guardian", 0);
        CardInstance masked = d.monster("Masked Dragon", 1);           // recruteur : son effet est annulé
        d.deck("Masked Dragon", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(soldier.uid, masked.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, masked.zone());
        assertTrue(d.where(1, ZoneType.MONSTER_ZONE, c -> c.data.name().equals("Masked Dragon")).isEmpty());
    }

    @Test
    void fusionWeaponEquipsOnlyALevelSixOrLowerFusion() {
        RealDuel d = new RealDuel();
        CardInstance flame = d.monster("Flame Swordsman", 0);           // Fusion niv. 5
        CardInstance gaia = d.monster("Gaia the Dragon Champion", 0);   // Fusion niv. 7 : pas une cible
        CardInstance weapon = d.hand("Fusion Weapon", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.Activate(weapon.uid, "activate", List.of(gaia.uid))).accepted());
        d.activate(0, weapon, flame);
        d.settle();
        assertEquals(1800 + 1500, atk(d, flame));
    }

    @Test
    void ninjitsuArtOfDecoyProtectsANinjaFromBattleDestruction() {
        RealDuel d = new RealDuel();
        CardInstance sasuke = d.monster("Ninja Grandmaster Sasuke", 0);   // 1800
        CardInstance decoy = d.setCard("Ninjitsu Art of Decoy", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, decoy, sasuke);
        d.settle();
        d.advanceTo(4, Phase.MAIN1);
        d.toBattle(4);
        d.ok(1, new Action.DeclareAttack(skull.uid, sasuke.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, sasuke.zone());
    }
}
