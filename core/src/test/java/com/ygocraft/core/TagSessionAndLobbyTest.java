package com.ygocraft.core;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.core.duel.DuelLobby;
import com.ygocraft.core.duel.DuelSession;
import com.ygocraft.core.duel.DuelSession.Outbound;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.Message.DuelActionMsg;
import com.ygocraft.core.protocol.Message.DuelPrompt;
import com.ygocraft.core.protocol.Message.DuelSnapshot;
import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.DuelConfig;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.CardView;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.ygocraft.core.ProtocolAndSessionTest.CARDS;
import static com.ygocraft.core.ProtocolAndSessionTest.HORSEMAN;
import static com.ygocraft.core.ProtocolAndSessionTest.overTheWire;
import static com.ygocraft.core.ProtocolAndSessionTest.sentTo;
import static org.junit.jupiter.api.Assertions.*;

/** 2v2 côté serveur : session à 4 Duellistes (docs/TAG_DUEL.md) et salon d'attente. */
class TagSessionAndLobbyTest {
    final UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID(), d = UUID.randomUUID();

    DuelSession session() {
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        DuelEngine engine = new DuelEngine(id -> Optional.ofNullable(CARDS.get(id)), scripts, DuelConfig.STANDARD, 7L);
        return new DuelSession("t1", List.of(a, b), List.of(c, d), List.of("A", "B", "C", "D"), engine, DuelSession.Timeouts.STANDARD);
    }

    static DuelDeck deck() { return new DuelDeck(Collections.nCopies(40, HORSEMAN.id()), List.of()); }

    List<Outbound> start(DuelSession s) {
        return overTheWire(s.startTag(List.of(deck(), deck()), List.of(deck(), deck()), 0, 0));
    }

    @Test
    void allFourGetTheirTeamsViewAndOnlyTheActivePlayerGetsOptions() {
        DuelSession s = session();
        List<Outbound> out = start(s);
        assertTrue(s.isTag());
        assertEquals(List.of(a, b, c, d), s.duelists());
        for (UUID u : List.of(a, b, c, d)) assertFalse(sentTo(out, u, Message.DuelOpened.class).isEmpty(), "écran ouvert pour " + u);
        assertEquals(PromptKind.OPEN, sentTo(out, a, DuelPrompt.class).getLast().kind(), "A joue le premier tour");
        assertEquals(PromptKind.WAIT, sentTo(out, b, DuelPrompt.class).getLast().kind(), "B conseille");
        assertEquals(PromptKind.WAIT, sentTo(out, c, DuelPrompt.class).getLast().kind());
        // information cachée : C ne voit aucune carte de la main de A ou de B ; B voit celle de A
        List<CardInstance> teamHands = new java.util.ArrayList<>(s.engine().state().player(0).handOf(0));
        teamHands.addAll(s.engine().state().player(0).handOf(1));
        DuelSnapshot forC = sentTo(out, c, DuelSnapshot.class).getLast();
        DuelSnapshot forB = sentTo(out, b, DuelSnapshot.class).getLast();
        for (CardInstance h : teamHands) {
            assertTrue(forC.view().cards().stream().noneMatch(v -> v.uid() == h.uid && v.cardId() != 0));
            CardView seen = forB.view().cards().stream().filter(v -> v.uid() == h.uid).findFirst().orElseThrow();
            assertEquals(h.data.id(), seen.cardId(), "la main de l'équipe est visible par les deux partenaires");
        }
    }

