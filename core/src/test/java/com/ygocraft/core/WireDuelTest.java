package com.ygocraft.core;

import com.ygocraft.core.duel.DuelSession;
import com.ygocraft.core.duel.DuelSession.Outbound;
import com.ygocraft.core.protocol.Message;
import com.ygocraft.core.protocol.Message.DuelActionMsg;
import com.ygocraft.core.protocol.Message.DuelPrompt;
import com.ygocraft.core.protocol.Message.DuelSnapshot;
import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.core.protocol.ProtocolCodec;
import com.ygocraft.engine.DuelConfig;
import com.ygocraft.engine.DuelEngine;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.CardView;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Les 7 cartes LON signalées, jouées DE BOUT EN BOUT comme dans le mod : chaque message serveur → client passe par le
 * codec réseau, et chaque joueur ne décide qu'avec ce que son client reçoit (sa vue {@link DuelView} et son invite
 * {@link DuelPrompt}) — exactement ce dont l'écran de duel dispose. Joué avec et sans l'option serveur « passer
 * automatiquement quand on n'a aucune réponse ».
 */
class WireDuelTest {

    /** Un duel vu depuis les deux clients. */
    static final class Wire {
        final UUID[] seats = {UUID.randomUUID(), UUID.randomUUID()};
        final DuelEngine engine = new DuelEngine(RealDuel.catalog(), RealDuel.scripts(), DuelConfig.STANDARD, 7L);
        final DuelSession session = new DuelSession("wire", seats[0], seats[1], List.of("A", "B"), engine, DuelSession.Timeouts.STANDARD);
        final RealDuel setup;
        final DuelView[] view = new DuelView[2];
        final DuelPrompt[] prompt = new DuelPrompt[2];
        final List<List<DuelEvent>> events = List.of(new ArrayList<>(), new ArrayList<>());
        long tick = 1;

        Wire(boolean autoPass) {
            session.setAutoPassWhenNoResponse(autoPass);
            receive(session.start(RealDuel.fillerDeck(), RealDuel.fillerDeck(), 0, 0));
            setup = new RealDuel(engine);
        }

        void receive(List<Outbound> out) {
            for (Outbound o : out) {
                Message.S2C m = (Message.S2C) ProtocolCodec.decode(ProtocolCodec.encode(o.message()));   // le réseau
                int seat = o.to().equals(seats[0]) ? 0 : 1;
                switch (m) {
                    case DuelSnapshot snap -> { view[seat] = snap.view(); events.get(seat).addAll(snap.events()); }
                    case DuelPrompt p -> prompt[seat] = p;
                    case Message.ActionRejected r -> fail("refusé par le serveur : " + r.errorKey());
                    default -> {}
                }
            }
        }

        /** Après une mise en place directe sur le moteur : les clients demandent l'état (comme une reconnexion). */
        void refresh() {
            for (int s = 0; s < 2; s++) receive(session.resync(seats[s], tick++));
        }

        void send(int seat, Action a) {
            assertNotEquals(PromptKind.WAIT, prompt[seat].kind(), "ce client n'a pas la main");
            receive(session.handle(seats[seat], new DuelActionMsg("wire", prompt[seat].seq(), a), tick++));
        }

        int acting() { return prompt[0].kind() != PromptKind.WAIT ? 0 : 1; }

        // ---------------- ce que voit le client

        CardView seen(int seat, int uid) {
            return view[seat].cards().stream().filter(c -> c.uid() == uid).findFirst().orElseThrow(() -> new AssertionError("carte absente de la vue"));
        }

        ActivatableEffect offered(int seat, int uid) {
            return prompt[seat].activatable().stream().filter(a -> a.uid() == uid).findFirst()
                    .orElseThrow(() -> new AssertionError("le client " + seat + " ne voit pas d'effet pour " + engine.state().card(uid)
                            + " ; invite " + prompt[seat]));
        }

        boolean isOffered(int seat, int uid) {
            return prompt[seat].kind() != PromptKind.WAIT && prompt[seat].activatable().stream().anyMatch(a -> a.uid() == uid);
        }

