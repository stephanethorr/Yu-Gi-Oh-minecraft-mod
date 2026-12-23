package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.MfcBatchATest.pick;
import static com.ygocraft.core.PtdnTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

/** PTDN, lot B : les autres monstres. */
class PtdnBatchBTest {

    @Test
    void armoredCybernEquipsWeakensAndDestroys() {
        RealDuel d = main();
        CardInstance cybern = d.monster("Armored Cybern", 0), dragon = d.monster("Cyber Dragon", 0), foe = d.monster("Dark Horus", 1);
        d.activate(0, cybern, "equip", dragon);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, cybern));
        d.activate(0, get(d, cybern), "laser", foe);
        d.settle();
        assertEquals(2100 - 1000, d.atk(get(d, dragon)));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, get(d, cybern), "unequip");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, cybern));
    }

    @Test
    void armoredCybernDiesInsteadOfTheEquippedMonster() {
        RealDuel d = main();
        CardInstance cybern = d.monster("Armored Cybern", 0), dragon = d.monster("Cyber Dragon", 0);
        d.activate(0, cybern, "equip", dragon);
        d.settle();
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, d.hand("Fissure", 1));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dragon));
        assertEquals(ZoneType.GRAVEYARD, zone(d, cybern));
    }

    @Test
    void cyberValleyDrawsTwoByBanishingBoth() {
        RealDuel d = main();
        CardInstance v = d.monster("Cyber Valley", 0), elf = d.monster("Mystical Elf", 0);
        int before = d.handSize(0);
        d.activate(0, v, "valley_draw", elf);
        d.settle();
        assertEquals(before + 2, d.handSize(0));
        assertEquals(ZoneType.BANISHED, zone(d, v));
        assertEquals(ZoneType.BANISHED, zone(d, elf));
    }

    @Test
    void cyberValleyEndsTheBattlePhaseWhenAttacked() {
        RealDuel d = new RealDuel();
        CardInstance v = d.monster("Cyber Valley", 0), foe = d.monster("Dark Horus", 1);
        d.toBattle(2);
        int before = d.handSize(0);
        attack(d, 1, foe, v);
        d.toTrigger(v);
        PgdBatchDTest.fire(d, v, "valley#guard");
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, v));
        assertEquals(before + 1, d.handSize(0));
        assertNotEquals(Phase.BATTLE == d.e.state().phase() && d.e.state().battleStep() == com.ygocraft.engine.phase.BattleStep.DAMAGE, true);
    }

    @Test
    void cyberValleyPutsACardOnTopOfTheDeck() {
        RealDuel d = main();
        CardInstance v = d.monster("Cyber Valley", 0), card = d.hand("Mystical Elf", 0), gy = d.grave("Dark Horus", 0);
        d.activate(0, v, "valley_top", gy);
        d.passAll();
        pick(d, card);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, card));
        assertEquals("Dark Horus", d.e.state().player(0).deck().getFirst().data.name());
    }

    @Test
    void cyberOuroborosDrawsWhenBanished() {
        RealDuel d = main();
        CardInstance o = d.monster("Cyber Ouroboros", 0), card = d.hand("Mystical Elf", 0);
        d.advanceTo(2, Phase.MAIN1);
        o.setPosition(BattlePosition.FACE_DOWN_DEFENSE);
        d.activate(1, d.hand("Nobleman of Crossout", 1), o);
        d.toTrigger(o);
        PgdBatchDTest.fire(d, o, "ouroboros");
        pick(d, card);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, o));
    }

    @Test
    void volcanicCounterReturnsTheBattleDamage() {
        RealDuel d = new RealDuel();
        CardInstance counter = d.grave("Volcanic Counter", 0);
        d.grave("Volcanic Shell", 0);
        CardInstance foe = d.monster("Dark Horus", 1);
        d.toBattle(2);
        attack(d, 1, foe, null);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, counter));
        assertEquals(5000, d.lp(0));
        assertEquals(5000, d.lp(1));
    }

    @Test
    void fireTrooperSendsItselfFor1000() {
        RealDuel d = main();
        CardInstance t = d.hand("Fire Trooper", 0);
        normal(d, t);
        PgdBatchDTest.fire(d, t, "trooper");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, t));
        assertEquals(7000, d.lp(1));
    }

    @Test
    void dunkerBurns500() {
        RealDuel d = main();
        CardInstance dunker = d.monster("Destiny HERO - Dunker", 0), hero = d.hand("Destiny HERO - Dasher", 0);
        d.activate(0, dunker, "dunker");
        pick(d, hero);
        d.settle();
        assertEquals(7500, d.lp(1));
    }

    @Test
    void blackVelociGainsOnAttackAndLosesWhenAttacked() {
        RealDuel d = new RealDuel();
        CardInstance v = d.monster("Black Veloci", 0), foe = d.monster("Mystical Elf", 1);
        d.toBattle(3);
        attack(d, 0, v, foe);
        d.settle();
        assertEquals(8000, d.lp(0));
        RealDuel d2 = new RealDuel();
        CardInstance v2 = d2.monster("Black Veloci", 0), foe2 = d2.monster("Summoned Skull", 1);
        d2.toBattle(2);
        attack(d2, 1, foe2, v2);
        d2.settle();
        assertEquals(8000 - (2500 - 1400), d2.lp(0));
    }

    @Test
    void coelacanthSchoolsFishAndDeniesTargeting() {
        RealDuel d = main();
        CardInstance king = d.monster("Superancient Deepsea King Coelacanth", 0), card = d.hand("Mystical Elf", 0);
        CardInstance fish = d.deck("Golden Flying Fish", 0);
        d.activate(0, king, "school");
        pick(d, card);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fish));
        d.advanceTo(2, Phase.MAIN1);
        CardInstance snatch = d.hand("Snatch Steal", 1);
        d.activate(1, snatch, king);
        d.activate(0, get(d, king), "deny");
        pick(d, get(d, fish));
        d.settle();
        assertEquals(0, get(d, king).controller());
        assertEquals(ZoneType.GRAVEYARD, zone(d, snatch));
    }

    @Test
    void cannonSoldierTributesTwo() {
        RealDuel d = main();
        CardInstance c = d.monster("Cannon Soldier MK-2", 0), a = d.monster("Mystical Elf", 0);
        d.activate(0, c, "cannon");
        pick(d, c, a);
        d.settle();
        assertEquals(6500, d.lp(1));
    }

    @Test
    void calculatorSumsLevels() {
        RealDuel d = main();
        CardInstance c = d.monster("The Calculator", 0);
        d.monster("Mystical Elf", 0);
        assertEquals((2 + 4) * 300, d.atk(c));
    }

    @Test
    void seaKoalaSetsAtkToZeroOnlyWithABeast() {
        RealDuel d = main();
        CardInstance k = d.monster("Sea Koala", 0), foe = d.monster("Dark Horus", 1);
        assertFalse(d.canUse(0, k));
        d.monster("Silver Fang", 0);
        d.activate(0, k, "koala", foe);
        d.settle();
        assertEquals(0, d.atk(foe));
    }

    @Test
    void blueThunderLeavesAnOptionToken() {
        RealDuel d = new RealDuel();
        CardInstance t = d.monster("Blue Thunder T-45", 0), foe = d.monster("Mystical Elf", 1);
        d.toBattle(3);
        attack(d, 0, t, foe);
        d.settle();
        assertNotNull(d.onField(0, "Thunder Option Token"));
    }

    @Test
    void magneticMosquitoDestroysMachines() {
        RealDuel d = main();
        CardInstance m = d.monster("Magnetic Mosquito", 0, BattlePosition.FACE_DOWN_DEFENSE), machine = d.monster("Cyber Dragon", 1);
        d.ok(0, new Action.FlipSummon(m.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, machine));
    }

    @Test
    void earthAndWindEffigiesCountAsTwoTributes() {
        RealDuel d = main();
        CardInstance earth = d.monster("Earth Effigy", 0), golem = d.hand("Gaia The Fierce Knight", 0);
        normal(d, golem, earth);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, golem));
        RealDuel d2 = main();
        CardInstance wind = d2.monster("Wind Effigy", 0), dragon = d2.hand("Dark Magician", 0);
        assertFalse(d2.submit(0, new Action.NormalSummon(dragon.uid, List.of(wind.uid))).accepted(), "monstre à effet ou non-VENT : 1 seul Sacrifice ne suffit pas pour un niveau 7+");
    }

    @Test
    void twinkleMossDrawsAndAppliesByType() {
        RealDuel d = new RealDuel();
        CardInstance moss = d.monster("Neo-Spacian Twinkle Moss", 0), foe = d.monster("Dark Horus", 1);
        CardInstance top = d.deck("Mystical Elf", 0);
        java.util.List<CardInstance> deck = d.e.state().player(0).deck();
        d.toBattle(2);
        int before = d.handSize(0);
        attack(d, 1, foe, moss);
        d.settle();
        assertEquals(before + 1, d.handSize(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, moss), "monstre pioché : la Battle Phase se termine");
    }

    @Test
    void stormNeosWipesSpellsAndShufflesEverythingBack() {
        RealDuel d = main();
        CardInstance neos = d.monster("Elemental HERO Neos", 0), air = d.monster("Neo-Spacian Air Hummingbird", 0);
        CardInstance aqua = d.monster("Neo-Spacian Aqua Dolphin", 0);
        CardInstance storm = d.e.state().createCard(RealDuel.card("Elemental HERO Storm Neos"), 0, ZoneType.EXTRA_DECK);
        d.ok(0, new Action.ProcedureSummon(storm.uid, List.of(neos.uid, air.uid, aqua.uid), Action.ANY_ZONE));
        d.settle();
        CardInstance trap = d.setCard("Mirror Force", 1), elf = d.monster("Mystical Elf", 1);
        d.activate(0, get(d, storm), "storm");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.EXTRA_DECK, zone(d, storm));
        assertTrue(d.e.state().player(1).monsters().isEmpty(), "tout le Terrain mélangé dans le Deck");
    }

    @Test
    void rainbowNeosSendsAMonsterToShuffleTheOpponents() {
        RealDuel d = main();
        CardInstance neos = d.monster("Rainbow Neos", 0), mine = d.monster("Mystical Elf", 0), foe = d.monster("Dark Horus", 1);
        d.activate(0, neos, "neos_monsters");
        d.passAll();
        pick(d, mine);
        d.settle();
        assertTrue(d.e.state().player(1).monsters().isEmpty());
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
        assertFalse(d.canUse(0, get(d, neos)), "une fois par tour, les trois confondus");
    }

    @Test
    void darknightParshathDrawsAfterAKill() {
        RealDuel d = new RealDuel();
        CardInstance p = d.monster("Darknight Parshath", 0), foe = d.monster("Mystical Elf", 1);
        d.grave("Dark Crusader", 0);
        d.grave("Dark Crusader", 0);
        d.toBattle(3);
        assertEquals(1900 + 200, d.atk(p));
        int before = d.handSize(0);
        attack(d, 0, p, foe);
        d.toTrigger(p);
        PgdBatchDTest.fire(d, p, "parshath");
        d.settle();
        assertEquals(before + 1, d.handSize(0));
    }

    @Test
    void macrotremaBoostsWaterWhenItLeaves() {
        RealDuel d = main();
        CardInstance m = d.monster("Deepsea Macrotrema", 0), pikeman = d.monster("Atlantean Pikeman", 0);
        d.activate(0, d.setCard("Raigeki Break", 0), m);
        pick(d, d.e.state().player(0).hand().getFirst());
        d.settle();
        assertEquals(1900, d.atk(pikeman));
    }

    @Test
    void goldenFlyingFishTributesAFishToDestroy() {
        RealDuel d = main();
        CardInstance g = d.monster("Golden Flying Fish", 0), other = d.monster("Golden Flying Fish", 0), foe = d.monster("Dark Horus", 1);
        d.activate(0, g, "fish");
        pick(d, other);
        pick(d, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void primeMaterialDragonHealsInsteadOfDamageAndNegatesDestruction() {
        RealDuel d = main();
        CardInstance p = d.monster("Prime Material Dragon", 0), card = d.hand("Mystical Elf", 0);
        d.activate(0, d.hand("Meteor of Destruction", 0));
        d.settle();
        assertEquals(9000, d.lp(1));
        d.advanceTo(2, Phase.MAIN1);
        CardInstance hole = d.hand("Dark Hole", 1);
        d.activate(1, hole);
        d.activate(0, p, "shield");
        pick(d, card);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, p));
    }

    @Test
    void lonefireBlossomCallsAPlant() {
        RealDuel d = main();
        CardInstance l = d.monster("Lonefire Blossom", 0), giga = d.deck("Regenerating Rose", 0);
        d.activate(0, l, "blossom");
        pick(d, l);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, giga));
    }

    @Test
    void aztekipedeNeedsAnInsectAndMills() {
        RealDuel d = main();
        CardInstance a = d.hand("Aztekipede, the Worm Warrior", 0);
        assertFalse(procedure(d, a));
        CardInstance bug = d.grave("Man-Eater Bug", 0);
        assertTrue(procedure(d, a));
        pick(d, bug);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
    }

    @Test
    void castleGateFiresATributedMonstersOriginalAtk() {
        RealDuel d = main();
        CardInstance gate = d.monster("Castle Gate", 0), t = d.monster("Dark Crusader", 0);
        d.activate(0, gate, "gate");
        pick(d, t);
        d.settle();
        assertEquals(8000 - 1600, d.lp(1));
    }

    @Test
    void fieldCommanderPutsAWarriorOnTop() {
        RealDuel d = main();
        CardInstance r = d.hand("Field-Commander Rahz", 0), w = d.deck("Dark Crusader", 0);
        normal(d, r);
        d.settle();
        assertEquals("Dark Crusader", d.e.state().player(0).deck().getFirst().data.name());
    }

    @Test
    void gladiatorDariusShufflesItselfAfterBattle() {
        RealDuel d = new RealDuel();
        CardInstance darius = d.monster("Gladiator Beast Darius", 0), foe = d.monster("Mystical Elf", 1);
        CardInstance next = d.deck("Gladiator Beast Andal", 0);
        d.toBattle(3);
        attack(d, 0, darius, foe);
        d.toTrigger(darius);
        PgdBatchDTest.fire(d, darius, "tagout");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, next));
        assertNull(d.onField(0, "Gladiator Beast Darius"));
    }

    @Test
    void mutantMindmasterAttacksWithABorrowedMonster() {
        RealDuel d = new RealDuel();
        CardInstance m = d.monster("Mutant Mindmaster", 0), target = d.monster("Mystical Elf", 1), puppet = d.monster("Dark Horus", 1);
        d.toBattle(3);
        attack(d, 0, m, target);
        d.toTrigger(m);
        PgdBatchDTest.fire(d, m, "mind", puppet);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, target));
        d.advanceTo(3, Phase.MAIN2);
        assertEquals(1, get(d, puppet).controller());
    }

    @Test
    void hannibalNecromancerDestroysAFaceUpTrap() {
        RealDuel d = main();
        CardInstance h = d.hand("Hannibal Necromancer", 0);
        CardInstance trap = d.setCard("Mirror Force", 1);
        trap.setFaceUp(true);
        normal(d, h);
        d.settle();
        d.activate(0, get(d, h), "hannibal", trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void rainbowNeosFusesNeosWithAnUltimateCrystal() {
        var rainbow = RealDuel.card("Rainbow Neos");
        var neos = RealDuel.card("Elemental HERO Neos");
        assertTrue(com.ygocraft.engine.summon.MaterialRules.fusion(rainbow, List.of(neos, RealDuel.card("Rainbow Dark Dragon"))));
        assertTrue(com.ygocraft.engine.summon.MaterialRules.fusion(rainbow, List.of(neos, RealDuel.card("Rainbow Dragon"))));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.fusion(rainbow, List.of(neos, RealDuel.card("Mystical Elf"))));
    }
}
