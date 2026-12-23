package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.List;

/** Aides des tests PTDN. */
final class PtdnTestSupport {
    private PtdnTestSupport() {}

    static RealDuel main() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        return d;
    }

    static boolean procedure(RealDuel d, CardInstance c) {
        return d.submit(0, new Action.ProcedureSummon(c.uid, List.of(), Action.ANY_ZONE)).accepted();
    }

    static void normal(RealDuel d, CardInstance c, CardInstance... tributes) {
        d.ok(d.e.state().turnPlayer(), new Action.NormalSummon(c.uid, java.util.Arrays.stream(tributes).map(t -> t.uid).toList()));
    }

    static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    static CardInstance get(RealDuel d, CardInstance c) { return d.e.state().card(c.uid); }

    static void attack(RealDuel d, int p, CardInstance a, CardInstance target) {
        d.ok(p, new Action.DeclareAttack(a.uid, target == null ? Action.DeclareAttack.DIRECT : target.uid));
    }

    static CardInstance def(RealDuel d, String name, int p) { return d.monster(name, p, BattlePosition.FACE_UP_DEFENSE); }
}
