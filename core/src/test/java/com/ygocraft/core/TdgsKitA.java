package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.state.CardInstance;

import java.util.Arrays;
import java.util.List;

/** Répond à toutes les questions d'une résolution : les cartes voulues quand elles sont proposées, sinon le 1er choix. */
final class TdgsKitA {
    private TdgsKitA() {}

    static void answer(RealDuel d, CardInstance... wanted) {
        List<Integer> uids = Arrays.stream(wanted).map(c -> c.uid).toList();
        for (int i = 0; i < 40; i++) {
            if (d.decision() instanceof PendingDecision.RespondWindow w) d.ok(w.player(), new Action.Pass());
            else if (d.decision() instanceof PendingDecision.SelectCards q) {
                var chosen = q.candidates().stream().filter(uids::contains).limit(q.max()).toList();
                d.ok(q.player(), new Action.Select(chosen.size() < Math.max(1, q.min()) ? q.candidates().subList(0, q.min()) : chosen));
            } else return;
        }
    }
}
