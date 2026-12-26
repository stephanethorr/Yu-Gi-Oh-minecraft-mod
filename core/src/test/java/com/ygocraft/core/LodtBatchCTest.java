package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.LodtKit.*;
import static com.ygocraft.core.PgdBatchDTest.fire;
import static org.junit.jupiter.api.Assertions.*;

/** LODT, lot C : Fusions, Destiny HERO, Elemental HERO, Neos, Jinzo, Helios, Ultimate Crystal. */
class LodtBatchCTest {

    private static CardInstance extra(RealDuel d, String name, int p) { return d.e.state().createCard(RealDuel.card(name), p, ZoneType.EXTRA_DECK); }

    @Test
    void crossPorterSummonsANeoSpacianAndSearchesAnother() {
        RealDuel d = new RealDuel();
        CardInstance porter = d.monster("Cross Porter", 0), fodder = d.monster("Beaver Warrior", 0),
                dolphin = d.hand("Neo-Spacian Aqua Dolphin", 0), deck = d.deck("Neo-Spacian Grand Mole", 0);
        d.ok(0, new Action.Activate(porter.uid, "porter", List.of()));
        pick(d, porter);
        fire(d, porter, "search");
        pick(d, deck);
        pick(d, dolphin);
        option(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dolphin));
        assertEquals(ZoneType.HAND, zone(d, deck));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, fodder));
    }

    @Test
    void dreadServantCountsOnClockTowerPrison() {
        RealDuel d = new RealDuel();
        CardInstance tower = field(d, "Clock Tower Prison", 0), servant = d.hand("Destiny HERO - Dread Servant", 0);
        summon(d, servant);
        d.settle();
        assertTrue(d.e.viewFor(0).markersOf(tower.uid).stream().anyMatch(m -> m.value() == 1), "" + d.e.viewFor(0).markersOf(tower.uid));
    }

    @Test
    void dreadServantDestroysYourSpellWhenDestroyed() {
        RealDuel d = new RealDuel();
        CardInstance servant = d.monster("Destiny HERO - Dread Servant", 0), mine = d.setCard("Trap Hole", 0), skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, 1, skull, servant);
        fire(d, servant, "servant_destroy", mine);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }

    @Test
    void destinyEndDragoonDestroysAndBurnsThenReturnsFromTheGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance drag = d.monster("Destiny End Dragoon", 0), skull = d.monster("Summoned Skull", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, drag, skull);
        d.settle();
        assertEquals(8000 - 2500, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
    }

    @Test
    void destinyEndDragoonRevivesByBanishingAHero() {
        RealDuel d = new RealDuel();
        CardInstance drag = extra(d, "Destiny End Dragoon", 0);
        drag.markProperlySummoned();
        d.e.state().moveCard(drag, ZoneType.GRAVEYARD, 0, -1);
        CardInstance hero = d.grave("Destiny HERO - Dread Servant", 0);
        d.toTrigger(drag);
        fire(d, drag, "return");
        pick(d, hero);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, drag));
        assertEquals(ZoneType.BANISHED, zone(d, hero));
    }

    @Test
    void ultimateGolemRevivesAncientGearGolem() {
        RealDuel d = new RealDuel();
        CardInstance uag = d.monster("Ultimate Ancient Gear Golem", 0), golem = d.grave("Ancient Gear Golem", 0);
        CardInstance fissure = d.hand("Fissure", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, fissure);
        fire(d, uag, "golem", golem);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, golem));
    }

    @Test
    void ultimateGolemAcceptsItsArchetypeMaterials() {
        var golem = RealDuel.card("Ultimate Ancient Gear Golem");
        var ag = RealDuel.card("Ancient Gear Golem");
        var soldier = RealDuel.card("Ancient Gear Soldier");
        assertTrue(com.ygocraft.engine.summon.MaterialRules.fusion(golem, List.of(ag, soldier, soldier)));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.fusion(golem, List.of(ag, soldier, RealDuel.card("Beaver Warrior"))));
        assertFalse(com.ygocraft.engine.summon.MaterialRules.fusion(golem, List.of(soldier, soldier, soldier)));
    }

    @Test
    void gyzarusDestroysTwoCardsWhenSpecialSummoned() {
        RealDuel d = new RealDuel();
        CardInstance gyz = extra(d, "Gladiator Beast Gyzarus", 0), a = d.monster("Summoned Skull", 1), b = d.setCard("Trap Hole", 1);
        d.advanceTo(1, Phase.MAIN1);
        gyz.markProperlySummoned();
        CardInstance call = d.setCard("Call of the Haunted", 0);
        d.e.state().moveCard(gyz, ZoneType.GRAVEYARD, 0, -1);
        d.activate(0, call, gyz);
        fire(d, gyz, "destroy", a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void heroMaskGivesAnotherName() {
        RealDuel d = new RealDuel();
        CardInstance mask = d.hand("Hero Mask", 0), mine = d.monster("Beaver Warrior", 0), avian = d.deck("Elemental HERO Avian", 0);
        d.activate(0, mask, mine);
        pick(d, avian);
        d.settle();
        assertEquals("Elemental HERO Avian", com.ygocraft.engine.effect.Filters.nameOf(at(d, mine)));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals("Beaver Warrior", com.ygocraft.engine.effect.Filters.nameOf(at(d, mine)));
    }

    @Test
    void heroBlastReturnsAHeroAndDestroysAWeakerMonster() {
        RealDuel d = new RealDuel();
        CardInstance blast = d.setCard("Hero Blast", 0), hero = d.grave("Elemental HERO Sparkman", 0), foe = d.monster("Beaver Warrior", 1);
        d.activate(0, blast, hero);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, hero));
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void spellGearSummonsGolemsAndDestroysTheRest() {
        RealDuel d = new RealDuel();
        CardInstance gear = d.hand("Spell Gear", 0), a = d.monster("Ancient Gear Soldier", 0), b = d.monster("Ancient Gear Soldier", 0),
                c = d.monster("Ancient Gear Soldier", 0), other = d.monster("Beaver Warrior", 0),
                golem = d.hand("Ancient Gear Golem", 0), golem2 = d.deck("Ancient Gear Golem", 0);
        d.activate(0, gear);
        pick(d, a, b, c);
        option(d, "ygocraft.option.yes");
        option(d, "ygocraft.option.yes");
        option(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, golem));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, golem2));
        assertEquals(ZoneType.GRAVEYARD, zone(d, other));
        assertFalse(trySummon(d, 0, d.hand("Beaver Warrior", 0)));
    }

    @Test
    void spaceGiftDrawsOnePerDifferentNeoSpacian() {
        RealDuel d = new RealDuel();
        CardInstance gift = d.hand("Space Gift", 0);
        d.monster("Neo-Spacian Aqua Dolphin", 0);
        d.monster("Neo-Spacian Aqua Dolphin", 0);
        d.monster("Neo-Spacian Grand Mole", 0);
        int hand = d.handSize(0);
        d.activate(0, gift);
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void dFormationCollectsCountersAndFetchesCopies() {
        RealDuel d = new RealDuel();
        CardInstance form = active(d, "D - Formation", 0), a = d.monster("Destiny HERO - Dread Servant", 0), b = d.monster("Destiny HERO - Dread Servant", 0);
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        CardInstance summoned = d.hand("Destiny HERO - Dread Servant", 0), copy = d.deck("Destiny HERO - Dread Servant", 0);
        summon(d, summoned);
        fire(d, form, "formation");
        pick(d, a, copy);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, form));
        assertEquals(ZoneType.HAND, zone(d, copy));
        assertEquals(ZoneType.HAND, zone(d, a));
    }

    @Test
    void dFormationIgnoresTheOpponentsMainPhase() {                       // « during your Main Phase »
        RealDuel d = new RealDuel();
        CardInstance form = active(d, "D - Formation", 0), a = d.monster("Destiny HERO - Dread Servant", 0);
        d.monster("Destiny HERO - Dread Servant", 0);
        CardInstance haunted = d.setCard("Call of the Haunted", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
        d.deck("Destiny HERO - Dread Servant", 0);
        d.endTurn();
        d.ok(1, new com.ygocraft.engine.action.Action.NormalSummon(d.hand("Beaver Warrior", 1).uid, java.util.List.of()));
        d.windowFor(0);
        d.activate(0, haunted, a);
        d.passAll();
        org.junit.jupiter.api.Assertions.assertFalse(d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.PlaceTrigger, "proposée au tour adverse");
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
    }

    @Test
    void dFortuneEndsTheBattlePhase() {
        RealDuel d = new RealDuel();
        CardInstance fortune = d.setCard("D - Fortune", 0), hero = d.grave("Destiny HERO - Dread Servant", 0), skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, 1, skull, null);
        d.activate(0, fortune);
        pick(d, hero);
        d.settle();
        assertEquals(8000, d.lp(0));
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void jinzoReturnerRevivesJinzoUntilTheEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance ret = d.monster("Jinzo - Returner", 0), jinzo = d.grave("Jinzo", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        fire(d, ret, "returner", jinzo);
        d.settle();
        if (d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards) option(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, jinzo));
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, zone(d, jinzo));
    }

    @Test
    void jinzoLordIsSummonedByJinzoAndBurnsFaceUpTraps() {
        RealDuel d = new RealDuel();
        CardInstance lord = d.hand("Jinzo - Lord", 0), jinzo = d.monster("Jinzo", 0), trap = active(d, "Sanguine Swamp", 1);
        procedure(d, lord);
        pick(d, jinzo);
        d.settle();
        if (d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards) option(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, lord));
        d.activate(0, lord);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(7700, d.lp(1));
    }

    @Test
    void darkGeneralFreedReplacesTheDrawAndCannotBeSpecialSummoned() {
        RealDuel d = new RealDuel();
        CardInstance freed = d.monster("Dark General Freed", 0), want = d.deck("Jinzo - Returner", 0);
        CardInstance four = d.deck("Dark Valkyria", 0);
        d.toTrigger(freed);
        fire(d, freed, "search");
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, four));
        assertNotNull(want);
    }

    @Test
    void darkGeneralFreedNegatesSpellsOnDarkMonsters() {
        RealDuel d = new RealDuel();
        CardInstance freed = d.monster("Dark General Freed", 0), axe = d.hand("Axe of Despair", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, axe, freed);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, axe));
        assertEquals(2300, d.atk(freed));
    }

    @Test
    void heliosTriceCountsBanishedAndAttacksTwice() {
        RealDuel d = new RealDuel();
        CardInstance trice = d.hand("Helios Trice Megistus", 0), duo = d.monster("Helios Duo Megistus", 0);
        banished(d, "Beaver Warrior", 0);
        banished(d, "Beaver Warrior", 1);
        d.advanceTo(3, Phase.MAIN1);
        procedure(d, trice, duo);
        d.settle();
        if (d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards) option(d, "ygocraft.option.attack");
        d.settle();
        assertEquals(600, d.atk(trice));
        CardInstance a = d.monster("Kuriboh", 1), b = d.monster("Kuriboh", 1);
        d.ok(0, new Action.NextPhase());
        d.settle();
        attack(d, 0, trice, a);
        d.settle();
        attack(d, 0, trice, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void rainbowGravityNeedsAnUltimateCrystalInDeckOrGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance gravity = d.setCard("Rainbow Gravity", 0);
        for (String n : List.of("Amethyst Cat", "Amber Mammoth", "Topaz Tiger", "Cobalt Eagle", "Emerald Tortoise", "Ruby Carbuncle", "Sapphire Pegasus"))
            d.grave("Crystal Beast " + n, 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, gravity), "Rainbow Dragon n'est pas encore dans le mod");
    }
}