    @Test
    void theViewMarksThePartnersHandAndTheActiveSeats() {
        DuelSession s = session();
        List<Outbound> out = start(s);
        Message.DuelOpened opened = sentTo(out, a, Message.DuelOpened.class).getFirst();
        assertEquals(List.of("A", "B", "C", "D"), opened.memberNames());
        assertEquals(List.of("A & B", "C & D"), opened.playerNames());
        var forA = sentTo(out, a, DuelSnapshot.class).getLast().view();
        assertTrue(forA.isTag());
        assertEquals(List.of(0, 0), forA.activeSeats());
        assertEquals(List.of(5, 5), forA.partnerHandSizes());
        List<Integer> partnerUids = s.engine().state().player(0).handOf(1).stream().map(x -> x.uid).toList();
        assertEquals(partnerUids.size(), forA.cards().stream().filter(v -> v.sequence() == CardView.PARTNER_HAND).count());
        assertTrue(forA.cards().stream().filter(v -> partnerUids.contains(v.uid())).allMatch(v -> v.sequence() == CardView.PARTNER_HAND));
        var forC = sentTo(out, c, DuelSnapshot.class).getLast().view();
        assertTrue(forC.cards().stream().noneMatch(v -> partnerUids.contains(v.uid())), "l'adversaire ne reçoit pas la main du partenaire");
        assertEquals(5, forC.cards().stream().filter(v -> v.zone() == com.ygocraft.engine.state.ZoneType.HAND && v.controller() == 0).count(),
                "l'adversaire voit les 5 dos de la main active seulement");
    }

    @Test
    void theAdvisorCannotActAndTheActiveSeatRotates() {
        DuelSession s = session();
        start(s);
        List<Outbound> refused = s.handle(b, new DuelActionMsg("t1", s.seq(), new Action.NextPhase()), 0);
        assertEquals(DuelSession.E_PARTNER_ACTIVE, sentTo(refused, b, Message.ActionRejected.class).getFirst().errorKey());
        assertEquals(a, s.activeMember(0));
        // A finit son tour (Main 1 → End au 1er tour), C joue, puis c'est B
        playUntilTurn(s, 3);
        assertEquals(b, s.activeMember(0));
        assertEquals(c, s.activeMember(1), "D n'a pas encore joué : C reste actif");
        List<Outbound> ok = s.handle(b, new DuelActionMsg("t1", s.seq(), new Action.NextPhase()), 0);
        assertTrue(sentTo(ok, b, Message.ActionRejected.class).isEmpty());
    }

    /** Fait passer / changer de phase le joueur qui doit agir, jusqu'au tour {@code turn}. */
    static void playUntilTurn(DuelSession s, int turn) {
        for (int i = 0; i < 200 && s.engine().state().turnNumber() < turn; i++) {
            var dec = s.engine().pendingDecision();
            UUID who = s.activeMember(dec.player());
            Action act = dec instanceof com.ygocraft.engine.decision.PendingDecision.OpenGameState ? new Action.NextPhase() : new Action.Pass();
            if (dec instanceof com.ygocraft.engine.decision.PendingDecision.DiscardExcess x)
                act = new Action.Discard(x.handUids().subList(0, x.count()));
            s.handle(who, new DuelActionMsg("t1", s.seq(), act), 0);
        }
    }

    @Test
    void aForfeitByEitherPartnerLosesForTheTeam() {
        DuelSession s = session();
        start(s);
        List<Outbound> out = s.forfeit(b, 0);
        Message.DuelClosed closed = sentTo(out, d, Message.DuelClosed.class).getFirst();
        assertEquals(1, closed.winner());
        assertFalse(sentTo(out, a, Message.DuelClosed.class).isEmpty(), "les 4 sont prévenus");
    }

    // ------------------------------------------------------------------ salon d'attente

    @Test
    void tagLobbyNeedsTwoFullTeamsAllReady() {
        DuelLobby l = new DuelLobby(DuelLobby.Mode.TAG);
        for (UUID u : List.of(a, b, c, d)) assertNull(l.join(u, u.toString().substring(0, 4)));
        assertEquals(DuelLobby.E_FULL, l.join(UUID.randomUUID(), "E"));
        assertEquals(DuelLobby.E_NO_TEAM, l.setReady(a, true), "choisir une équipe d'abord");
        assertNull(l.chooseTeam(a, 0));
        assertNull(l.chooseTeam(c, 1));
        assertNull(l.chooseTeam(b, 0));
        assertEquals(DuelLobby.E_TEAM_FULL, l.chooseTeam(d, 0));
        assertNull(l.chooseTeam(d, 1));
        for (UUID u : List.of(a, b, c)) l.setReady(u, true);
        assertFalse(l.canStart());
        l.setReady(d, true);
        assertTrue(l.canStart());
        assertEquals(List.of(a, b), l.team(0), "ordre de jeu = ordre d'arrivée dans l'équipe");
        assertEquals(List.of(c, d), l.team(1));
    }

