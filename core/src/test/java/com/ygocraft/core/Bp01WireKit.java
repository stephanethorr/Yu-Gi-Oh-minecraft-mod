package com.ygocraft.core;

import com.ygocraft.core.protocol.Message.DuelPrompt;
import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision.ActivatableEffect;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.ZoneType;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Un joueur de test : ne décide qu'avec ce que reçoit son client ({@link WireDuelTest.Wire}) ; mise en place sur le moteur. */
final class Bp01WireKit {
    final WireDuelTest.Wire w = new WireDuelTest.Wire(false);

    /** Main Phase 1 du tour {@code turn} (joueur 0 aux tours impairs), mains vides. */
    static Bp01WireKit turn(int turn) {
        Bp01WireKit k = new Bp01WireKit();
        for (int p = 0; p < 2; p++)
            for (CardInstance c : List.copyOf(k.w.engine.state().player(p).hand())) k.w.engine.state().moveCard(c, ZoneType.DECK, p, -1);
        k.w.refresh();
        k.w.advanceTo(turn, "MAIN1");
        for (int p = 0; p < 2; p++)
            for (CardInstance c : List.copyOf(k.w.engine.state().player(p).hand())) k.w.engine.state().moveCard(c, ZoneType.DECK, p, -1);
        k.w.refresh();
        return k;
    }

    // ---------------- mise en place (puis sync())

    CardInstance mon(String n, int p) { return w.setup.monster(n, p); }
    CardInstance mon(String n, int p, BattlePosition pos) { return w.setup.monster(n, p, pos); }
    CardInstance hand(String n, int p) { return w.setup.hand(n, p); }
    CardInstance grave(String n, int p) { return w.setup.grave(n, p); }
    CardInstance set(String n, int p) { return w.setup.setCard(n, p); }

    /** Carte posée sur le DESSUS du Deck (la prochaine piochée). */
    CardInstance top(String n, int p) {
        CardInstance c = w.setup.deck(n, p);
        w.engine.state().reorderDeckTop(p, List.of(c));
        return c;
    }

    CardInstance deck(String n, int p) { return w.setup.deck(n, p); }

    CardInstance face(String n, int p) {
        CardInstance c = set(n, p);
        c.setFaceUp(true);
        return c;
    }

    CardInstance extra(String n, int p) { return w.engine.state().createCard(RealDuel.card(n), p, ZoneType.EXTRA_DECK); }

    CardInstance xyz(String n, int p, String... units) {
        CardInstance x = w.setup.summonedMonster(n, p);
        for (String u : units) w.engine.state().moveCard(hand(u, p), ZoneType.OVERLAY, p, x.uid);
        return x;
    }

    void sync() { w.refresh(); }

    // ---------------- lecture

    CardInstance now(CardInstance c) { return w.engine.state().card(c.uid); }
    ZoneType zone(CardInstance c) { return now(c).zone(); }
    int atk(CardInstance c) { return w.seen(0, c.uid).atk(); }
    int lp(int p) { return w.view[0].lifePoints().get(p); }

    boolean offered(int p, CardInstance c) { return w.isOffered(p, c.uid); }

    boolean offered(int p, CardInstance c, String key) {
        return w.prompt[p].kind() != PromptKind.WAIT && w.prompt[p].activatable().stream().anyMatch(a -> a.uid() == c.uid && a.effectKey().equals(key));
    }

