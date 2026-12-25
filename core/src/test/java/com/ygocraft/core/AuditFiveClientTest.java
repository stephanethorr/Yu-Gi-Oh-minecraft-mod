package com.ygocraft.core;

import com.ygocraft.engine.effect.EffectParts.SummonProcedure;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Audit 5 : l'écran ne devine plus les procédures d'Invocation d'après le texte, le serveur les lui dit
 * ({@code HAND_PROCEDURE}). Et un « You can Special Summon this card by … » reste Invocable Normalement.
 */
class AuditFiveClientTest {

    @Test
    void theServerTellsTheScreenHowEveryHandProcedureIsPlayed() throws Exception {
        List<String> wrong = new ArrayList<>();
        for (String line : Files.readAllLines(Path.of("../docs/worklists/audit-5.md"))) {
            if (!line.startsWith("- ")) continue;
            long id = Long.parseLong(line.split(" ")[1]);
            var script = RealDuel.scripts().get(id);
            if (script == null || RealDuel.catalog().get(id).isExtraDeck()) continue;
            SummonProcedure p = script.effects().stream().map(e -> e.summonProcedure()).filter(x -> x != null).findFirst().orElse(null);
            if (p == null) continue;
            String name = RealDuel.catalog().get(id).name();
            RealDuel d = new RealDuel();
            CardInstance c = d.hand(name, 0);
            Integer v = marker(d, c);
            if (v == null) { wrong.add(name + " : rien dit à l'écran"); continue; }
            String text = RealDuel.catalog().get(id).text().toLowerCase(java.util.Locale.ROOT);
            if (((v & DuelView.Marker.NOMI) != 0) != text.contains("cannot be normal summoned")) wrong.add(name + " : Invocation Normale");
            if (p != SummonProcedure.NONE && (v & DuelView.Marker.FROM_HAND) == 0) wrong.add(name + " : pas de bouton");
        }
        assertEquals(List.of(), wrong);
    }

    /** Ces cartes se disaient « jamais Invocables Normalement » à tort. */
    @Test
    void optionalProceduresKeepTheNormalSummon() {
        for (String name : new String[]{"Dark Grepher", "Spell Striker", "Alien Overlord", "Master Hyperion", "Izanagi"}) {
            RealDuel d = new RealDuel();
            Integer v = marker(d, d.hand(name, 0));
            assertNotNull(v, name);
            assertEquals(0, v & DuelView.Marker.NOMI, name);
        }
        RealDuel d = new RealDuel();
        CardInstance grepher = d.hand("Dark Grepher", 0);
        d.ok(0, new com.ygocraft.engine.action.Action.NormalSummon(grepher.uid, List.of(), com.ygocraft.engine.action.Action.ANY_ZONE));
    }

    private static Integer marker(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markersOf(c.uid).stream().filter(m -> m.key().equals(DuelView.Marker.HAND_PROCEDURE))
                .map(DuelView.Marker::value).findFirst().orElse(null);
    }
}
