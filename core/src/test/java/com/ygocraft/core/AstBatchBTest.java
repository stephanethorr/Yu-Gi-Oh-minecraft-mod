package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** AST, lot B — cartes « Monstre Normal » et Équipements. */
class AstBatchBTest {

    private static List<CardInstance> five(RealDuel d, String name) {
        List<CardInstance> l = new ArrayList<>();
        for (int i = 0; i < 5; i++) l.add(d.monster(name, 0));
        return l;
    }

    @Test
    void lawOfTheNormalNeedsFiveLowNormalsThenWipesEverythingElse() {
        RealDuel d = new RealDuel();
        CardInstance law = d.hand("The Law of the Normal", 0);
        List<CardInstance> normals = new ArrayList<>(List.of(d.monster("Skull Servant", 0), d.monster("Skull Servant", 0),
                d.monster("Skull Servant", 0), d.monster("Skull Servant", 0)));
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, law), "seulement 4");
        CardInstance fifth = d.monster("Petit Moth", 0);
        normals.add(fifth);
        CardInstance eff = d.monster("Kuriboh", 1), big = d.monster("Summoned Skull", 1);
        CardInstance foeSmall = d.monster("Skull Servant", 1);
        CardInstance trap = d.setCard("Mirror Force", 1);
        CardInstance myHand = d.hand("Sangan", 0), foeHand = d.hand("Gemini Elf", 1);
        d.activate(0, law);
        d.settle();
        normals.forEach(n -> assertEquals(ZoneType.MONSTER_ZONE, n.zone()));
        assertEquals(ZoneType.MONSTER_ZONE, foeSmall.zone(), "Normal de Niveau ≤ 2 adverse : épargné");
        for (CardInstance c : List.of(eff, big, trap)) assertEquals(ZoneType.GRAVEYARD, c.zone(), c.data.name());
        assertEquals(ZoneType.GRAVEYARD, myHand.zone());
        assertEquals(ZoneType.GRAVEYARD, foeHand.zone());
    }

    @Test
    void deltaAttackerNeedsThreeSameNameNormalsAndGivesThemDirectAttacks() {
        RealDuel d = new RealDuel();
        CardInstance delta = d.hand("Delta Attacker", 0);
        CardInstance a = d.monster("Beaver Warrior", 0), b = d.monster("Beaver Warrior", 0);
        d.monster("Feral Imp", 0);
        d.monster("Kuriboh", 1);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.canUse(0, delta), "2 Beaver Warrior seulement");
        CardInstance c3 = d.monster("Beaver Warrior", 0);
        d.activate(0, delta);
        d.settle();
        d.toBattle(3);
        assertTrue(d.submit(0, new Action.DeclareAttack(a.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.settle();
        assertEquals(8000 - 1200, d.lp(1));
        assertNotNull(b);
        assertNotNull(c3);
    }

    @Test
    void thousandEnergyBoostsLevelTwoNormalsThenDestroysThemAtEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance spell = d.hand("Thousand Energy", 0);
        CardInstance two = d.monster("Psychic Kappa", 0), one = d.monster("Skull Servant", 0), four = d.monster("Beaver Warrior", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, spell);
        d.settle();
        assertEquals(400 + 1000, d.e.effectiveAtk(two));
        assertEquals(1000 + 1000, d.e.effectiveDef(two));
        assertEquals(300, d.e.effectiveAtk(one), "Niveau 1 : inchangé");
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, two.zone(), "détruit pendant la End Phase");
        assertEquals(ZoneType.MONSTER_ZONE, one.zone());
        assertEquals(ZoneType.MONSTER_ZONE, four.zone());
    }

    @Test
    void trianglePowerBoostsLevelOneNormals() {
        RealDuel d = new RealDuel();
        CardInstance spell = d.hand("Triangle Power", 0);
        CardInstance one = d.monster("Skull Servant", 0), two = d.monster("Psychic Kappa", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, spell);
        d.settle();
        assertEquals(300 + 2000, d.e.effectiveAtk(one));
        assertEquals(200 + 2000, d.e.effectiveDef(one));
        assertEquals(400, d.e.effectiveAtk(two));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, one.zone());
        assertEquals(ZoneType.MONSTER_ZONE, two.zone());
    }

    @Test
    void optiCamouflageArmorEquipsLevelOneAndGrantsDirectAttack() {
        RealDuel d = new RealDuel();
        CardInstance armor = d.hand("Opti-Camouflage Armor", 0);
        CardInstance lv1 = d.monster("Skull Servant", 0), lv4 = d.monster("Beaver Warrior", 0);
        d.monster("Kuriboh", 1);
        d.advanceTo(3, Phase.MAIN1);
        assertThrows(AssertionError.class, () -> d.activate(0, armor, lv4), "seulement Niveau 1");
        d.activate(0, armor, lv1);
        d.settle();
        d.toBattle(3);
        assertTrue(d.submit(0, new Action.DeclareAttack(lv1.uid, Action.DeclareAttack.DIRECT)).accepted());
        d.settle();
        assertEquals(8000 - 300, d.lp(1));
        assertFalse(d.submit(0, new Action.DeclareAttack(lv4.uid, Action.DeclareAttack.DIRECT)).accepted(), "l'autre monstre n'a pas ce droit");
    }

    @Test
    void swordOfTheSoulEaterTributesOtherNormalsForAttack() {
        RealDuel d = new RealDuel();
        CardInstance sword = d.hand("Sword of the Soul-Eater", 0);
        CardInstance target = d.monster("Skull Servant", 0);
        CardInstance n1 = d.monster("Beaver Warrior", 0), n2 = d.monster("Feral Imp", 0), eff = d.monster("Kuriboh", 0);
        CardInstance big = d.monster("Summoned Skull", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertThrows(AssertionError.class, () -> d.activate(0, sword, big), "Niveau 6 : refusé");
        d.activate(0, sword, target);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, n1.zone());
        assertEquals(ZoneType.GRAVEYARD, n2.zone());
        assertEquals(ZoneType.GRAVEYARD, big.zone(), "Summoned Skull est un Normal : Sacrifié aussi");
        assertEquals(ZoneType.MONSTER_ZONE, eff.zone(), "monstre à effet : épargné");
        assertEquals(300 + 3000, d.e.effectiveAtk(target));
    }
}