    @Test
    void anyChangeCancelsEveryonesReady() {
        DuelLobby l = new DuelLobby(DuelLobby.Mode.TAG);
        for (UUID u : List.of(a, b, c, d)) l.join(u, "x");
        l.chooseTeam(a, 0); l.chooseTeam(b, 0); l.chooseTeam(c, 1); l.chooseTeam(d, 1);
        for (UUID u : List.of(a, b, c, d)) l.setReady(u, true);
        assertTrue(l.canStart());
        l.leave(d);
        assertFalse(l.canStart());
        assertTrue(l.members().stream().noneMatch(DuelLobby.Member::ready), "un départ annule les « Prêt »");
        l.join(d, "x");
        assertEquals(-1, l.members().stream().filter(m -> m.id().equals(d)).findFirst().orElseThrow().team());
        l.chooseTeam(d, 1);
        for (UUID u : List.of(a, b, c)) l.setReady(u, true);
        l.chooseTeam(c, 1);                                                // même équipe : rien ne change
        l.setReady(d, true);
        assertTrue(l.canStart());
    }

    @Test
    void oneVersusOneLobbyGivesTeamsAutomatically() {
        DuelLobby l = new DuelLobby(DuelLobby.Mode.ONE_VS_ONE);
        l.join(a, "A");
        l.join(b, "B");
        assertEquals(DuelLobby.E_BAD_TEAM, l.chooseTeam(a, 1));
        l.setReady(a, true);
        l.setReady(b, true);
        assertTrue(l.canStart());
        assertEquals(List.of(a), l.team(0));
        assertEquals(List.of(b), l.team(1));
    }

    @Test
    void diskInvitesThreePlayersForTwoVersusTwo() {
        assertEquals(1, DuelLobby.invitesNeeded(DuelLobby.Mode.ONE_VS_ONE));
        assertEquals(3, DuelLobby.invitesNeeded(DuelLobby.Mode.TAG));
    }

    @Test
    void switchingModeKeepsPlayersAndLobbyMessagesCrossTheWire() {
        DuelLobby l = new DuelLobby(DuelLobby.Mode.ONE_VS_ONE);
        l.join(a, "Alice");
        l.join(b, "Bob");
        l.setReady(a, true);
        DuelLobby tagLobby = l.withMode(DuelLobby.Mode.TAG);
        assertEquals(List.of(a, b), tagLobby.members().stream().map(DuelLobby.Member::id).toList());
        assertTrue(tagLobby.members().stream().allMatch(m -> m.team() == -1 && !m.ready()), "équipes à rechoisir");
        tagLobby.join(c, "C");
        assertNull(tagLobby.withMode(DuelLobby.Mode.ONE_VS_ONE), "3 joueurs : pas de 1v1");
        tagLobby.chooseTeam(b, 1);
        Message.LobbyState forB = tagLobby.stateFor(b);
        assertTrue(forB.open() && forB.tag());
        assertEquals(2, forB.you(), "choisir une équipe place le joueur en fin d'ordre");
        assertEquals(new Message.LobbyMember("Bob", 1, false), forB.members().get(2));
        assertFalse(tagLobby.stateFor(d).open(), "pas dans le salon");
        for (Message m : List.<Message>of(forB, new Message.LobbyAction(Message.LobbyOp.TEAM, 1),
                new Message.LobbyState(false, false, List.of(), -1, "ygocraft.table.left_range"),
                new Message.DiskPlayers(15, List.of(new Message.DiskPlayer(c.toString(), "C"))),
                new Message.DiskPlayers(15, List.of(), List.of(new Message.DiskDuel("d1", List.of("Alice", "Bob"), false, 3),
                        new Message.DiskDuel("d2", List.of("A & B", "C & D"), true, 7))),
                new Message.SpectateRequest("d2"),
                new Message.DiskInvite(true, List.of(b.toString(), c.toString(), d.toString())),
                new Message.ChallengeOffer("A", Message.ChallengeKind.TAG_DUEL, 30)))
            assertEquals(m, com.ygocraft.core.protocol.ProtocolCodec.decode(com.ygocraft.core.protocol.ProtocolCodec.encode(m)));
    }
}
