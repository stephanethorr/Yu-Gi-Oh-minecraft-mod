package com.ygocraft.engine;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ygocraft.engine.TestCards.*;
import static org.junit.jupiter.api.Assertions.*;

/** Duel en 2 contre 2, règle Tag Duel OCG (docs/TAG_DUEL.md). */
class TagDuelTest {

    /** Équipe 0 : A (Beaver Warrior ×40) et B (Mystic Horseman ×40) ; équipe 1 : C (Gaia ×40) et D (Beaver ×40). */
    static DuelEngine tag(int first) {
        CardScriptRegistry s = new CardScriptRegistry();
        com.ygocraft.cards.lob.LobScripts.registerAll(s);
        DuelEngine e = new DuelEngine(REPO, s, DuelConfig.STANDARD, 9L);
        e.startTag(List.of(deckOf(BEAVER_WARRIOR, 40), deckOf(MYSTIC_HORSEMAN, 40)),
                List.of(deckOf(GAIA, 40), deckOf(BEAVER_WARRIOR, 40)), first);
        return e;
    }

    static void nextTurn(DuelEngine e) {
        int turn = e.state().turnNumber();
        for (int i = 0; i < 100 && e.state().turnNumber() == turn && !e.state().isOver(); i++) {
            PendingDecision d = e.pendingDecision();
            if (d instanceof PendingDecision.OpenGameState o) MrdBatchATest.ok(e.submit(o.player(), new Action.NextPhase()));
            else if (d instanceof PendingDecision.DiscardExcess x) MrdBatchATest.ok(e.submit(x.player(), new Action.Discard(x.handUids().subList(0, x.count()))));
            else MrdBatchATest.ok(e.submit(d.player(), new Action.Pass()));
        }
    }

    @Test
    void eachDuelistHasAHandAndADeckAndTheTeamSharesLifePoints() {
        DuelEngine e = tag(0);
        assertTrue(e.isTagDuel());
        for (int p = 0; p < 2; p++) {
            assertEquals(2, e.state().player(p).seatCount());
            assertEquals(8000, e.state().player(p).lifePoints(), "LP de l'équipe (8000, règle OCG)");
            for (int seat = 0; seat < 2; seat++) {
                assertEquals(5, e.state().player(p).handOf(seat).size());
                assertEquals(35, e.state().player(p).deckOf(seat).size());
            }
        }
        assertTrue(e.state().player(0).handOf(1).stream().allMatch(c -> c.data == MYSTIC_HORSEMAN && c.seat() == 1));
        assertSame(e.state().player(0).hand().getFirst(), e.state().player(0).handOf(0).getFirst(), "siège actif = A");
    }

    @Test
    void turnOrderIsACBD() {
        DuelEngine e = tag(0);
        int[][] expected = {{0, 0}, {1, 0}, {0, 1}, {1, 1}, {0, 0}, {1, 0}};   // {camp, siège actif} : A, C, B, D, A, C
        for (int[] x : expected) {
            assertEquals(x[0], e.state().turnPlayer(), "tour " + e.state().turnNumber());
            assertEquals(x[1], e.state().player(x[0]).activeSeat(), "tour " + e.state().turnNumber());
            nextTurn(e);
        }
    }

    @Test
    void teamTwoStartingGivesCADB() {
        DuelEngine e = tag(1);
        assertEquals(1, e.state().turnPlayer());
        nextTurn(e);
        assertEquals(0, e.state().turnPlayer());
        assertEquals(0, e.state().player(0).activeSeat(), "A");
        nextTurn(e);
        assertEquals(1, e.state().player(1).activeSeat(), "D");
    }

    @Test
    void eachDuelistDrawsFromTheirOwnDeck() {
        DuelEngine e = tag(0);
        nextTurn(e);                                   // tour 2 : C pioche
        nextTurn(e);                                   // tour 3 : B pioche
        assertEquals(6, e.state().player(0).handOf(1).size());
        assertEquals(34, e.state().player(0).deckOf(1).size());
        assertEquals(5, e.state().player(0).handOf(0).size(), "A n'a pas pioché au 1er tour");
        assertTrue(e.state().player(0).hand().stream().allMatch(c -> c.data == MYSTIC_HORSEMAN), "main active = celle de B");
    }

    @Test
    void aCardReturnedToTheHandGoesToItsOwner() {
        DuelEngine e = tag(0);
        CardInstance aCard = e.state().player(0).handOf(0).getFirst();
        e.state().moveCard(aCard, ZoneType.MONSTER_ZONE, 0, 0);
        nextTurn(e);
        nextTurn(e);                                   // B est actif
        e.state().moveCard(aCard, ZoneType.HAND, 0, -1);
        assertTrue(e.state().player(0).handOf(0).contains(aCard), "retour dans la main de A, pas de B");
        assertFalse(e.state().player(0).hand().contains(aCard));
        CardInstance inDeck = e.state().moveCard(e.state().player(0).handOf(0).getFirst(), ZoneType.DECK, 0, 0);
        assertSame(inDeck, e.state().player(0).deckOf(0).getFirst(), "dessus du Deck de A");
        assertEquals(0, inDeck.seat());
    }

    @Test
    void opponentsSeeNeitherHandPartnersSeeBoth() {
        DuelEngine e = tag(0);
        var view1 = e.viewFor(1);
        for (int seat = 0; seat < 2; seat++)
            for (CardInstance c : e.state().player(0).handOf(seat))
                assertTrue(view1.cards().stream().noneMatch(v -> v.uid() == c.uid && v.cardId() != 0), "main adverse cachée");
        var view0 = e.viewFor(0);
        for (CardInstance c : e.state().player(0).handOf(1))
            assertTrue(view0.cards().stream().anyMatch(v -> v.uid() == c.uid && v.cardId() == c.data.id()), "main du partenaire visible");
    }

    @Test
    void anEmptyDeckWhenDrawingLosesForTheTeam() {
        DuelEngine e = tag(0);
        for (CardInstance c : e.state().player(1).deckOf(0)) e.state().moveCard(c, ZoneType.GRAVEYARD, 1, -1);
        nextTurn(e);                                   // C doit piocher : Deck vide
        assertTrue(e.state().isOver());
        assertEquals(0, e.state().winner());
    }

    @Test
    void hinotamaHitsTheTeamLifePoints() {
        DuelEngine e = tag(0);
        CardInstance hinotama = e.state().createCard(HINOTAMA, 0, ZoneType.HAND);
        MrdBatchATest.ok(e.submit(0, new Action.Activate(hinotama.uid, "activate", List.of())));
        MrdBatchBTest.drain(e);
        assertEquals(7500, e.state().player(1).lifePoints());
        assertEquals(0, hinotama.seat(), "créée pour le Duelliste actif");
        assertEquals(Phase.MAIN1, e.state().phase());
    }

    @Test
    void oneVersusOneIsUnchanged() {
        DuelEngine e = new DuelEngine(REPO, new CardScriptRegistry(), DuelConfig.STANDARD, 9L);
        e.start(deckOf(BEAVER_WARRIOR, 40), deckOf(GAIA, 40), 0);
        assertFalse(e.isTagDuel());
        assertEquals(1, e.state().player(0).seatCount());
        nextTurn(e);
        nextTurn(e);
        assertEquals(0, e.state().player(0).activeSeat());
        assertEquals(6, e.state().player(0).hand().size());
    }
}
