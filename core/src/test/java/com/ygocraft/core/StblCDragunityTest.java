package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.StblCTest.*;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lot C : les « Dragunity ». */
class StblCDragunityTest {
    static CardInstance holderOf(RealDuel d, CardInstance equip) { return d.e.state().card(now(d, equip).equippedToUid()); }

    @Test
    void vajrayanaEquipsOnSynchroAndDoublesItsAtk() {
        RealDuel d = start(3);
        CardInstance phalanx = d.monster("Dragunity Phalanx", 0), dux = d.monster("Dragunity Dux", 0),
                low = d.grave("Dragunity Brandistock", 0), v = extra(d, "Dragunity Knight - Vajrayana", 0);
        procedure(d, 0, v, phalanx, dux);
        fire(d, v, low);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, low));
        d.activate(0, v);
        select(d, low);
        assertEquals(3800, d.atk(v));
        assertEquals(ZoneType.GRAVEYARD, zone(d, low));
        assertFalse(d.canUse(0, v));
        d.endTurn();
        assertEquals(1900, d.atk(v));
    }

    @Test
    void gaeDeargSearchesThenDiscards() {
        RealDuel d = start(1);
        CardInstance gae = d.monster("Dragunity Knight - Gae Dearg", 0), dux = d.deck("Dragunity Dux", 0);
        d.activate(0, gae);
        d.settle();
        assertEquals(0, d.handSize(0), "la seule carte Bête Ailée en main est défaussée");
        assertEquals(1, d.graveSize(0));
    }

    @Test
    void militumSummonsAStoredDragunity() {
        RealDuel d = start(1);
        CardInstance militum = d.monster("Dragunity Militum", 0), dux = d.monster("Dragunity Dux", 0),
                phalanx = equipped(d, "Dragunity Phalanx", dux);
        d.activate(0, militum, phalanx);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, phalanx));
    }

    @Test
    void primusPilusEquipsADragonFromTheDeck() {
        RealDuel d = start(3);
        CardInstance fodder = d.monster("Beaver Warrior", 0), dux = d.monster("Dragunity Dux", 0),
                pilus = d.hand("Dragunity Primus Pilus", 0), phalanx = d.deck("Dragunity Phalanx", 0);
        normal(d, 0, pilus, fodder);
        fire(d, pilus, dux);
        d.settle();
        CardInstance moved = d.e.state().allCards().stream().filter(c -> c.zone() == ZoneType.SPELL_TRAP_ZONE).findFirst().orElseThrow();
        assertEquals("Dragunity Phalanx", moved.data.name());
        assertEquals(dux.uid, moved.equippedToUid());
    }

    @Test
    void brandistockGivesTwoAttacks() {
        RealDuel d = start(3);
        CardInstance dux = d.monster("Dragunity Dux", 0);
        equipped(d, "Dragunity Brandistock", dux);
        attack(d, dux, null);
        d.settle();
        d.ok(0, new Action.DeclareAttack(dux.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(8000 - 2 * d.atk(dux), d.lp(1));
    }

    @Test
    void javelinMovesToAnEquipWhenDestroyed() {
        RealDuel d = start(2);
        CardInstance javelin = d.monster("Dragunity Javelin", 0), dux = d.monster("Dragunity Dux", 0),
                fissure = d.hand("Fissure", 1);
        d.activate(1, fissure);
        d.passThenPick(dux);
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, javelin), "équipée sans passer par le Cimetière");
        assertEquals(dux.uid, now(d, javelin).equippedToUid());
    }

    @Test
    void javelinMayDeclineAndGoToTheGraveyard() {
        RealDuel d = start(2);
        CardInstance javelin = d.monster("Dragunity Javelin", 0);
        d.monster("Dragunity Dux", 0);
        d.activate(1, d.hand("Fissure", 1));
        d.passAll();
        d.choose();
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, javelin));
    }

    @Test
    void tridentSendsAsManyExtraDeckCards() {
        RealDuel d = start(1);
        CardInstance trident = d.monster("Dragunity Knight - Trident", 0), junk = d.monster("Beaver Warrior", 0),
                a = extra(d, "Stardust Dragon", 1), b = extra(d, "Gaia Knight, the Force of Earth", 1);
        d.activate(0, trident);
        pick(d, junk);
        d.passAll();
        pick(d, a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, junk));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.EXTRA_DECK, zone(d, b));
        assertFalse(d.canUse(0, trident));
    }

    @Test
    void corsescaSearchesAfterAKill() {
        RealDuel d = start(3);
        CardInstance dux = d.monster("Dragunity Dux", 0), corsesca = equipped(d, "Dragunity Corsesca", dux),
                weak = d.monster("Kuriboh", 1), found = d.deck("Dragunity Legionnaire", 0);
        attack(d, dux, weak);
        fire(d, corsesca);
        d.settle();
        assertTrue(d.e.state().player(0).hand().stream().anyMatch(c -> c.data.name().equals("Dragunity Legionnaire")));
    }

    @Test
    void partisanSummonsABeastAndMakesItATuner() {
        RealDuel d = start(1);
        CardInstance partisan = d.hand("Dragunity Partisan", 0), dux = d.hand("Dragunity Dux", 0),
                knight = extra(d, "Black Rose Dragon", 0);
        normal(d, 0, partisan);
        fire(d, partisan);
        d.settle();
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, partisan));
        assertEquals(dux.uid, now(d, partisan).equippedToUid());
        d.monster("Dragunity Legionnaire", 0);
        assertTrue(d.e.synchroOptions(0).stream().anyMatch(o -> o.materialUids().contains(dux.uid)), "Dux est Syntoniseur");
    }

    @Test
    void pilumAttacksDirectlyForHalf() {
        RealDuel d = start(3);
        CardInstance dux = d.monster("Dragunity Dux", 0);
        equipped(d, "Dragunity Pilum", dux);
        d.monster("Summoned Skull", 1);
        int atk = d.atk(dux);
        attack(d, dux, null);
        d.settle();
        assertEquals(8000 - atk / 2, d.lp(1));
    }

    @Test
    void pilumDirectAttackOnAnEmptyFieldIsNotHalved() {
        RealDuel d = start(3);
        CardInstance dux = d.monster("Dragunity Dux", 0);
        equipped(d, "Dragunity Pilum", dux);
        int atk = d.atk(dux);
        attack(d, dux, null);
        d.settle();
        assertEquals(8000 - atk, d.lp(1));
    }

    @Test
    void angusticlaviiPiercesOnlyWithADragunityDragon() {
        RealDuel d = start(3);
        CardInstance a = d.monster("Dragunity Angusticlavii", 0), wall = d.monster("Beaver Warrior", 1, DEF);
        equipped(d, "Dragunity Phalanx", a);
        attack(d, a, wall);
        d.settle();
        assertEquals(8000 - (2100 - 1500), d.lp(1));
        RealDuel o = start(3);
        CardInstance b = o.monster("Dragunity Angusticlavii", 0), w = o.monster("Beaver Warrior", 1, DEF);
        attack(o, b, w);
        o.settle();
        assertEquals(8000, o.lp(1));
    }

    @Test
    void barchaEquipsSeveralDragonsAndGainsAtk() {
        RealDuel d = start(3);
        CardInstance darkspear = d.monster("Dragunity Darkspear", 0), pilus = d.monster("Dragunity Primus Pilus", 0),
                a = d.grave("Dragunity Phalanx", 0), b = d.grave("Dragunity Brandistock", 0), barcha = extra(d, "Dragunity Knight - Barcha", 0);
        procedure(d, 0, barcha, darkspear, pilus);
        fire(d, barcha, a, b);
        d.settle();
        assertEquals(2600, d.atk(barcha));
    }

    @Test
    void leyvatenComesFromTheGraveyardAndRevivesItsEquip() {
        RealDuel d = start(2);
        CardInstance ley = d.grave("Dragunity Arma Leyvaten", 1), dux = d.monster("Dragunity Dux", 1),
                phalanx = equipped(d, "Dragunity Phalanx", dux), red = d.grave("Red-Eyes Black Dragon", 1);
        d.advanceTo(2, Phase.MAIN1);
        procedure(d, 1, ley, dux);
        fire(d, ley, red);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ley));
        assertEquals(ZoneType.SPELL_TRAP_ZONE, zone(d, red));
        d.advanceTo(3, Phase.MAIN1);
        CardInstance fissure = d.hand("Raigeki", 0);
        d.activate(0, fissure);
        fire(d, ley, red);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, red));
    }

    @Test
    void mystletainnSendsADragunityAndReEquips() {
        RealDuel d = start(1);
        CardInstance myst = d.hand("Dragunity Arma Mystletainn", 0), dux = d.monster("Dragunity Dux", 0),
                low = d.grave("Dragunity Phalanx", 0);
        procedure(d, 0, myst, dux);
        fire(d, myst, low);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, dux));
        assertEquals(myst.uid, now(d, low).equippedToUid());
    }

    @Test
    void aklysSummonsThenDestroysWhenSentWhileEquipped() {
        RealDuel d = start(1);
        CardInstance aklys = d.hand("Dragunity Aklys", 0), dux = d.hand("Dragunity Dux", 0),
                foe = d.monster("Summoned Skull", 1), hole = d.hand("Mystical Space Typhoon", 0);
        normal(d, 0, aklys);
        fire(d, aklys);
        d.settle();
        assertEquals(dux.uid, now(d, aklys).equippedToUid());
        d.activate(0, hole, aklys);
        fire(d, aklys, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void ravineDoesOneOfItsTwoEffectsOncePerTurn() {
        RealDuel d = start(1);
        CardInstance ravine = d.hand("Dragon Ravine", 0), junk = d.hand("Beaver Warrior", 0), dux = d.deck("Dragunity Dux", 0),
                eyes = d.deck("Red-Eyes Black Dragon", 0);
        d.activate(0, ravine);
        d.settle();
        d.activate(0, ravine, "ravine#add");
        select(d, junk);
        assertEquals(ZoneType.GRAVEYARD, zone(d, junk));
        assertEquals(1, d.handSize(0));
        assertFalse(d.canUse(0, ravine), "l'autre effet aussi est pris");
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, ravine, "ravine#send");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, eyes));
    }

    @Test
    void masteryBoostsAndEquipsFromTheHand() {
        RealDuel d = start(1);
        CardInstance mastery = d.hand("Dragon Mastery", 0), beaver = d.monster("Beaver Warrior", 0),
                phalanx = d.hand("Dragunity Phalanx", 0);
        d.activate(0, mastery);
        d.settle();
        assertEquals(1200, d.atk(beaver));
        d.activate(0, mastery, beaver);
        d.settle();
        assertEquals(beaver.uid, now(d, phalanx).equippedToUid());
        assertEquals(1700, d.atk(beaver));
    }
}
