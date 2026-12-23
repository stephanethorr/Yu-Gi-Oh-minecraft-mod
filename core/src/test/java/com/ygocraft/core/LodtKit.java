package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Aides des tests LODT. */
final class LodtKit {
    private LodtKit() {}

    static CardInstance at(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    static ZoneType zone(RealDuel d, CardInstance c) { return at(d, c).zone(); }

    /** Magie/Piège déjà face recto. */
    static CardInstance active(RealDuel d, String name, int p) {
        CardInstance c = d.setCard(name, p);
        c.setFaceUp(true);
        return c;
    }

    static CardInstance field(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.FIELD_ZONE, p, 0);
        c.setFaceUp(true);
        c.setTurnPlaced(0);
        return c;
    }

    static CardInstance banished(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.BANISHED, p, -1);
        c.setFaceUp(true);
        return c;
    }

    static CardInstance top(RealDuel d, String name, int p) {
        CardInstance c = d.hand(name, p);
        d.e.state().moveCard(c, ZoneType.DECK, p, 0);
        return c;
    }

    static boolean trySummon(RealDuel d, int p, CardInstance c, CardInstance... tributes) {
        return d.submit(p, new Action.NormalSummon(c.uid, Arrays.stream(tributes).map(t -> t.uid).toList(), Action.ANY_ZONE)).accepted();
    }

    static void summon(RealDuel d, CardInstance c, CardInstance... tributes) {
        assertTrue(trySummon(d, 0, c, tributes), "Invocation refusée : " + c);
    }

    /** Passe et règle tout jusqu'à la prochaine question (les fenêtres sont passées). */
    static PendingDecision.SelectCards question(RealDuel d) {
        for (int i = 0; i < 60; i++) {
            if (d.decision() instanceof PendingDecision.SelectCards s) return s;
            d.settleOneForTest();
        }
        return fail("aucune question : " + d.decision());
    }

    static void pick(RealDuel d, CardInstance... cards) {
        PendingDecision.SelectCards s = question(d);
        d.ok(s.player(), new Action.Select(Arrays.stream(cards).map(c -> c.uid).toList()));
    }

    static void option(RealDuel d, String key) {
        PendingDecision.SelectCards s = question(d);
        int i = s.optionKeys().indexOf(key);
        assertTrue(i >= 0, "option " + key + " absente de " + s.optionKeys() + " " + s.promptKey());
        d.ok(s.player(), new Action.Select(List.of(i)));
    }

    static void attack(RealDuel d, int p, CardInstance a, CardInstance t) {
        d.ok(p, new Action.DeclareAttack(a.uid, t == null ? Action.DeclareAttack.DIRECT : t.uid));
    }

    static void procedure(RealDuel d, CardInstance c, CardInstance... mats) {
        d.ok(0, new Action.ProcedureSummon(c.uid, Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE));
    }

    static void toEnd(RealDuel d, int turn) {
        d.advanceTo(turn, Phase.END);
        d.settle();
    }

    static BattlePosition position(RealDuel d, CardInstance c) { return at(d, c).position(); }
}
