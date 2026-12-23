package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static com.ygocraft.core.LodtKit.*;
import static com.ygocraft.core.PgdBatchDTest.fire;
import static org.junit.jupiter.api.Assertions.*;

/** LODT, lot B : Lightsworn. */
class LodtBatchBTest {

    private static final String YES = "ygocraft.option.yes";

    @Test
    void jainGains300OnlyWhileAttackingAndMillsAtTheEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance jain = d.monster("Jain, Lightsworn Paladin", 0), foe = d.monster("Summoned Skull", 1);
        assertEquals(1800, d.atk(jain));
        toEnd(d, 1);
        assertEquals(2, d.graveSize(0));
        d.toBattle(3);
        attack(d, 0, jain, foe);
        d.settle();
        assertEquals(8000 - 400, d.lp(0));
    }

    @Test
    void lylaDestroysASpellAndRestsInDefense() {
        RealDuel d = new RealDuel();
        CardInstance lyla = d.monster("Lyla, Lightsworn Sorceress", 0), trap = d.setCard("Trap Hole", 1);
        d.activate(0, lyla, trap);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(BattlePosition.FACE_UP_DEFENSE, position(d, lyla));
        toEnd(d, 1);
        assertEquals(3, d.graveSize(0));
    }

    @Test
    void garothDrawsForEachLightswornMilledByAnotherLightsworn() {
        RealDuel d = new RealDuel();
        d.monster("Garoth, Lightsworn Warrior", 0);
        d.monster("Jain, Lightsworn Paladin", 0);
        top(d, "Wulf, Lightsworn Beast", 0);
        top(d, "Honest", 0);
        top(d, "Aurkus, Lightsworn Druid", 0);
        top(d, "Ehren, Lightsworn Monk", 0);
        // Jain envoie Ehren et Aurkus ; Garoth en envoie 2 de plus (Honest, Wulf qui revient) : 1 Lightsworn = 1 carte.
        int hand = d.handSize(0);
        toEnd(d, 1);
        d.settle();
        assertEquals(hand + 1, d.handSize(0));
        assertNotNull(d.onField(0, "Wulf, Lightsworn Beast"));
    }

    @Test
    void luminaRevivesALightsworn() {
        RealDuel d = new RealDuel();
        CardInstance lumina = d.monster("Lumina, Lightsworn Summoner", 0), jain = d.grave("Jain, Lightsworn Paladin", 0);
        CardInstance card = d.hand("Beaver Warrior", 0);
        d.ok(0, new Action.Activate(lumina.uid, "lumina", java.util.List.of()));
        pick(d, card);
        pick(d, jain);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, jain));
    }

    @Test
    void rykoDestroysACardAndMills() {
        RealDuel d = new RealDuel();
        CardInstance ryko = d.monster("Ryko, Lightsworn Hunter", 0, BattlePosition.FACE_DOWN_DEFENSE), foe = d.monster("Summoned Skull", 1);
        d.ok(0, new Action.FlipSummon(ryko.uid));
        option(d, YES);
        pick(d, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(3, d.graveSize(0));
    }

    @Test
    void wulfIsSummonedWhenMilledAndCannotBeNormalSummoned() {
        RealDuel d = new RealDuel();
        CardInstance wulf = d.hand("Wulf, Lightsworn Beast", 0);
        assertFalse(trySummon(d, 0, wulf, d.monster("Beaver Warrior", 0)));
        d.monster("Jain, Lightsworn Paladin", 0);
        CardInstance milled = top(d, "Wulf, Lightsworn Beast", 0);
        toEnd(d, 1);
        d.settle();
        assertNotNull(d.onField(0, "Wulf, Lightsworn Beast"));
    }

    @Test
    void celestiaTributingALightswornDestroysTwoCards() {
        RealDuel d = new RealDuel();
        CardInstance jain = d.monster("Jain, Lightsworn Paladin", 0), a = d.monster("Summoned Skull", 1), b = d.setCard("Trap Hole", 1);
        CardInstance celestia = d.hand("Celestia, Lightsworn Angel", 0);
        summon(d, celestia, jain);
        fire(d, celestia, "celestia");
        pick(d, a, b);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void gragonithCountsDifferentNamesAndPierces() {
        RealDuel d = new RealDuel();
        CardInstance g = d.monster("Gragonith, Lightsworn Dragon", 0);
        d.grave("Jain, Lightsworn Paladin", 0);
        d.grave("Jain, Lightsworn Paladin", 0);
        d.grave("Honest", 0);
        d.grave("Wulf, Lightsworn Beast", 0);
        assertEquals(2600, d.atk(g));       // Jain et Wulf (Honest n'est pas « Lightsworn »)
        CardInstance foe = d.monster("Beaver Warrior", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        attack(d, 0, g, foe);
        d.settle();
        assertTrue(d.lp(1) < 8000);
    }

    @Test
    void judgmentDragonNeedsFourNamesAndWipesTheField() {
        RealDuel d = new RealDuel();
        CardInstance jd = d.hand("Judgment Dragon", 0), foe = d.monster("Summoned Skull", 1);
        for (String n : java.util.List.of("Jain, Lightsworn Paladin", "Lyla, Lightsworn Sorceress", "Wulf, Lightsworn Beast", "Aurkus, Lightsworn Druid"))
            d.grave(n, 0);
        procedure(d, jd);
        d.settle();
        if (d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards) option(d, "ygocraft.option.attack");
        d.settle();
        d.activate(0, jd);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(7000, d.lp(0));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, jd));
    }

    @Test
    void aurkusProtectsLightswornsFromTargeting() {
        RealDuel d = new RealDuel();
        d.monster("Aurkus, Lightsworn Druid", 0);
        CardInstance jain = d.monster("Jain, Lightsworn Paladin", 0), axe = d.hand("Axe of Despair", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertFalse(d.offer(1, axe).map(a -> a.targetCandidates().contains(jain.uid)).orElse(false));
    }

    @Test
    void ehrenShufflesADefenderBeforeDamage() {
        RealDuel d = new RealDuel();
        CardInstance ehren = d.monster("Ehren, Lightsworn Monk", 0), foe = d.monster("Summoned Skull", 1, BattlePosition.FACE_UP_DEFENSE);
        d.toBattle(3);
        int deck = d.e.state().player(1).deck().size();
        attack(d, 0, ehren, foe);
        d.settle();
        assertEquals(deck + 1, d.e.state().player(1).deck().size());
        assertEquals(8000, d.lp(0));
    }

    @Test
    void honestReturnsItselfOrBoostsALightMonster() {
        RealDuel d = new RealDuel();
        CardInstance field = d.monster("Honest", 0);
        d.activate(0, field);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, field));
        CardInstance jain = d.monster("Jain, Lightsworn Paladin", 0), foe = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        attack(d, 0, jain, foe);
        d.untilOffered(0, field);
        d.activate(0, field);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
    }

    @Test
    void solarRechargeDrawsTwoAndMillsTwo() {
        RealDuel d = new RealDuel();
        CardInstance solar = d.hand("Solar Recharge", 0), jain = d.hand("Jain, Lightsworn Paladin", 0);
        int hand = d.handSize(0);
        d.activate(0, solar);
        pick(d, jain);
        d.settle();
        assertEquals(hand, d.handSize(0));
        assertEquals(4, d.graveSize(0));
    }

    @Test
    void realmOfLightCountsMillsBoostsAndAbsorbsDestruction() {
        RealDuel d = new RealDuel();
        CardInstance realm = field(d, "Realm of Light", 0), jain = d.monster("Jain, Lightsworn Paladin", 0);
        toEnd(d, 1);
        assertEquals(1900, d.atk(jain));
        d.advanceTo(3, Phase.END);
        d.settle();
        assertEquals(2000, d.atk(jain));
        CardInstance mst = d.hand("Mystical Space Typhoon", 0);
        d.advanceTo(5, Phase.MAIN1);
        d.activate(0, mst, realm);
        d.settle();
        assertEquals(ZoneType.FIELD_ZONE, zone(d, realm), "2 compteurs retirés à la place");
        assertEquals(1800, d.atk(jain));
    }

    @Test
    void lightSpiralBanishesTheirTopCard() {
        RealDuel d = new RealDuel();
        active(d, "Light Spiral", 0);
        d.monster("Jain, Lightsworn Paladin", 0);
        toEnd(d, 1);
        assertEquals(1, d.e.state().player(1).banished().size());
    }

    @Test
    void gloriousIllusionRevivesAndTheyLeaveTogether() {
        RealDuel d = new RealDuel();
        CardInstance illusion = d.setCard("Glorious Illusion", 0), jain = d.grave("Jain, Lightsworn Paladin", 0);
        CardInstance mst = d.hand("Mystical Space Typhoon", 1);
        d.activate(0, illusion, jain);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, jain));
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, mst, illusion);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, jain));
    }

    @Test
    void vanquishingLightNegatesASummon() {
        RealDuel d = new RealDuel();
        CardInstance light = d.setCard("Vanquishing Light", 0), jain = d.monster("Jain, Lightsworn Paladin", 0);
        CardInstance skull = d.hand("Beaver Warrior", 1);
        d.advanceTo(2, Phase.MAIN1);
        assertTrue(trySummon(d, 1, skull));
        d.activate(0, light);
        pick(d, jain);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
        assertEquals(ZoneType.GRAVEYARD, zone(d, jain));
    }
}
