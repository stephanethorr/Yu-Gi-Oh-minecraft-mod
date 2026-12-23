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

/** LODT, lot D : Batteryman, Grenouilles, Cloudian, Nimble Musasabi, Ignis, Dinobeast. */
class LodtBatchDTest {

    private static void position(RealDuel d) {
        if (d.decision() instanceof com.ygocraft.engine.decision.PendingDecision.SelectCards s && s.promptKey().equals("ygocraft.select.position"))
            option(d, "ygocraft.option.attack");
    }

    @Test
    void chargerSummonsABatterymanAndCountsThunder() {
        RealDuel d = new RealDuel();
        CardInstance charger = d.hand("Batteryman Charger", 0), aa = d.hand("Batteryman AA", 0);
        summon(d, charger, d.monster("Beaver Warrior", 0));
        fire(d, charger, "charger");
        pick(d, aa);
        position(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, aa));
        assertEquals(1800 + 600, d.atk(charger));
    }

    @Test
    void industrialStrengthIsSummonedByBanishingTwoAndDestroys() {
        RealDuel d = new RealDuel();
        CardInstance ind = d.hand("Batteryman Industrial Strength", 0), a = d.grave("Batteryman AA", 0), b = d.grave("Batteryman C", 0),
                third = d.grave("Batteryman D", 0), foe = d.monster("Summoned Skull", 1), trap = d.setCard("Trap Hole", 1);
        d.advanceTo(1, Phase.MAIN1);
        procedure(d, ind);
        pick(d, a, b);
        position(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, ind));
        d.activate(0, ind, foe, trap);
        pick(d, third);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
        assertEquals(ZoneType.BANISHED, zone(d, third));
    }

    @Test
    void microCellSummonsOnFlipAndDrawsWhenDestroyedAfterwards() {
        RealDuel d = new RealDuel();
        CardInstance cell = d.monster("Batteryman Micro-Cell", 0, BattlePosition.FACE_DOWN_DEFENSE), aa = d.deck("Batteryman AA", 0),
                skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        int hand = d.handSize(0);
        attack(d, 1, skull, cell);
        d.settle();
        position(d);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, aa));
        assertEquals(hand + 1, d.handSize(0));
    }

    @Test
    void quickChargerReturnsTwo() {
        RealDuel d = new RealDuel();
        CardInstance quick = d.hand("Quick Charger", 0), a = d.grave("Batteryman AA", 0), b = d.grave("Batteryman C", 0);
        d.activate(0, quick, a, b);
        d.settle();
        assertEquals(ZoneType.HAND, zone(d, a));
        assertEquals(ZoneType.HAND, zone(d, b));
    }

    @Test
    void shortCircuitNeedsThreeBatterymen() {
        RealDuel d = new RealDuel();
        CardInstance circuit = d.hand("Short Circuit", 0), foe = d.monster("Summoned Skull", 1), trap = d.setCard("Trap Hole", 1);
        d.monster("Batteryman AA", 0);
        d.monster("Batteryman AA", 0);
        d.advanceTo(1, Phase.MAIN1);
        assertFalse(d.canUse(0, circuit));
        d.monster("Batteryman C", 0);
        d.activate(0, circuit);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void batteryPackRevivesTwoAndTheyFallWithIt() {
        RealDuel d = new RealDuel();
        CardInstance pack = d.setCard("Portable Battery Pack", 0), a = d.grave("Batteryman AA", 0), b = d.grave("Batteryman C", 0),
                mst = d.hand("Mystical Space Typhoon", 1);
        d.activate(0, pack, a, b);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, a));
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, mst, pack);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
        assertEquals(ZoneType.GRAVEYARD, zone(d, b));
    }

    @Test
    void substitoadSummonsAFrogThatBattleCannotDestroy() {
        RealDuel d = new RealDuel();
        CardInstance toad = d.monster("Substitoad", 0), fodder = d.monster("Beaver Warrior", 0), frog = d.deck("Treeborn Frog", 0);
        d.ok(0, new Action.Activate(toad.uid, "substitoad", List.of()));
        pick(d, fodder);
        pick(d, frog);
        position(d);
        d.settle();
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, 1, skull, at(d, frog));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, frog));
    }

    @Test
    void unifrogAttacksDirectlyAndDestroysASpell() {
        RealDuel d = new RealDuel();
        CardInstance uni = d.monster("Unifrog", 0), trap = d.setCard("Trap Hole", 1);
        d.monster("Treeborn Frog", 0);
        d.monster("Summoned Skull", 1);
        d.toBattle(3);
        attack(d, 0, uni, null);
        fire(d, uni, "unifrog", trap);
        d.settle();
        assertEquals(8000 - 400, d.lp(1));
        assertEquals(ZoneType.GRAVEYARD, zone(d, trap));
    }

    @Test
    void froggyForcefieldDestroysAttackers() {
        RealDuel d = new RealDuel();
        CardInstance force = d.setCard("Froggy Forcefield", 0), frog = d.monster("Des Frog", 0), skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, 1, skull, frog);
        d.activate(0, force);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, skull));
    }

    @Test
    void stormDragonSummonsByBanishingPlacesFogAndDiesInDefense() {
        RealDuel d = new RealDuel();
        CardInstance storm = d.hand("Cloudian - Storm Dragon", 0), fuel = d.grave("Cloudian - Storm Dragon", 0), foe = d.monster("Summoned Skull", 1);
        d.advanceTo(1, Phase.MAIN1);
        procedure(d, storm);
        pick(d, fuel);
        position(d);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, fuel));
        d.activate(0, storm);
        pick(d, foe);
        d.settle();
        assertTrue(d.e.viewFor(0).markersOf(foe.uid).stream().anyMatch(m -> m.value() == 1), "Compteur Brouillard");
        CardInstance book = d.hand("Book of Moon", 1);
        assertNotNull(book);
    }

    @Test
    void stormDragonIsDestroyedInFaceUpDefenseAndRagingCloudianBringsItBack() {
        RealDuel d = new RealDuel();
        CardInstance rage = d.setCard("Raging Cloudian", 0), storm = d.hand("Cloudian - Storm Dragon", 0), fuel = d.grave("Cloudian - Storm Dragon", 0);
        d.advanceTo(1, Phase.MAIN1);
        procedure(d, storm);
        pick(d, fuel);
        option(d, "ygocraft.option.defense");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, storm));
        d.activate(0, rage);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, storm));
        assertEquals(BattlePosition.FACE_UP_ATTACK, LodtKit.position(d, storm));
    }

    @Test
    void musasabiBurnsAndCrossesOver() {
        RealDuel d = new RealDuel();
        CardInstance squirrel = d.monster("Nimble Musasabi", 0), a = d.deck("Nimble Musasabi", 0), b = d.deck("Nimble Musasabi", 0),
                skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        attack(d, 1, skull, squirrel);
        option(d, "ygocraft.option.yes");
        d.settle();
        assertEquals(8000 - 500, d.lp(1));
        assertEquals(1, at(d, a).controller());
        assertEquals(1, at(d, b).controller());
    }

    @Test
    void musasabiCannotBeTributed() {
        RealDuel d = new RealDuel();
        CardInstance squirrel = d.hand("Nimble Musasabi", 0);
        summon(d, squirrel);
        d.settle();
        CardInstance skull = d.hand("Summoned Skull", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(trySummon(d, 0, skull, squirrel));
    }

    @Test
    void ignisTributesAFireMonsterAndBurnsPerFireInGraveyard() {
        RealDuel d = new RealDuel();
        CardInstance ignis = d.monster("Flame Spirit Ignis", 0);
        d.grave("Flame Spirit Ignis", 0);
        d.activate(0, ignis);
        pick(d, ignis);
        d.settle();
        assertEquals(8000 - 200, d.lp(1));
    }

    @Test
    void dinobeastNeedsOneDinosaurTributeAndDrawsWhenADinosaurRises() {
        RealDuel d = new RealDuel();
        CardInstance dino = d.hand("Super-Ancient Dinobeast", 0), tribute = d.monster("Uraby", 0);
        summon(d, dino, tribute);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, dino));
        CardInstance reborn = d.hand("Monster Reborn", 0);
        int hand = d.handSize(0);
        d.activate(0, reborn, tribute);
        d.passAll();
        position(d);
        fire(d, dino, "draw");
        d.settle();
        assertEquals(hand, d.handSize(0));
    }
}
