package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Audit 5 : un « You can Special Summon this card by … » reste Invocable Normalement. */
class AuditFiveClientTest {

    /** Ces cartes se disaient « jamais Invocables Normalement » à tort. */
    @Test
    void optionalProceduresKeepTheNormalSummon() {
        for (String name : new String[]{"Dark Grepher", "Spell Striker", "Alien Overlord", "Master Hyperion", "Izanagi"}) {
            RealDuel d = new RealDuel();
            CardInstance c = d.hand(name, 0);
            assertTrue(d.e.viewFor(0).markersOf(c.uid).stream().anyMatch(m -> m.key().equals(DuelView.Marker.PROCEDURE)), name);
        }
        RealDuel d = new RealDuel();
        CardInstance grepher = d.hand("Dark Grepher", 0);
        d.ok(0, new com.ygocraft.engine.action.Action.NormalSummon(grepher.uid, List.of(), com.ygocraft.engine.action.Action.ANY_ZONE));
    }
}
