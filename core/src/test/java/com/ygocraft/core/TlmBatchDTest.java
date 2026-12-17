package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** TLM, lot D : Rocks. */
class TlmBatchDTest {

    private static void banished(RealDuel d, String name, int p) {
        d.e.state().createCard(RealDuel.card(name), p, ZoneType.BANISHED).setFaceUp(true);
    }

    @Test
    void lostGuardianDefCountsBanishedRocks() {
        RealDuel d = new RealDuel();
        CardInstance guardian = d.monster("Lost Guardian", 0);
        assertEquals(0, d.e.effectiveDef(guardian));
        banished(d, "Monk Fighter", 0);
        banished(d, "Grave Ohja", 0);
        banished(d, "Beaver Warrior", 0);
        banished(d, "Monk Fighter", 1);
        assertEquals(1400, d.e.effectiveDef(guardian), "2 Rocks bannis à soi × 700");
    }

    @Test
    void megarockDragonBanishesAnyNumberOfRocksAndCountsThem() {
        RealDuel d = new RealDuel();
        CardInstance a = d.grave("Monk Fighter", 0), b = d.grave("Dummy Golem", 0), c = d.grave("Grave Ohja", 0);
        d.grave("Beaver Warrior", 0);
        CardInstance mega = d.hand("Megarock Dragon", 0);
        d.advanceTo(3, Phase.MAIN1);
        assertFalse(d.submit(0, new Action.NormalSummon(mega.uid, List.of(), Action.ANY_ZONE)).accepted(), "pas d'Invocation Normale");
        d.ok(0, new Action.ProcedureSummon(mega.uid, List.of(), Action.ANY_ZONE));
        PendingDecision.SelectCards q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        assertEquals(java.util.Set.of(a.uid, b.uid, c.uid), java.util.Set.copyOf(q.candidates()), "Rocks seulement");
        assertEquals(1, q.min());
        assertEquals(3, q.max());
        d.ok(0, new Action.Select(List.of(a.uid, b.uid)));
        d.settle();
        CardInstance m = d.onField(0, "Megarock Dragon");
        assertNotNull(m);
        assertEquals(1400, d.atk(m));
        assertEquals(1400, d.e.effectiveDef(m));
    }

    @Test
    void criosphinxMakesTheOwnerOfTheReturnedMonsterDiscard() {
        RealDuel d = new RealDuel();
        d.monster("Criosphinx", 0);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.hand("Beaver Warrior", 1);
        CardInstance device = d.setCard("Compulsory Evacuation Device", 0);
        d.advanceTo(3, Phase.MAIN1);
        int hand = d.handSize(1), grave = d.graveSize(1), myHand = d.handSize(0);
        d.activate(0, device, skull);
        d.settle();
        assertEquals(hand, d.handSize(1), "+1 (Summoned Skull) -1 (défausse)");
        assertEquals(grave + 1, d.graveSize(1));
        assertEquals(myHand, d.handSize(0), "le contrôleur de Criosphinx ne défausse pas");
    }

    @Test
    void graveOhjaHidesBehindFaceDownMonstersAndBurnsOnFlipSummons() {
        RealDuel d = new RealDuel();
        CardInstance ohja = d.monster("Grave Ohja", 0);
        CardInstance beaver = d.monster("Beaver Warrior", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.toBattle(2);
        assertFalse(d.submit(1, new Action.DeclareAttack(skull.uid, ohja.uid)).accepted(), "monstre face verso en Défense : pas ciblable");
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(beaver.uid));
        d.settle();
        assertEquals(8000 - 300, d.lp(1));
    }

    @Test
    void dummyGolemSwapsControlWithTheMonsterTheOpponentPicks() {
        RealDuel d = new RealDuel();
        CardInstance golem = d.monster("Dummy Golem", 0, BattlePosition.FACE_DOWN_DEFENSE);
        CardInstance skull = d.monster("Summoned Skull", 1);
        d.advanceTo(3, Phase.MAIN1);
        d.ok(0, new Action.FlipSummon(golem.uid));
        d.settle();
        assertEquals(0, d.e.state().card(skull.uid).controller());
        assertEquals(1, d.e.state().card(golem.uid).controller());
    }
}
