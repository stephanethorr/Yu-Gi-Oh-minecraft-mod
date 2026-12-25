package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.TdgsKit.*;
import static org.junit.jupiter.api.Assertions.*;

/** EXVC, lot D : Aurora Paragon, Mara, Salvage Warrior, Debunk. */
class ExvcDCardsTest {
    @Test
    void paragonForbidsSpecialSummonsOfBothPlayers() {
        RealDuel d = turn(3);
        d.monster("Aurora Paragon", 1);
        CardInstance reborn = d.hand("Monster Reborn", 0);
        d.grave("Summoned Skull", 0);
        assertFalse(d.canUse(0, reborn));
    }

    @Test
    void paragonDiesWhenAnotherMonsterIsNormalSummonedByEitherPlayer() {
        RealDuel d = turn(3);
        CardInstance p = d.monster("Aurora Paragon", 1);
        normal(d, 0, d.hand("Gem-Armadillo", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, p));
        CardInstance mine = d.monster("Aurora Paragon", 0);
        d.endTurn();
        normal(d, 1, d.hand("Gem-Knight Garnet", 1));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, mine));
    }

    @Test
    void paragonSurvivesItsOwnSummonAndASet() {
        RealDuel d = turn(3);
        CardInstance p = d.hand("Aurora Paragon", 0);
        normal(d, 0, p);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, p));
        d.endTurn();
        d.ok(1, new Action.SetMonster(d.hand("Gem-Knight Garnet", 1).uid, List.of()));
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, p));
    }

    @Test
    void maraSynchrosOnlyWithTwoNordicsFromTheHand() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance mara = d.monster("Mara of the Nordic Alfar", 0);
        CardInstance loki = extra(d, "Loki, Lord of the Aesir", 0);
        CardInstance a = d.hand("Ljosalf of the Nordic Alfar", 0), b = d.hand("Tyr of the Nordic Champions", 0);
        var sets = d.e.synchroOptions(0);
        assertFalse(sets.isEmpty());
        SynchroTest.synchro(d, loki, mara, a, b);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, loki));
        assertEquals(ZoneType.GRAVEYARD, zone(d, a));
    }

    @Test
    void maraRefusesFieldPartnersOrOtherCards() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance mara = d.monster("Mara of the Nordic Alfar", 0);
        CardInstance loki = extra(d, "Loki, Lord of the Aesir", 0);
        CardInstance field = d.monster("Ljosalf of the Nordic Alfar", 0);
        CardInstance hand = d.hand("Tyr of the Nordic Champions", 0);
        CardInstance other = d.hand("Summoned Skull", 0);
        assertFalse(d.submit(0, SynchroTest.summonOf(loki, mara, field, hand)).accepted());
        assertFalse(d.submit(0, SynchroTest.summonOf(loki, mara, other, hand)).accepted());
    }

    @Test
    void salvageWarriorRevivesATunerWhenTributeSummoned() {
        RealDuel d = turn(3);
        CardInstance fodder = d.monster("Gem-Armadillo", 0);
        CardInstance warrior = d.hand("Salvage Warrior", 0);
        CardInstance tuner = d.grave("Laval Forest Sprite", 0);
        normal(d, 0, warrior, fodder);
        fire(d, warrior);
        for (int i = 0; i < 5 && !(d.decision() instanceof PendingDecision.SelectCards); i++) d.settleOneForTest();
        pick(d, tuner);
        d.settle();
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, tuner));
    }

    @Test
    void salvageWarriorNeedsATuner() {
        RealDuel d = turn(3);
        emptyHand(d, 0);
        CardInstance warrior = d.hand("Salvage Warrior", 0);
        normal(d, 0, warrior, d.monster("Gem-Armadillo", 0));
        d.settle();
        assertEquals(1, d.where(0, ZoneType.MONSTER_ZONE, c -> true).size());
    }

    @Test
    void debunkNegatesAGraveyardEffectAndBanishesTheCard() {
        RealDuel d = turn(3);
        CardInstance debunk = d.setCard("Debunk", 1);
        CardInstance w = d.monster("Laval Warrior", 0);
        CardInstance k = d.grave("Kayenn, the Master Magma Blacksmith", 0);
        d.activate(0, k);                                  // le coût bannit Kayenn
        d.untilOffered(1, debunk);
        d.activate(1, debunk);
        d.settle();
        assertEquals(1800, d.atk(w));
        assertEquals(ZoneType.BANISHED, zone(d, k));
    }

    @Test
    void debunkNegatesAHandEffect() {
        RealDuel d = turn(3);
        CardInstance attacker = d.monster("Summoned Skull", 0);
        CardInstance debunk = d.setCard("Debunk", 0);
        CardInstance kuri = d.hand("Kuriboh", 1);
        d.toBattle(3);
        d.ok(0, new Action.DeclareAttack(attacker.uid, Action.DeclareAttack.DIRECT));
        d.untilOffered(1, kuri);
        d.activate(1, kuri);
        d.untilOffered(0, debunk);
        d.activate(0, debunk);
        d.settle();
        assertEquals(8000 - 2500, d.lp(1));
        assertEquals(ZoneType.BANISHED, zone(d, kuri));
    }

    @Test
    void debunkDoesNotAnswerFieldEffectsNorSpells() {
        RealDuel d = turn(3);
        CardInstance debunk = d.setCard("Debunk", 1);
        d.monster("Gem-Armadillo", 0);
        d.activate(0, d.hand("Dark Hole", 0));
        d.assertNeverOffered(1, debunk);
    }

    @Test
    void paragonOnTheFieldStopsProcedureSummonsAndItsDestructionFreesThem() {
        RealDuel d = turn(3);
        CardInstance p = d.monster("Aurora Paragon", 1);
        CardInstance burner = d.hand("Laval Burner", 0);
        for (String n : new String[]{"Laval Miller", "Laval Warrior", "Laval Forest Sprite"}) d.grave(n, 0);
        assertFalse(tryProcedure(d, 0, burner));
        normal(d, 0, d.hand("Gem-Armadillo", 0));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, zone(d, p));
        procedure(d, 0, burner);
        assertEquals(ZoneType.MONSTER_ZONE, zone(d, burner));
    }

    @Test
    void debunkIsNotOfferedWithoutAChain() {
        RealDuel d = turn(3);
        CardInstance debunk = d.setCard("Debunk", 1);
        d.monster("Gem-Armadillo", 0);
        assertFalse(d.canUse(1, debunk), "rien à contrer");
    }
}
