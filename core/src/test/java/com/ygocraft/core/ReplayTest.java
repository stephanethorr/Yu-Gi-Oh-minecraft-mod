package com.ygocraft.core;

import com.ygocraft.core.duel.BotDifficulty;
import com.ygocraft.core.duel.DuelBot;
import com.ygocraft.core.duel.DuelSession;
import com.ygocraft.core.duel.TestDecks;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.ProtocolException;
import com.ygocraft.core.replay.FavoriteReplay;
import com.ygocraft.core.replay.Replay;
import com.ygocraft.core.replay.ReplayOp;
import com.ygocraft.core.replay.ReplayPlayer;
import com.ygocraft.core.replay.ReplayStore;
import com.ygocraft.core.replay.ReplayViews;
import com.ygocraft.engine.DuelConfig;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ReplayTest {
    record Recorded(Replay replay, List<DuelView> live) {}

    /** Un duel bot contre bot à travers {@link DuelSession} ; garde les vues réellement envoyées au camp {@code viewer}. */
    static Recorded record(long seed, int viewer) {
        SplittableRandom rng = new SplittableRandom(seed);
        UUID[] players = {UUID.randomUUID(), UUID.randomUUID()};
        var engine = new DuelEngine(RealDuel.catalog(), RealDuel.scripts(), DuelConfig.STANDARD, seed);
        var session = new DuelSession("d", players[0], players[1], List.of("A", "B"), engine, DuelSession.Timeouts.STANDARD);
        session.setAutoPassWhenNoResponse(seed % 2 == 0);
        List<DuelView> live = new ArrayList<>();
        var out = session.start(TestDecks.random(RealDuel.catalog(), RealDuel.scripts(), rng),
                TestDecks.random(RealDuel.catalog(), RealDuel.scripts(), rng), 0, 0);
        DuelBot[] bots = {new DuelBot(BotDifficulty.CONFIRMED, seed), new DuelBot(BotDifficulty.CONFIRMED, seed + 1)};
        long now = 0;
        for (int i = 0; ; i++) {
            for (var o : out)
                if (o.to().equals(players[viewer]) && o.message() instanceof Message.DuelSnapshot s) live.add(s.view());
            if (session.isClosed() || i > 600) break;
            int p = engine.pendingDecision().player();
            out = session.handle(players[p], new Message.DuelActionMsg("d", session.seq(), bots[p].choose(engine, p)), now);
            if (out.size() == 1 && out.getFirst().message() instanceof Message.ActionRejected) out = session.tick(now += 100_000);
        }
        return new Recorded(session.replay(viewer, "1.0", 1000 + seed, seed, DuelConfig.STANDARD), live);
    }

    /** Ce que le direct montrait : sans la main ni l'Extra Deck face verso de l'adversaire. */
    private static DuelView asLive(DuelView v, int me) {
        DuelView h = ReplayViews.hide(v, me, true, false);
        return new DuelView(h.viewer(), h.turnNumber(), h.turnPlayer(), h.phase(), h.lifePoints(), h.handSizes(), h.deckSizes(),
                h.extraSizes(), h.cards().stream().filter(c -> !(c.controller() != me && c.zone() == ZoneType.EXTRA_DECK && !c.faceUp()))
                .toList(), h.chain(), h.markers(), h.activeSeats(), h.partnerHandSizes());
    }

    private static <T> List<T> distinctRuns(List<T> in) {
        List<T> out = new ArrayList<>();
        for (T t : in) if (out.isEmpty() || !out.getLast().equals(t)) out.add(t);
        return out;
    }

    @Test
    void replayShowsExactlyWhatThePlayerSaw() {
        for (long seed = 1; seed <= 12; seed++) {
            int viewer = (int) (seed / 2 % 2);
            Recorded r = record(seed, viewer);
            var result = ReplayPlayer.play(r.replay(), RealDuel.catalog(), RealDuel.scripts());
            assertFalse(result.diverged(), "graine " + seed);
            List<DuelView> replayed = distinctRuns(result.frames().stream().map(x -> asLive(x.view(), viewer)).toList());
            List<DuelView> live = distinctRuns(r.live().stream().map(x -> asLive(x, viewer)).toList());
            assertEquals(live.getLast(), replayed.getLast(), "graine " + seed);
            if (seed % 2 == 1) assertEquals(live, replayed, "graine " + seed);
            else {                                                  // passes automatiques : la relecture en montre les étapes
                int at = 0;
                for (DuelView v : replayed) if (at < live.size() && live.get(at).equals(v)) at++;
                assertEquals(live.size(), at, "graine " + seed);
            }
            // en relecture les deux mains sont connues ; les cartes adverses posées face verso ne le sont pas
            DuelView first = result.frames().getFirst().view();
            assertTrue(first.cards().stream().filter(c -> c.zone() == ZoneType.HAND).noneMatch(c -> c.hidden()));
            assertTrue(ReplayViews.hide(first, viewer, true, false).cards().stream()
                    .filter(c -> c.zone() == ZoneType.HAND).allMatch(c -> c.hidden() == (c.controller() != viewer)));
            assertTrue(result.frames().stream().flatMap(x -> x.view().cards().stream()).filter(c -> c.controller() != viewer
                    && c.zone().isOnField() && !c.faceUp()).allMatch(c -> c.hidden()));
            assertTrue(result.frames().stream().allMatch(f -> f.view().viewer() == viewer));
        }
    }

    @Test
    void aDivergingReplayStopsCleanly() {
        Replay r = record(3, 0).replay();
        int whole = ReplayPlayer.play(r, RealDuel.catalog(), RealDuel.scripts()).frames().size();
        List<Replay.Step> steps = new ArrayList<>(r.steps());
        int middle = steps.size() / 2;
        steps.set(middle, new Replay.Step(steps.get(middle).player(), new Action.Surrender(), steps.get(middle).check()));
        var broken = new Replay(r.modVersion(), r.savedAt(), 0, r.seed(), r.startingLp(), r.startingHand(), r.firstPlayer(),
                r.names(), r.memberNames(), r.decks(), steps, r.winner(), r.turns());
        var result = ReplayPlayer.play(broken, RealDuel.catalog(), RealDuel.scripts());
        assertTrue(result.diverged());
        assertTrue(result.frames().size() > 0 && result.frames().size() < whole);
        assertTrue(ReplayPlayer.play(r, id -> java.util.Optional.empty(), RealDuel.scripts()).diverged(), "carte disparue");
    }

    @Test
    void storeKeepsTheLatestOnesAndRoundTrips(@TempDir Path dir) throws IOException {
        var store = new ReplayStore(dir);
        UUID player = UUID.randomUUID();
        Replay r = record(4, 1).replay();
        for (int i = 0; i < ReplayStore.MAX + 3; i++)
            store.save(player, new Replay(r.modVersion(), i, r.viewer(), r.seed(), r.startingLp(), r.startingHand(), r.firstPlayer(),
                    r.names(), r.memberNames(), r.decks(), r.steps(), r.winner(), r.turns()));
        var list = store.list(player);
        assertEquals(ReplayStore.MAX, list.size());
        assertEquals(ReplayStore.MAX + 2, list.getFirst().id());
        assertEquals(r.steps(), store.load(player, list.getFirst().id()).orElseThrow().steps());
        assertEquals(r.decks(), list.getFirst().replay().decks());
        assertTrue(store.load(player, 999).isEmpty());
    }

    @Test
    void favoriteKeepsOnlyWhatThePlayerSaw() {
        Recorded r = record(5, 0);
        var frames = ReplayPlayer.play(r.replay(), RealDuel.catalog(), RealDuel.scripts()).frames();
        List<Message.DuelSnapshot> snapshots = new ArrayList<>();
        for (int i = 0; i < frames.size(); i++)
            snapshots.add(new Message.DuelSnapshot("replay:1", i, frames.get(i).view(), frames.get(i).events()));
        var favorite = new FavoriteReplay(42, new Message.DuelOpened("replay:1", -2, List.of("A", "B")), snapshots);
        assertEquals(favorite, FavoriteReplay.decode(favorite.encode()));
        assertThrows(ProtocolException.class, () -> FavoriteReplay.decode(new byte[]{1, 2, 3}));
    }

    @Test
    void tagDuelsReplayToo() {
        for (long seed = 20; seed < 24; seed++) {
            SplittableRandom rng = new SplittableRandom(seed);
            List<UUID> a = List.of(UUID.randomUUID(), UUID.randomUUID()), b = List.of(UUID.randomUUID(), UUID.randomUUID());
            var engine = new DuelEngine(RealDuel.catalog(), RealDuel.scripts(), DuelConfig.STANDARD, seed);
            var session = new DuelSession("t", a, b, List.of("A", "B", "C", "D"), engine, DuelSession.Timeouts.STANDARD);
            java.util.function.Supplier<com.ygocraft.engine.DuelDeck> deck =
                    () -> TestDecks.random(RealDuel.catalog(), RealDuel.scripts(), rng);
            session.startTag(List.of(deck.get(), deck.get()), List.of(deck.get(), deck.get()), 0, 0);
            var bot = new DuelBot(BotDifficulty.CONFIRMED, seed);
            long now = 0;
            for (int i = 0; i < 500 && !session.isClosed(); i++) {
                int p = engine.pendingDecision().player();
                var out = session.handle(session.activeMember(p), new Message.DuelActionMsg("t", session.seq(), bot.choose(engine, p)), now);
                if (out.size() == 1 && out.getFirst().message() instanceof Message.ActionRejected) session.tick(now += 100_000);
            }
            for (int viewer = 0; viewer < 2; viewer++) {
                var replay = session.replay(viewer, "1.0", seed, seed, DuelConfig.STANDARD);
                var result = ReplayPlayer.play(replay, RealDuel.catalog(), RealDuel.scripts());
                assertFalse(result.diverged(), "graine " + seed);
                assertEquals(asLive(engine.viewFor(viewer), viewer), asLive(result.frames().getLast().view(), viewer), "graine " + seed);
            }
        }
    }

    @Test
    void controlsStayInBounds() {
        List<Integer> turns = List.of(1, 1, 2, 2, 3);
        assertEquals(0, ReplayOp.target(ReplayOp.PREVIOUS, 0, turns));
        assertEquals(4, ReplayOp.target(ReplayOp.NEXT, 4, turns));
        assertEquals(2, ReplayOp.target(ReplayOp.NEXT_TURN, 0, turns));
        assertEquals(4, ReplayOp.target(ReplayOp.NEXT_TURN, 3, turns));
        assertEquals(0, ReplayOp.target(ReplayOp.START, 3, turns));
        assertEquals(0, ReplayOp.target(ReplayOp.BACK_MANY, 3, turns));
        assertEquals(4, ReplayOp.target(ReplayOp.FORWARD_MANY, 1, turns));
    }
}