        void activate(int seat, CardInstance c, CardInstance... targets) {
            ActivatableEffect a = offered(seat, c.uid);
            List<Integer> uids = Arrays.stream(targets).map(t -> t.uid).toList();
            for (int u : uids) {
                assertTrue(a.targetCandidates().contains(u), "cible non surlignée");
                assertFalse(seen(seat, u).hidden() && seen(seat, u).zone() == ZoneType.GRAVEYARD, "cible du Cimetière visible");
            }
            send(seat, new Action.Activate(c.uid, a.effectKey(), uids));
        }

        /** Réponses neutres (passer, déclencheurs obligatoires, choix minimaux) jusqu'à une invite OPEN. */
        void settle() {
            for (int i = 0; i < 200; i++) {
                int s = acting();
                DuelPrompt p = prompt[s];
                switch (p.kind()) {
                    case OPEN, OVER -> { return; }
                    case RESPOND -> send(s, new Action.Pass());
                    case TRIGGER -> {
                        if (p.optional()) send(s, new Action.Pass());
                        else {
                            ActivatableEffect t = p.activatable().getFirst();
                            send(s, new Action.Activate(t.uid(), t.effectKey(), t.targetCandidates().subList(0, t.minTargets())));
                        }
                    }
                    case SELECT -> send(s, new Action.Select(p.activatable().subList(0, p.activatable().getFirst().minTargets())
                            .stream().map(ActivatableEffect::uid).toList()));
                    case DISCARD -> send(s, new Action.Discard(p.activatable().subList(0, p.activatable().getFirst().minTargets())
                            .stream().map(ActivatableEffect::uid).toList()));
                    case WAIT -> fail("aucun client n'a la main");
                }
            }
            fail("ne se stabilise pas");
        }

        /** Le joueur du tour passe de phase en phase jusqu'à cette phase de ce tour (phases lues dans la vue du client). */
        void advanceTo(int turn, String phase) {
            for (int i = 0; i < 400; i++) {
                if (view[0].turnNumber() == turn && view[0].phase().split("/")[0].equals(phase) && prompt[view[0].turnPlayer()].kind() == PromptKind.OPEN) return;
                int s = acting();
                if (prompt[s].kind() == PromptKind.OPEN) send(s, new Action.NextPhase());
                else settle();
            }
            fail("tour " + turn + " " + phase + " jamais atteint");
        }

