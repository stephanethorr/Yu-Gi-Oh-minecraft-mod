package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** STBL lot G : cartes STBL / DP10 / YMP1 autour de l'Invocation Synchro. */
class StblGSynchroTest {
    @Test
    void necroLinkerRevivesATunerThatCannotBeMaterialThisTurn() {
        RealDuel d = turn(1);
        CardInstance linker = d.monster("Necro Linker", 0), t = d.grave("Junk Synchron", 0);
        d.monster("Sabersaurus", 0);
        CardInstance s = extra(d, "Black Rose Dragon", 0);
        d.activate(0, linker, t);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, t));
        assertEquals(ZoneType.GRAVEYARD, zone(d, linker));
        assertTrue(d.e.synchroOptions(0).isEmpty(), "pas Matériel ce tour");
        d.endTurn();
        d.endTurn();
        assertFalse(d.e.synchroOptions(0).isEmpty());
    }

    @Test
    void synchroSoldierBanishesUntilNextStandby() {
        RealDuel d = turn(1);
        CardInstance soldier = d.monster("Synchro Soldier", 0), s = d.monster("Stardust Dragon", 0);
        d.activate(0, soldier, s);
        d.settle();
        assertEquals(ZoneType.BANISHED, zone(d, s));
        assertEquals(7400, d.lp(1));
        assertFalse(d.canUse(0, soldier));
        d.endTurn();
        assertEquals(ZoneType.BANISHED, zone(d, s));
        d.endTurn();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, s));
    }

    @Test
    void formulaSynchronDrawsThenSynchrosOnOpponentsMainPhase() {
        RealDuel d = turn(1);
        CardInstance t = d.monster("Junk Synchron", 0), n = d.monster("Kuriboh", 0);
        CardInstance formula = extra(d, "Formula Synchron", 0);
        assertTrue(d.e.synchroOptions(0).stream().noneMatch(o -> o.extraUid() == formula.uid), "3 + 1 = 4, pas 2");
    }

    @Test
    void formulaSynchronQuickSynchro() {
        RealDuel d = turn(2);
        CardInstance formula = d.monster("Formula Synchron", 0), big = d.monster("Summoned Skull", 0);
        CardInstance goyo = extra(d, "Stardust Dragon", 0);
        d.activate(1, d.hand("Pot of Greed", 1));
        d.activate(0, formula);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, goyo));
        assertEquals(ZoneType.GRAVEYARD, zone(d, formula));
    }

    @Test
    void formulaSynchronDrawsOnSynchroSummon() {
        RealDuel d = turn(1);
        CardInstance t = d.monster("Effect Veiler", 0), n = d.monster("Kuriboh", 0), formula = extra(d, "Formula Synchron", 0);
        emptyHand(d, 0);
        d.monster("Sabersaurus", 1);
        SynchroTest.synchro(d, formula, t, n);
        for (int i = 0; i < 10 && !(d.decision() instanceof PendingDecision.PlaceTrigger p && p.trigger().uid() == formula.uid); i++)
            d.settleOneForTest();
        fire(d, formula);
        d.settle();
        assertEquals(1, d.handSize(0));
    }

    @Test
    void tuningSearchesThenMills() {
        RealDuel d = turn(1);
        CardInstance t = d.deck("Junk Synchron", 0);
        int grave = d.graveSize(0);
        d.activateAndPick(0, d.hand("Tuning", 0), t);
        assertEquals(ZoneType.HAND, zone(d, t));
        assertEquals(grave + 2, d.graveSize(0), "Tuning + la carte du dessus");
    }

    @Test
    void briSynchronBoostsAndNegatesTheSynchroThisTurn() {
        RealDuel d = turn(1);
        CardInstance t = d.monster("Legendary Six Samurai - Shinai", 0), bri = d.monster("Bri Synchron", 0), s = extra(d, "Black Rose Dragon", 0);
        SynchroTest.synchro(d, s, t, bri);
        d.settle();
        assertEquals(2400 + 600, d.atk(s));
        assertTrue(d.e.state().allCards().stream().anyMatch(c -> c.zone() == ZoneType.MONSTER_ZONE), "Black Rose annulée : terrain intact");
        d.endTurn();
        assertEquals(2400, d.atk(s));
    }

    @Test
    void attackGainerShrinksAMonsterWhenUsed() {
        RealDuel d = turn(1);
        CardInstance t = d.monster("Attack Gainer", 0), n = d.monster("Kuriboh", 0), formula = extra(d, "Formula Synchron", 0);
        CardInstance foe = d.monster("Sabersaurus", 1);
        SynchroTest.synchro(d, formula, t, n);
        d.settle();
        assertEquals(900, d.atk(foe));
        d.endTurn();
        assertEquals(1900, d.atk(foe));
    }

    @Test
    void synchroGiftMovesTheAtk() {
        RealDuel d = turn(1);
        CardInstance s = d.monster("Stardust Dragon", 0), other = d.monster("Sabersaurus", 0);
        CardInstance card = d.hand("Synchro Gift", 0);
        d.activate(0, card, s, other);
        d.settle();
        assertEquals(0, d.atk(s));
        assertEquals(1900 + 2500, d.atk(other));
        d.endTurn();
        assertEquals(2500, d.atk(s));
    }

    @Test
    void synchroMaterialBorrowsAnOpponentMonster() {
        RealDuel d = turn(3);
        CardInstance t = d.monster("Junk Synchron", 0), foe = d.monster("Sabersaurus", 1), s = extra(d, "Black Rose Dragon", 0);
        CardInstance card = d.setCard("Synchro Material", 0);
        assertTrue(d.e.synchroOptions(0).isEmpty());
        d.activate(0, card, foe);
        d.settle();
        assertFalse(d.e.synchroOptions(0).isEmpty());
        assertTrue(d.e.viewFor(0).markersOf(foe.uid).stream().anyMatch(m -> m.key().equals("borrowed_material")));
        assertFalse(d.submit(0, new Action.DeclareAttack(t.uid, foe.uid)).accepted());
        SynchroTest.synchro(d, s, t, foe);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, foe));
        assertEquals(1, d.where(1, ZoneType.GRAVEYARD, c -> c.data.name().equals("Sabersaurus")).size());
        d.toBattle(5);
    }

    @Test
    void synchroMaterialForbidsThisTurnsBattlePhase() {
        RealDuel d = turn(3);
        CardInstance t = d.monster("Junk Synchron", 0), foe = d.monster("Sabersaurus", 1);
        d.activate(0, d.setCard("Synchro Material", 0), foe);
        d.settle();
        d.ok(0, new Action.NextPhase());
        d.settle();
        assertNotEquals(Phase.BATTLE, d.e.state().phase());
    }

    @Test
    void boostWarriorComesInDefenseWithATunerAndBoostsWarriors() {
        RealDuel d = turn(1);
        CardInstance b = d.hand("Boost Warrior", 0);
        assertFalse(tryProcedure(d, 0, b));
        CardInstance t = d.monster("Junk Synchron", 0);
        procedure(d, 0, b);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, b).position());
        assertEquals(600, d.atk(b));
        assertEquals(1600, d.atk(t));
    }

    @Test
    void drollStopsLaterSearchesAndDraws() {
        RealDuel d = turn(1);
        CardInstance droll = d.hand("Droll & Lock Bird", 1);
        CardInstance t1 = d.deck("Junk Synchron", 0), t2 = d.deck("Junk Synchron", 0);
        d.activate(0, d.hand("Tuning", 0));
        d.passAll();
        d.ok(0, new Action.Select(List.of(t1.uid)));
        for (int i = 0; i < 10 && !d.canUse(1, droll); i++) d.settleOneForTest();
        d.activate(1, droll);
        d.settle();
        int hand = d.handSize(0);
        d.activateAndPick(0, d.hand("Tuning", 0), t2);
        assertEquals(ZoneType.DECK, zone(d, t2));
        d.activate(0, d.hand("Pot of Greed", 0));
        d.settle();
        assertEquals(hand, d.handSize(0));
    }

    @Test
    void psiBlockerForbidsTheDeclaredName() {
        RealDuel d = turn(1);
        CardInstance psi = d.monster("Psi-Blocker", 0), hole = d.hand("Dark Hole", 0);
        d.activate(0, psi);
        var q = (PendingDecision.SelectCards) d.decision();
        int index = q.optionKeys().indexOf("card:" + RealDuel.card("Dark Hole").id());
        d.ok(0, new Action.Select(List.of(index)));
        d.settle();
        assertFalse(d.canUse(0, hole));
        d.endTurn();
        assertFalse(d.canUse(0, hole));
        d.endTurn();
        assertTrue(d.canUse(0, hole), "après la fin du tour adverse");
    }

    @Test
    void junkGardnaTurnsMonsters() {
        RealDuel d = turn(1);
        CardInstance g = d.monster("Junk Gardna", 0), foe = d.monster("Sabersaurus", 1);
        d.activate(0, g, "gardna", foe);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, foe).position());
        CardInstance hole = d.hand("Dark Hole", 0);
        d.activate(0, hole);
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, g));
    }

    @Test
    void junkGardnaTurnsAMonsterWhenSentToTheGraveyard() {
        RealDuel d = turn(1);
        CardInstance g = d.monster("Junk Gardna", 0), foe = d.monster("Sabersaurus", 1);
        CardInstance blast = d.hand("Smashing Ground", 1);
        d.endTurn();
        d.activate(1, blast);
        d.passAll();
        fire(d, g, foe);
        d.settle();
        assertEquals(BattlePosition.FACE_UP_DEFENSE, now(d, foe).position());
    }
}
