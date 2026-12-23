package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.effect.EffectContext;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Aides communes aux tests de GLAS. */
final class GlasHelp {
    private GlasHelp() {}

    /** Le joueur 0 attaque {@code target} (null = direct) et tout est réglé. */
    static void attack(RealDuel d, int p, CardInstance attacker, CardInstance target) {
        d.ok(p, new Action.DeclareAttack(attacker.uid, target == null ? Action.DeclareAttack.DIRECT : target.uid));
        d.settle();
    }

    static void select(RealDuel d, CardInstance... cards) {
        var q = assertInstanceOf(PendingDecision.SelectCards.class, d.decision());
        d.ok(q.player(), new Action.Select(Arrays.stream(cards).map(c -> c.uid).toList()));
    }

    static void summon(RealDuel d, int p, CardInstance c, CardInstance... tributes) {
        d.ok(p, new Action.NormalSummon(c.uid, Arrays.stream(tributes).map(t -> t.uid).toList(), Action.ANY_ZONE));
    }

    static ZoneType zone(RealDuel d, CardInstance c) { return d.e.state().card(c.uid).zone(); }

    static int counter(RealDuel d, CardInstance c, String key) {
        return d.e.viewFor(0).markersOf(c.uid).stream().filter(m -> m.key().equals(key)).mapToInt(m -> m.value()).sum();
    }

    static int fog(RealDuel d, CardInstance c) { return counter(d, c, EffectContext.FOG_COUNTER); }

    static boolean inZone(RealDuel d, int p, ZoneType z, String name) {
        return !d.where(p, z, c -> c.data.name().equals(name)).isEmpty();
    }

    static List<CardInstance> named(RealDuel d, int p, ZoneType z, String name) { return d.where(p, z, c -> c.data.name().equals(name)); }
}