        <T extends DuelEvent> List<T> seenEvents(int seat, Class<T> type) {
            return events.get(seat).stream().filter(type::isInstance).map(type::cast).toList();
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void synchroSummonOverTheWire(boolean autoPass) {
        Wire w = new Wire(autoPass);
        CardInstance tuner = w.setup.monster("Frequency Magician", 0), beaver = w.setup.monster("Beaver Warrior", 0);
        CardInstance gaia = w.engine.state().createCard(RealDuel.card("Gaia Knight, the Force of Earth"), 0, ZoneType.EXTRA_DECK);
        w.refresh();
        assertTrue(w.view[1].cards().stream().noneMatch(c -> c.uid() == gaia.uid), "Extra Deck absent de la vue adverse");
        w.send(0, new Action.ProcedureSummon(gaia.uid, List.of(tuner.uid, beaver.uid), Action.ANY_ZONE));
        w.send(0, new Action.Select(List.of(0)));
        w.settle();
        assertEquals(ZoneType.MONSTER_ZONE, w.seen(1, gaia.uid).zone());
        assertFalse(w.seen(1, gaia.uid).hidden());
        assertTrue(w.seenEvents(1, DuelEvent.Summoned.class).stream().anyMatch(e -> e.type() == com.ygocraft.engine.summon.SummonType.SYNCHRO));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void emperorsHolidayOverTheWire(boolean autoPass) {
        Wire w = new Wire(autoPass);
        CardInstance beaver = w.setup.monster("Beaver Warrior", 0);
        CardInstance axe = w.setup.hand("Axe of Despair", 0);
        CardInstance holiday = w.setup.setCard("The Emperor's Holiday", 1);
        w.refresh();
        w.activate(0, axe, beaver);
        w.settle();
        assertEquals(2200, w.seen(1, beaver.uid).atk());
        w.advanceTo(2, "MAIN1");
        w.activate(1, holiday);
        w.settle();
        for (int s = 0; s < 2; s++) {
            assertEquals(1200, w.seen(s, beaver.uid).atk(), "ATK vue par le client " + s);
            assertTrue(w.seen(s, holiday.uid).faceUp());
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void fairyGuardianOverTheWire(boolean autoPass) {
        Wire w = new Wire(autoPass);
        CardInstance guardian = w.setup.monster("Fairy Guardian", 0);
        CardInstance mst = w.setup.setCard("Mystical Space Typhoon", 1);
        CardInstance messenger = w.setup.hand("Messenger of Peace", 0);
        w.refresh();
        w.advanceTo(3, "MAIN1");
        w.activate(0, messenger);
        assertEquals(PromptKind.RESPOND, w.prompt[1].kind(), "l'adversaire peut répondre (il a un Typhon Posé)");
        w.activate(1, mst, messenger);
        w.settle();
        assertEquals(ZoneType.GRAVEYARD, w.seen(0, messenger.uid).zone());
        assertFalse(w.seen(0, messenger.uid).hidden(), "Magie visible dans le Cimetière");
        ActivatableEffect recall = w.offered(0, guardian.uid);
        assertEquals(List.of(messenger.uid), recall.targetCandidates(), "le client surligne la Magie du Cimetière");
        w.activate(0, guardian, messenger);
        w.settle();
        assertTrue(w.view[0].cards().stream().noneMatch(c -> c.uid() == messenger.uid), "retournée dans le Deck : plus visible");
        assertEquals(ZoneType.DECK, messenger.zone());
        assertEquals(ZoneType.GRAVEYARD, w.seen(1, guardian.uid).zone());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void jamDefenderOverTheWire(boolean autoPass) {
        Wire w = new Wire(autoPass);
        CardInstance defender = w.setup.setCard("Jam Defender", 0);
        CardInstance jam = w.setup.monster("Revival Jam", 0, BattlePosition.FACE_UP_DEFENSE);
        CardInstance beaver = w.setup.monster("Beaver Warrior", 0);
        CardInstance gaia = w.setup.monster("Gaia The Fierce Knight", 1);
        w.refresh();
        w.activate(0, defender);
        w.settle();
        w.advanceTo(2, "BATTLE");
        w.send(1, new Action.DeclareAttack(gaia.uid, beaver.uid));
        assertEquals(PromptKind.TRIGGER, w.prompt[0].kind(), "le client 0 reçoit l'invite de Jam Defender");
        assertTrue(w.prompt[0].optional());
        assertEquals(PromptKind.WAIT, w.prompt[1].kind());
        w.activate(0, defender, jam);
        w.settle();
        assertEquals(ZoneType.MONSTER_ZONE, w.seen(0, beaver.uid).zone());
        assertEquals(8000, w.view[0].lifePoints().get(0));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void blindDestructionOverTheWire(boolean autoPass) {
        Wire w = new Wire(autoPass);
        CardInstance blind = w.setup.setCard("Blind Destruction", 0);
        w.refresh();
        w.activate(0, blind);
        w.settle();
        w.advanceTo(3, "MAIN1");
        for (int s = 0; s < 2; s++)
            assertEquals(1, w.seenEvents(s, DuelEvent.DiceRolled.class).size(), "le dé est vu par le client " + s);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void ekibyoOverTheWire(boolean autoPass) {
        Wire w = new Wire(autoPass);
        CardInstance horse = w.setup.monster("Mystic Horseman", 1);
        CardInstance ekibyo = w.setup.hand("Ekibyo Drakmord", 0);
        w.refresh();
        w.activate(0, ekibyo, horse);
        w.settle();
        for (int s = 0; s < 2; s++)
            assertTrue(w.view[s].markersOf(ekibyo.uid).stream().anyMatch(m -> m.key().equals("shown_ekibyo_left") && m.value() == 2),
                    "le client " + s + " voit les 2 tours restants : " + w.view[s].markersOf(ekibyo.uid));
        w.advanceTo(5, "MAIN1");
        assertEquals(ZoneType.GRAVEYARD, w.seen(0, horse.uid).zone());
        assertEquals(ZoneType.HAND, w.seen(0, ekibyo.uid).zone());
        assertTrue(w.seen(1, ekibyo.uid).hidden(), "revenue dans la main : cachée à l'adversaire");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void baitDollOverTheWire(boolean autoPass) {
        Wire w = new Wire(autoPass);
        CardInstance dust = w.setup.setCard("Dust Tornado", 1);
        CardInstance mine = w.setup.setCard("Pot of Greed", 0);
        CardInstance doll = w.setup.hand("Bait Doll", 0);
        w.refresh();
        assertTrue(w.seen(0, dust.uid).hidden(), "carte Posée adverse cachée");
        w.activate(0, doll, dust);
        for (int i = 0; i < 10 && w.prompt[w.acting()].kind() == PromptKind.RESPOND; i++) w.send(w.acting(), new Action.Pass());
        assertEquals(PromptKind.SELECT, w.prompt[1].kind(), "le client 1 choisit la cible de son Piège forcé");
        w.send(1, new Action.Select(List.of(mine.uid)));
        w.settle();
        assertEquals(ZoneType.GRAVEYARD, w.seen(0, mine.uid).zone());
        assertEquals(ZoneType.GRAVEYARD, w.seen(0, dust.uid).zone());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void spiritEliminationOverTheWire(boolean autoPass) {
        Wire w = new Wire(autoPass);
        CardInstance bazoo = w.setup.monster("Bazoo the Soul-Eater", 0);
        CardInstance other = w.setup.monster("Mystic Horseman", 0);
        w.setup.grave("Beaver Warrior", 0);
        CardInstance elim = w.setup.hand("Spirit Elimination", 0);
        w.refresh();
        w.activate(0, elim);
        w.settle();
        w.activate(0, bazoo);
        for (int i = 0; i < 10 && w.prompt[w.acting()].kind() == PromptKind.RESPOND; i++) w.send(w.acting(), new Action.Pass());
        DuelPrompt p = w.prompt[0];
        assertEquals(PromptKind.SELECT, p.kind());
        assertEquals(List.of(other.uid), p.activatable().stream().map(ActivatableEffect::uid).toList());
        assertNotEquals("0", p.activatable().getFirst().effectKey(), "la carte proposée est montrée au client");
        w.send(0, new Action.Select(List.of(other.uid)));
        w.settle();
        assertEquals(ZoneType.BANISHED, w.seen(1, other.uid).zone());
        assertEquals(1900, w.seen(1, bazoo.uid).atk());
    }

    /** Protocole 27 : le Niveau actuel (A Legendary Ocean) et le dessus des Decks (Convulsion of Nature) passent le réseau. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void lodLevelsAndDeckTopsOverTheWire(boolean autoPass) {
        Wire w = new Wire(autoPass);
        CardInstance seadra = w.setup.hand("Spike Seadra", 0);
        CardInstance foeSeadra = w.setup.hand("Spike Seadra", 1);
        CardInstance ocean = w.setup.hand("A Legendary Ocean", 0);
        CardInstance convulsion = w.setup.hand("Convulsion of Nature", 0);
        w.refresh();
        w.activate(0, ocean);
        w.settle();
        w.activate(0, convulsion);
        w.settle();
        assertEquals(4, w.seen(0, seadra.uid).level(), "Niveau actuel reçu par le propriétaire");
        assertTrue(w.seen(0, foeSeadra.uid).hidden());
        assertEquals(0, w.seen(0, foeSeadra.uid).level(), "rien sur une carte cachée");
        for (int s = 0; s < 2; s++) {
            List<CardView> tops = w.view[s].cards().stream().filter(c -> c.zone() == ZoneType.DECK).toList();
            assertEquals(2, tops.size(), "le client " + s + " voit le dessus des deux Decks");
            assertTrue(tops.stream().noneMatch(CardView::hidden));
        }
        w.send(0, new Action.NormalSummon(seadra.uid, List.of()));          // Niveau 4 : sans Sacrifice
        w.settle();
        assertEquals(ZoneType.MONSTER_ZONE, w.seen(1, seadra.uid).zone());
    }
}
