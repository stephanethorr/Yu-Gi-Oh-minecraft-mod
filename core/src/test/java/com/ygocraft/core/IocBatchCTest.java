package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** IOC, 24h-3 — déclencheurs de LP / dégâts / Cimetière, ATK qui dépend d'un compte, Invocations depuis le Cimetière/la main. */
class IocBatchCTest {

    private static void darkHole(RealDuel d) {
        d.activate(0, d.hand("Dark Hole", 0));
        d.settle();
    }

    @Test
    void granadoraGainsWhenSummonedAndHurtsWhenDestroyed() {
        RealDuel d = new RealDuel();
        CardInstance g = d.hand("Granadora", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.ok(0, new Action.NormalSummon(g.uid, List.of()));
        d.settle();
        assertEquals(9000, d.lp(0));
        darkHole(d);
        assertEquals(ZoneType.GRAVEYARD, g.zone());
        assertEquals(9000 - 2000, d.lp(0));
    }

    @Test
    void algaeAndLadybugChangeLifePointsWhenSentToTheGraveyard() {
        RealDuel d = new RealDuel();
        d.monster("Burning Algae", 0);
        d.monster("Skull-Mark Ladybug", 0);
        d.advanceTo(1, Phase.MAIN1);
        darkHole(d);
        assertEquals(9000, d.lp(0), "Ladybug : +1000 pour son propriétaire");
        assertEquals(9000, d.lp(1), "Algae : +1000 pour l'adversaire");
    }

    @Test
    void bowganianBurnsAtEveryOwnStandby() {
        RealDuel d = new RealDuel();
        d.monster("Bowganian", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(8000 - 600, d.lp(1));
    }

    @Test
    void guardianAngelJoanGainsTheOriginalAtkOfItsVictim() {
        RealDuel d = new RealDuel();
        CardInstance joan = d.monster("Guardian Angel Joan", 0);
        CardInstance foe = d.monster("Beaver Warrior", 1);                       // 1200 d'ATK
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(joan.uid, foe.uid));
        d.settle();
        assertEquals(8000 + 1200, d.lp(0));
    }

    @Test
    void sasukeSamuraiNumberThreeRefillsTheOpponentsHandToSeven() {
        RealDuel d = new RealDuel();
        CardInstance s = d.monster("Sasuke Samurai #3", 0);
        d.advanceTo(3, Phase.MAIN1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(s.uid, Action.DeclareAttack.DIRECT));
        d.settle();
        assertEquals(7, d.e.state().player(1).hand().size());
    }

    @Test
    void necromancerAndGrenMajuCountCards() {
        RealDuel d = new RealDuel();
        CardInstance necro = d.monster("Chaos Necromancer", 0), gren = d.monster("Gren Maju Da Eiza", 0);
        d.grave("Man Eater", 0);
        d.grave("Firegrass", 0);
        d.grave("Dark Hole", 0);
        CardInstance b1 = d.grave("Basic Insect", 0), b2 = d.grave("Petit Moth", 0), b3 = d.grave("Killer Needle", 0);
        for (CardInstance c : List.of(b1, b2, b3)) d.e.state().moveCard(c, ZoneType.BANISHED, 0, -1);
        assertEquals(2 * 300, d.e.effectiveAtk(necro), "2 monstres au Cimetière");
        assertEquals(3 * 400, d.e.effectiveAtk(gren));
        assertEquals(3 * 400, d.e.effectiveDef(gren));
    }

    @Test
    void lordPoisonRevivesAPlantWhenDestroyedInBattle() {
        RealDuel d = new RealDuel();
        CardInstance poison = d.monster("Lord Poison", 0);                       // 1500/1000
        CardInstance plant = d.grave("Man Eater", 0);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.toBattle(2);
        d.ok(1, new Action.DeclareAttack(foe.uid, poison.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, poison.zone());
        assertEquals(ZoneType.MONSTER_ZONE, plant.zone());
    }

    @Test
    void pinchHopperAndTheThingInTheCraterSummonFromTheHand() {
        RealDuel d = new RealDuel();
        CardInstance hopper = d.monster("Pinch Hopper", 0), crater = d.monster("The Thing in the Crater", 0);
        CardInstance insect = d.hand("Basic Insect", 0), pyro = d.hand("Hinotama Soul", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.hand("Dark Hole", 0));
        PgdBatchDTest.fire(d, hopper, "hopper");
        PgdBatchDTest.fire(d, crater, "crater");
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, hopper.zone());
        assertEquals(ZoneType.MONSTER_ZONE, insect.zone());
        assertEquals(ZoneType.MONSTER_ZONE, pyro.zone());
    }
}
