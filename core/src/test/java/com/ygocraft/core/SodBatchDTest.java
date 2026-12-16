package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.core.PgdBatchBTest.until;
import static org.junit.jupiter.api.Assertions.*;

/** SOD, lot D : main et pioche (mélanger la main, Greed, Mind Crush, limite de main, main révélée). */
class SodBatchDTest {

    /** Ramène la main de {@code p} à {@code n} cartes (les autres retournent dans le Deck). */
    static void handOf(RealDuel d, int p, int n) {
        List<CardInstance> hand = d.where(p, ZoneType.HAND, c -> true);
        for (int i = n; i < hand.size(); i++) d.e.state().moveCard(hand.get(i), ZoneType.DECK, p, -1);
        while (d.where(p, ZoneType.HAND, c -> true).size() < n) d.hand("Kuriboh", p);
    }

    @Test
    void mindWipeReshufflesASmallHandAndRedraws() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        CardInstance wipe = d.hand("Mind Wipe", 0);
        handOf(d, 1, 4);
        assertFalse(d.canUse(0, wipe), "4 cartes : trop");
        handOf(d, 1, 3);
        List<CardInstance> old = d.where(1, ZoneType.HAND, c -> true);
        d.activate(0, wipe);
        d.settle();
        assertEquals(3, d.where(1, ZoneType.HAND, c -> true).size());
        assertTrue(old.stream().noneMatch(c -> c.zone() == ZoneType.HAND), "l'ancienne main est dans le Deck");
    }

    @Test
    void heavySlumpNeedsEightCardsAndLeavesTwo() {
        RealDuel d = new RealDuel();
        CardInstance slump = d.setCard("Heavy Slump", 0);
        d.advanceTo(1, Phase.MAIN1);
        handOf(d, 1, 7);
        assertFalse(d.canUse(0, slump));
        handOf(d, 1, 8);
        d.activate(0, slump);
        d.settle();
        assertEquals(2, d.where(1, ZoneType.HAND, c -> true).size());
    }

    @Test
    void greedBurnsEachEffectDrawAtTheEndPhase() {
        RealDuel d = new RealDuel();
        CardInstance greed = d.setCard("Greed", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, greed);
        d.settle();
        CardInstance pot = d.hand("Pot of Greed", 1);
        d.advanceTo(2, Phase.MAIN1);
        d.activate(1, pot);
        d.settle();
        d.advanceTo(3, Phase.MAIN1);
        assertEquals(8000 - 1000, d.lp(1), "2 cartes piochées par effet");
        assertEquals(8000, d.lp(0), "la pioche normale ne compte pas");
    }

    @Test
    void mindCrushDiscardsEveryCopyOrPunishesAMiss() {
        RealDuel d = new RealDuel();
        CardInstance crush = d.setCard("Mind Crush", 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance h1 = d.hand("Dark Hole", 1), h2 = d.hand("Dark Hole", 1);
        d.activate(0, crush);
        PendingDecision.SelectCards name = until(d, "ygocraft.select.declare_name");
        d.ok(0, new Action.Select(List.of(name.optionKeys().indexOf("card:" + h1.data.id()))));
        d.settle();
        assertEquals(ZoneType.GRAVEYARD, h1.zone());
        assertEquals(ZoneType.GRAVEYARD, h2.zone());

        RealDuel m = new RealDuel();
        CardInstance miss = m.setCard("Mind Crush", 0);
        m.advanceTo(1, Phase.MAIN1);
        int mine = m.where(0, ZoneType.HAND, c -> true).size();
        m.activate(0, miss);
        name = until(m, "ygocraft.select.declare_name");
        m.ok(0, new Action.Select(List.of(name.optionKeys().indexOf("card:" + RealDuel.card("Dark Hole").id()))));
        m.settle();
        assertEquals(mine - 1, m.where(0, ZoneType.HAND, c -> true).size(), "nom absent : 1 carte au hasard de ma main");
    }

    @Test
    void enervatingMistLowersTheOpponentHandLimitToFive() {
        RealDuel d = new RealDuel();
        CardInstance mist = d.setCard("Enervating Mist", 0);
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, mist);
        d.settle();
        d.advanceTo(2, Phase.MAIN2);
        handOf(d, 1, 6);
        for (int i = 0; i < 20; i++) {
            PendingDecision x = d.decision();
            if (x instanceof PendingDecision.DiscardExcess ex) { assertEquals(1, ex.count()); return; }
            if (x instanceof PendingDecision.OpenGameState) d.ok(1, new Action.NextPhase());
            else d.passAll();
        }
        fail("pas de défausse à 6 cartes sous Enervating Mist");
    }

    @Test
    void mindOnAirRevealsTheOpponentHand() {
        RealDuel d = new RealDuel();
        CardInstance secret = d.hand("Dark Hole", 1);
        assertEquals(0, d.e.viewFor(0).cards().stream().filter(v -> v.uid() == secret.uid).findFirst().orElseThrow().cardId());
        d.monster("Mind on Air", 0);
        assertEquals(secret.data.id(), d.e.viewFor(0).cards().stream().filter(v -> v.uid() == secret.uid).findFirst().orElseThrow().cardId());
    }
}