    boolean procedure(int p, CardInstance c) {
        return w.view[p].markersOf(c.uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE));
    }

    List<Integer> highlighted(int p, CardInstance c) { return w.offered(p, c.uid).targetCandidates(); }

    // ---------------- actions

    void act(int p, CardInstance c, CardInstance... targets) { act(p, c, null, targets); }

    void act(int p, CardInstance c, String key, CardInstance... targets) {
        ActivatableEffect a = w.prompt[p].activatable().stream().filter(x -> x.uid() == c.uid && (key == null || x.effectKey().equals(key)))
                .findFirst().orElseThrow(() -> new AssertionError("non proposé : " + w.engine.state().card(c.uid) + " " + w.prompt[p]));
        List<Integer> uids = Arrays.stream(targets).map(t -> t.uid).toList();
        for (int u : uids) assertTrue(a.targetCandidates().contains(u), "cible non surlignée : " + w.engine.state().card(u));
        w.send(p, new Action.Activate(c.uid, a.effectKey(), uids));
    }

    void send(int p, Action a) { w.send(p, a); }

    /** Passe les fenêtres de réponse, jusqu'à une autre invite. */
    DuelPrompt pass() {
        for (int i = 0; i < 40; i++) {
            DuelPrompt p = w.prompt[w.acting()];
            if (p.kind() == PromptKind.TRIGGER && !p.optional() && p.activatable().getFirst().maxTargets() == 0) {
                ActivatableEffect t = p.activatable().getFirst();                  // déclencheur obligatoire sans cible
                w.send(w.acting(), new Action.Activate(t.uid(), t.effectKey(), List.of()));
            } else if (p.kind() == PromptKind.RESPOND) w.send(w.acting(), new Action.Pass());
            else return p;
        }
        throw new AssertionError("fenêtres sans fin");
    }

    /** La question posée à {@code seat}, avec sa clé traduite en fr et en. */
    DuelPrompt question(int seat) {
        DuelPrompt p = pass();
        assertEquals(PromptKind.SELECT, w.prompt[seat].kind(), () -> "pas de question pour " + seat + " : " + w.prompt[w.acting()]);
        assertEquals(PromptKind.WAIT, w.prompt[1 - seat].kind());
        p = w.prompt[seat];
        Bp01WireFuzzTest.PROBLEMS.clear();
        Bp01WireFuzzTest.translated(p.trigger(), "question");
        for (ActivatableEffect e : p.activatable())
            if (e.effectKey().startsWith("opt:")) Bp01WireFuzzTest.translated(e.effectKey().substring(4), p.trigger());
        assertTrue(Bp01WireFuzzTest.PROBLEMS.isEmpty(), () -> Bp01WireFuzzTest.PROBLEMS.toString());
        return p;
    }

    void pick(int seat, CardInstance... cards) {
        DuelPrompt p = question(seat);
        List<Integer> uids = Arrays.stream(cards).map(c -> c.uid).toList();
        for (int u : uids) assertTrue(p.activatable().stream().anyMatch(a -> a.uid() == u), () -> "pas proposé au choix : " + w.engine.state().card(u) + " " + p);
        w.send(seat, new Action.Select(uids));
    }

    /** Choix d'option (bouton) n° {@code i}. */
    void option(int seat, int i) {
        DuelPrompt p = question(seat);
        assertTrue(p.activatable().getFirst().effectKey().startsWith("opt:"), p.toString());
        w.send(seat, new Action.Select(List.of(p.activatable().get(i).uid())));
    }

    /** Attend l'invite de déclencheur de {@code c} puis l'active. */
    void trigger(int p, CardInstance c, CardInstance... targets) {
        for (int i = 0; i < 40; i++) {
            int s = w.acting();
            DuelPrompt q = w.prompt[s];
            if (q.kind() == PromptKind.TRIGGER && q.activatable().getFirst().uid() == c.uid) {
                assertEquals(p, s, "invite au bon joueur");
                act(p, c, targets);
                return;
            }
            if (q.kind() == PromptKind.RESPOND || q.kind() == PromptKind.TRIGGER && q.optional()) w.send(s, new Action.Pass());
            else fail("déclencheur jamais proposé pour " + w.engine.state().card(c.uid) + " : " + q);
        }
        fail("déclencheur jamais proposé");
    }

    /** Passe et répond au minimum jusqu'à l'état ouvert ; aucun déclencheur de {@code c} ne doit être proposé. */
    void noTrigger(CardInstance c) {
        for (int i = 0; i < 40; i++) {
            int s = w.acting();
            DuelPrompt q = w.prompt[s];
            assertFalse(q.kind() == PromptKind.TRIGGER && q.activatable().getFirst().uid() == c.uid, "déclencheur inattendu");
            if (q.kind() == PromptKind.OPEN) return;
            if (q.kind() == PromptKind.RESPOND || q.kind() == PromptKind.TRIGGER && q.optional()) w.send(s, new Action.Pass());
            else { w.settle(); return; }
        }
    }

    void done() { w.settle(); }

    void battle(int turn) { w.advanceTo(turn, "BATTLE"); }

    void attack(CardInstance a, CardInstance t) {
        int p = w.view[0].turnPlayer();
        send(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    void normal(CardInstance c, CardInstance... tributes) {
        send(c.owner, new Action.NormalSummon(c.uid, Arrays.stream(tributes).map(t -> t.uid).toList(), Action.ANY_ZONE));
    }
}
