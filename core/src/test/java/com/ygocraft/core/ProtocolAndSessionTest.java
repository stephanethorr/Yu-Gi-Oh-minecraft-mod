package com.ygocraft.core;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.core.duel.DuelSession;
import com.ygocraft.core.duel.DuelSession.Outbound;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.Message.DuelActionMsg;
import com.ygocraft.core.protocol.Message.DuelPrompt;
import com.ygocraft.core.protocol.Message.DuelSnapshot;
import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.core.protocol.ProtocolCodec;
import com.ygocraft.core.protocol.ProtocolException;
import com.ygocraft.engine.DuelConfig;
import com.ygocraft.engine.DuelDeck;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.Attribute;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.card.MonsterData;
import com.ygocraft.engine.card.MonsterFrame;
import com.ygocraft.engine.card.MonsterRace;
import com.ygocraft.engine.card.TrapType;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ProtocolAndSessionTest {
    static final CardData HORSEMAN = CardData.monster(68516705L, "Mystic Horseman",
            new MonsterData(MonsterFrame.NORMAL, Set.of(), Attribute.EARTH, MonsterRace.BEAST, 4, 1300, 1550), "");
    static final CardData TRAP_HOLE = CardData.trap(4206964L, "Trap Hole", TrapType.NORMAL, "");
    static final Map<Long, CardData> CARDS = Map.of(HORSEMAN.id(), HORSEMAN, TRAP_HOLE.id(), TRAP_HOLE);

    final UUID alice = UUID.randomUUID(), bob = UUID.randomUUID(), watcher = UUID.randomUUID();

    DuelSession newSession() {
        CardScriptRegistry scripts = new CardScriptRegistry();
        LobScripts.registerAll(scripts);
        DuelEngine engine = new DuelEngine(id -> Optional.ofNullable(CARDS.get(id)), scripts, DuelConfig.STANDARD, 7L);
        return new DuelSession("d1", alice, bob, List.of("Alice", "Bob"), engine, DuelSession.Timeouts.STANDARD);
    }

    static <T> List<T> sentTo(List<Outbound> out, UUID to, Class<T> type) {
        return out.stream().filter(o -> o.to().equals(to)).map(Outbound::message)
                .filter(type::isInstance).map(type::cast).toList();
    }

    /** Fait passer chaque message par le codec, comme s'il traversait le réseau. */
    static List<Outbound> overTheWire(List<Outbound> out) {
        return out.stream().map(o -> new Outbound(o.to(), (Message.S2C) ProtocolCodec.decode(ProtocolCodec.encode(o.message())))).toList();
    }


    @Test
    void summaryIsPublicAndTracksSpectators() {
        DuelSession s = newSession();
        s.start(new DuelDeck(Collections.nCopies(40, HORSEMAN.id()), List.of()),
                new DuelDeck(Collections.nCopies(40, TRAP_HOLE.id()), List.of()), 0, 0);
        DuelSession.Summary sum = s.summary();
        assertEquals(List.of("Alice", "Bob"), sum.names());
        assertEquals(1, sum.turn());
        assertEquals(8000, sum.lifePoints0());
        assertEquals(0, sum.spectators());
        s.addSpectator(watcher, 0);
        assertEquals(1, s.summary().spectators());
        s.removeSpectator(watcher);
        assertEquals(0, s.summary().spectators());
        assertFalse(s.summary().closed());
    }
    @Test
    void everyMessageSurvivesTheCodec() {
        DuelSession s = newSession();
        List<Outbound> out = s.start(new DuelDeck(Collections.nCopies(40, HORSEMAN.id()), List.of()),
                new DuelDeck(Collections.nCopies(40, TRAP_HOLE.id()), List.of()), 0, 0);
        for (Outbound o : out) assertEquals(o.message(), ProtocolCodec.decode(ProtocolCodec.encode(o.message())));
        DuelActionMsg a = new DuelActionMsg("d1", 3, new Action.Activate(12, "activate", List.of(4, 5)));
        assertEquals(a, ProtocolCodec.decodeFromClient(ProtocolCodec.encode(a)));
        var trade = new Message.TradeState(true, "Bob", 500, List.of(new Message.CollectionEntry(89631139L, 2)),
                List.of(new Message.CollectionEntry(89631139L, 1)), 10, List.of(), 0, 1, 0, 2500, null);
        assertEquals(trade, ProtocolCodec.decode(ProtocolCodec.encode(trade)));
        var opened = new Message.DuelOpened("d1", 0, List.of("Alice", "Kael Ravel"), List.of("", "ygocraft.bot.difficulty.expert"));
        assertEquals(opened, ProtocolCodec.decode(ProtocolCodec.encode(opened)));
        assertEquals(List.of("", ""), new Message.DuelOpened("d1", 0, List.of("A", "B")).seatTags(), "sans étiquette");
        var tagged = newSession();
        tagged.setSeatTag(1, "ygocraft.bot.difficulty.master");
        var openedMsg = tagged.start(new DuelDeck(Collections.nCopies(40, HORSEMAN.id()), List.of()),
                new DuelDeck(Collections.nCopies(40, HORSEMAN.id()), List.of()), 0, 0).stream()
                .map(Outbound::message).filter(m -> m instanceof Message.DuelOpened).map(m -> (Message.DuelOpened) m).findFirst().orElseThrow();
        assertEquals("ygocraft.bot.difficulty.master", openedMsg.seatTags().get(1), "le niveau du bot part avec l'ouverture du duel");
        assertEquals(new Message.DiskPlayersRequest(), ProtocolCodec.decodeFromClient(ProtocolCodec.encode(new Message.DiskPlayersRequest())));
        var ta = new Message.TradeAction(Message.TradeOp.SET_CARD, 89631139L, 1);
        assertEquals(ta, ProtocolCodec.decodeFromClient(ProtocolCodec.encode(ta)));
    }

    @Test
    void clientCannotSendServerMessagesOrGarbage() {
        byte[] serverMsg = ProtocolCodec.encode(new Message.ActionRejected("d1", 1, "x"));
        assertThrowsProtocol(() -> ProtocolCodec.decodeFromClient(serverMsg));
        assertThrowsProtocol(() -> ProtocolCodec.decodeFromClient(new byte[]{2, 0x7F, 0x7F}));
        assertThrowsProtocol(() -> ProtocolCodec.decodeFromClient(new byte[ProtocolCodec.MAX_C2S_BYTES + 1]));
    }

    static void assertThrowsProtocol(Runnable r) {
        try { r.run(); } catch (ProtocolException expected) { return; }
        throw new AssertionError("ProtocolException expected");
    }

    @Test
    void hiddenInformationNeverLeavesTheServer() {
        DuelSession s = newSession();
        List<Outbound> out = overTheWire(s.start(new DuelDeck(Collections.nCopies(40, HORSEMAN.id()), List.of()),
                new DuelDeck(Collections.nCopies(40, TRAP_HOLE.id()), List.of()), 0, 0));
        out = new java.util.ArrayList<>(out);
        out.addAll(overTheWire(s.addSpectator(watcher, 0)));

        DuelSnapshot bobView = sentTo(out, bob, DuelSnapshot.class).getLast();
        assertTrue(bobView.view().cards().stream().filter(c -> c.zone() == ZoneType.HAND && c.controller() == 0)
                .allMatch(CardView::hidden), "Bob ne voit pas la main d'Alice");
        DuelSnapshot spectator = sentTo(out, watcher, DuelSnapshot.class).getLast();
        assertTrue(spectator.view().cards().stream().filter(c -> c.zone() == ZoneType.HAND).allMatch(CardView::hidden));

        // Bob attend : il reçoit WAIT sans aucune option ; Alice reçoit OPEN
        assertEquals(PromptKind.WAIT, sentTo(out, bob, DuelPrompt.class).getLast().kind());
        assertTrue(sentTo(out, bob, DuelPrompt.class).getLast().activatable().isEmpty());
        assertEquals(PromptKind.OPEN, sentTo(out, alice, DuelPrompt.class).getLast().kind());
    }

    @Test
    void staleOrForeignActionsAreRejected() {
        DuelSession s = newSession();
        s.start(new DuelDeck(Collections.nCopies(40, HORSEMAN.id()), List.of()),
                new DuelDeck(Collections.nCopies(40, HORSEMAN.id()), List.of()), 0, 0);
        int seq = s.seq();
        int handUid = s.engine().state().player(0).hand().getFirst().uid;

        var stale = s.handle(alice, new DuelActionMsg("d1", seq - 1, new Action.NormalSummon(handUid, List.of())), 1);
        assertEquals(DuelSession.E_STALE, ((Message.ActionRejected) stale.getFirst().message()).errorKey());
        var spectator = s.handle(watcher, new DuelActionMsg("d1", seq, new Action.Pass()), 1);
        assertEquals(DuelSession.E_NOT_DUELIST, ((Message.ActionRejected) spectator.getFirst().message()).errorKey());

        var ok = s.handle(alice, new DuelActionMsg("d1", seq, new Action.NormalSummon(handUid, List.of())), 1);
        assertEquals(seq + 1, s.seq());
        assertEquals(PromptKind.RESPOND, sentTo(ok, bob, DuelPrompt.class).getLast().kind(), "Bob reçoit une invite de réponse");
        // double clic : même seq renvoyé → refusé, rien ne se passe deux fois
        var dup = s.handle(alice, new DuelActionMsg("d1", seq, new Action.NormalSummon(handUid, List.of())), 1);
        assertInstanceOf(Message.ActionRejected.class, dup.getFirst().message());
    }

    @Test
    void autoPassSkipsPointlessResponseWindows() {
        DuelSession s = newSession();
        s.setAutoPassWhenNoResponse(true);
        s.start(new DuelDeck(Collections.nCopies(40, HORSEMAN.id()), List.of()),
                new DuelDeck(Collections.nCopies(40, HORSEMAN.id()), List.of()), 0, 0);
        int handUid = s.engine().state().player(0).hand().getFirst().uid;
        var out = s.handle(alice, new DuelActionMsg("d1", s.seq(), new Action.NormalSummon(handUid, List.of())), 1);
        assertEquals(PromptKind.WAIT, sentTo(out, bob, DuelPrompt.class).getLast().kind(), "Bob n'a rien : aucune invite");
        assertEquals(PromptKind.OPEN, sentTo(out, alice, DuelPrompt.class).getLast().kind(), "Alice continue directement");
    }

    @Test
    void autoPassStillAsksWhenAResponseExists() {
        DuelSession s = newSession();
        s.setAutoPassWhenNoResponse(true);
        s.start(new DuelDeck(Collections.nCopies(40, TRAP_HOLE.id()), List.of()),
                new DuelDeck(Collections.nCopies(40, HORSEMAN.id()), List.of()), 0, 0);
        int trap = s.engine().state().player(0).hand().getFirst().uid;
        s.handle(alice, new DuelActionMsg("d1", s.seq(), new Action.SetSpellTrap(trap)), 1);
        s.handle(alice, new DuelActionMsg("d1", s.seq(), new Action.NextPhase()), 2);
        int horseman = s.engine().state().player(1).hand().getFirst().uid;
        var out = s.handle(bob, new DuelActionMsg("d1", s.seq(), new Action.NormalSummon(horseman, List.of())), 3);
        DuelPrompt p = sentTo(out, alice, DuelPrompt.class).getLast();
        assertEquals(PromptKind.RESPOND, p.kind(), "Alice a Trap Hole : on lui propose de répondre");
        assertEquals(1, p.activatable().size());
    }


    @Test
    void absentDuelistIsNotPlayedForAndGetsAFullResync() {
        DuelSession s = newSession();
        s.start(new DuelDeck(Collections.nCopies(40, HORSEMAN.id()), List.of()),
                new DuelDeck(Collections.nCopies(40, HORSEMAN.id()), List.of()), 0, 0);
        s.markAbsent(alice);                                              // Alice (joueur du tour) se déconnecte
        assertTrue(s.isAbsent(alice));
        long t = 0;
        for (int i = 0; i < 10; i++) { t += 100_000; assertTrue(s.tick(t).isEmpty(), "personne ne joue à sa place"); }
        assertFalse(s.isClosed());
        int seqBefore = s.seq();

        List<Outbound> back = overTheWire(s.resync(alice, t));
        assertFalse(s.isAbsent(alice));
        assertEquals(0, sentTo(back, alice, Message.DuelOpened.class).getFirst().seat());
        DuelSnapshot snap = sentTo(back, alice, DuelSnapshot.class).getFirst();
        assertEquals(seqBefore, snap.seq());
        assertEquals(5, snap.view().cards().stream().filter(c -> c.zone() == com.ygocraft.engine.state.ZoneType.HAND
                && c.controller() == 0 && !c.hidden()).count(), "sa main lui est de nouveau visible");
        assertEquals(PromptKind.OPEN, sentTo(back, alice, DuelPrompt.class).getFirst().kind());
        assertTrue(s.resync(bob, t).size() == 3 && s.resync(watcher, t).isEmpty(), "seuls les duellistes peuvent se resynchroniser");
        assertTrue(s.tick(t + 10).isEmpty(), "le délai repart de zéro à son retour");
    }
    @Test
    void timeoutPassesAutomaticallyThenForfeitsAfterThreeStrikes() {
        DuelSession s = newSession();
        s.start(new DuelDeck(Collections.nCopies(40, HORSEMAN.id()), List.of()),
                new DuelDeck(Collections.nCopies(40, HORSEMAN.id()), List.of()), 0, 0);
        int handUid = s.engine().state().player(0).hand().getFirst().uid;
        s.handle(alice, new DuelActionMsg("d1", s.seq(), new Action.NormalSummon(handUid, List.of())), 0);
        assertTrue(s.tick(100).isEmpty(), "pas encore expiré");
        s.tick(DuelSession.Timeouts.STANDARD.responseTicks() + 1);          // Bob ne répond pas → Passer
        assertEquals(0, s.engine().state().priorityPlayer());
        assertFalse(s.isClosed());

        // Plus personne ne joue : Alice (1 délai) finit son tour, Bob cumule 3 délais (1 + 2) → Bob abandonne.
        long t = 1_000_000;
        for (int i = 0; i < 10 && !s.isClosed(); i++) { t += 10_000; s.tick(t); }
        assertTrue(s.isClosed(), "3 délais dépassés → abandon");
        assertEquals(0, s.engine().state().winner());
        assertEquals("surrender", s.engine().state().endReason());
    }
}
