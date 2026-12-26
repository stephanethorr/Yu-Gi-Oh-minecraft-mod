package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.AbyrBTest.start;
import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** CBLZ lot B (+ DT07b) : un test de comportement au moins par carte. */
class CblzBTest {

    @Test void brushfireChampPuisUneSeuleFoisParTour() {
        RealDuel d = start();
        d.monster("Brushfire Knight", 0);
        CardInstance turtle = d.monster("Little Chimera", 0);
        d.deck("UFO Turtle", 0);
        d.deck("UFO Turtle", 0);
        d.toBattle(3);
        d.monster("Summoned Skull", 1);
        d.ok(0, new Action.DeclareAttack(turtle.uid, d.onField(1, "Summoned Skull").uid));
        d.settle();
        assertEquals(1, d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("UFO Turtle")).size());
    }

    @Test void brushfireDetruit() {
        RealDuel d = start();
        CardInstance knight = d.monster("Brushfire Knight", 0);
        d.deck("UFO Turtle", 0);
        d.monster("Summoned Skull", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(knight.uid, d.onField(1, "Summoned Skull").uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, knight));
        assertEquals(1, d.where(0, ZoneType.GRAVEYARD, c -> c.data.name().equals("UFO Turtle")).size());
    }

    @Test void doubleRetourApresDestruction() {
        RealDuel d = start();
        CardInstance card = d.setCard("Xyz Double Back", 0);
        CardInstance utopia = extra(d, "Number 39: Utopia", 0);
        d.e.state().moveCard(utopia, ZoneType.MONSTER_ZONE, 0, 2);
        utopia.setPosition(BattlePosition.FACE_UP_ATTACK);
        utopia.markProperlySummoned();
        CardInstance weak = d.grave("Kuriboh", 0);
        CardInstance strong = d.grave("Blue-Eyes White Dragon", 0);
        CardInstance foe = d.monster("Dark Magician", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(utopia.uid, foe.uid));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, utopia));
        d.ok(0, new Action.NextPhase());
        d.settle();
        var offer = d.offer(0, card).orElseThrow();
        assertFalse(offer.targetCandidates().contains(strong.uid), "ATK trop haute");
        d.activate(0, card, utopia, weak);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, utopia));
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, weak));
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, utopia));
        assertEquals(ZoneType.GRAVEYARD, zone(d, weak));
    }

    @Test void magicienneFaineanteAnnule() {
        RealDuel d = start();
        CardInstance slacker = extra(d, "Slacker Magician", 0);
        CardInstance a = d.monster("Kuriboh", 0), b = d.monster("Kuriboh", 0);
        d.ok(0, new Action.ProcedureSummon(slacker.uid, List.of(a.uid, b.uid), Action.ANY_ZONE));
        d.settle();
        CardInstance rush = d.setCard("Rush Recklessly", 1);
        d.ok(0, new Action.NextPhase());
        for (int i = 0; i < 5 && !(d.decision() instanceof PendingDecision.RespondWindow w && w.player() == 1); i++) d.settleOneForTest();
        d.activate(1, rush, now(d, slacker));
        d.windowFor(0);
        d.activate(0, slacker);
        d.choose(a);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, rush));
        assertEquals(200, d.atk(slacker), "activation annulée");
    }

    @Test void magicienneSurvitUneFoisAuCombat() {
        RealDuel d = start();
        CardInstance slacker = d.monster("Slacker Magician", 0, BattlePosition.FACE_UP_ATTACK);
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(slacker.uid, foe.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, slacker));
    }

    @Test void maitreRecyclageBoost() {
        RealDuel d = start();
        CardInstance boost = d.hand("Quick Booster", 0);
        assertFalse(d.canUse(0, boost));
        d.grave("Quick Booster", 0);
        assertFalse(d.canUse(0, boost), "elle-même exclue");
        CardInstance rush = d.grave("Rush Recklessly", 0);
        d.activate(0, boost, rush);
        d.settle();
        assertEquals(1, d.where(0, ZoneType.DECK, c -> c.data.name().equals("Rush Recklessly")).size());
    }

    @Test void boostRapideDetruitCherche() {
        RealDuel d = start();
        CardInstance boost = d.setCard("Quick Booster", 0);
        d.deck("Rush Recklessly", 0);
        d.endTurn();
        d.ok(1, new Action.NextPhase());
        d.ok(1, new Action.NextPhase());
        CardInstance mst = d.hand("Mystical Space Typhoon", 1);
        d.settle();
        d.activate(1, mst, boost);
        for (int i = 0; i < 8 && !(d.decision() instanceof PendingDecision.PlaceTrigger); i++) d.settleOneForTest();
        fire(d, boost);
        d.settle();
        assertEquals(1, d.where(0, ZoneType.HAND, c -> c.data.name().equals("Rush Recklessly")).size());
    }

    @Test void epeisteCramoisiInterditNiveau5() {
        RealDuel d = start();
        CardInstance blader = d.monster("Crimson Blader", 0);
        CardInstance foe = d.monster("Kuriboh", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(blader.uid, foe.uid));
        d.settle();
        CardInstance high = d.hand("Summoned Skull", 1);
        CardInstance low = d.hand("Kuriboh", 1);
        CardInstance t1 = d.hand("Beaver Warrior", 1), t2 = d.hand("Beaver Warrior", 1);
        d.endTurn();
        d.monster("Beaver Warrior", 1);
        assertFalse(tryNormal(d, 1, high), "Niveau 6 interdit");
        normal(d, 1, low);
        d.settle();
        assertNotNull(t1);
        assertNotNull(t2);
    }

    @Test void epeisteNiveau5PoseEtTourSuivant() {
        RealDuel d = start();
        CardInstance blader = d.monster("Crimson Blader", 0);
        CardInstance foe = d.monster("Kuriboh", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(blader.uid, foe.uid));
        d.settle();
        CardInstance high = d.hand("Summoned Skull", 1);
        d.advanceTo(6, Phase.MAIN1);
        CardInstance t = d.monster("Beaver Warrior", 1);
        normal(d, 1, high, t);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, high), "l'interdiction ne dure qu'un tour");
    }

    @Test void bouclierAPics() {
        RealDuel d = start();
        CardInstance wall = d.monster("Kuriboh", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance spikes = d.setCard("Spikeshield with Chain", 0);
        d.activate(0, spikes, wall);
        d.settle();
        assertEquals(800, d.atk(wall));
        assertEquals(200, d.e.effectiveDef(now(d, wall)), "DEF hors calcul des dommages");
        CardInstance foe = d.monster("Mystical Elf", 1);
        d.endTurn();
        d.ok(1, new Action.NextPhase());
        d.ok(1, new Action.DeclareAttack(foe.uid, wall.uid));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, wall), "DEF 200 + ATK 800 = 1000 > 800");
    }

    @Test void espritARessorts() {
        RealDuel d = start();
        CardInstance spirit = d.hand("Gearspring Spirit", 0);
        assertFalse(tryNormal(d, 0, spirit));
        assertFalse(tryProcedure(d, 0, spirit), "aucun Machine au Cimetière");
        d.grave("Cyber Dragon", 0);
        CardInstance elf = d.grave("Mystical Elf", 0);
        assertFalse(tryProcedure(d, 0, spirit), "un non-Machine");
        d.e.state().moveCard(elf, ZoneType.BANISHED, 0, -1);
        procedure(d, 0, spirit);
        d.settle();
        CardInstance foe = d.monster("Summoned Skull", 1);
        d.activate(0, spirit, foe);
        d.settle();
        assertEquals(0, d.atk(foe));
        d.endTurn();
        assertEquals(2500, d.atk(foe));
    }

    @Test void appelDeFer() {
        RealDuel d = start();
        CardInstance call = d.hand("Iron Call", 0);
        CardInstance small = d.grave("Cannon Soldier", 0);
        assertFalse(d.canUse(0, call), "aucun monstre Machine");
        d.monster("Cyber Dragon", 0);
        d.activate(0, call, small);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, small));
        assertFalse(d.canUse(0, now(d, small)), "effets annulés");
        d.endTurn();
        assertEquals(ZoneType.GRAVEYARD, zone(d, small));
    }
}
