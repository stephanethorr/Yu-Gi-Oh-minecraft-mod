package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.decision.PendingDecision;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;

import java.util.Arrays;
import java.util.List;

/** Raccourcis des tests du lot E (orcs) : monstres Xyz déjà en jeu avec leurs Matériels. */
final class OrcsEKit {
    private OrcsEKit() {}

    static RealDuel main() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        return d;
    }

    /** Xyz face recto en Attaque avec {@code materials} Matériels (des Beaver Warrior, sauf noms donnés). */
    static CardInstance xyz(RealDuel d, String name, int p, int materials, String... unitNames) {
        CardInstance x = d.monster(name, p);
        x.markProperlySummoned();
        for (int i = 0; i < materials; i++) {
            CardInstance u = d.hand(i < unitNames.length ? unitNames[i] : "Beaver Warrior", p);
            d.e.state().moveCard(u, ZoneType.OVERLAY, p, x.uid);
        }
        return x;
    }

    /** Invocation Xyz par la procédure, position d'Attaque ; les fenêtres et déclencheurs restent ouverts. */
    static void summonXyz(RealDuel d, int p, CardInstance x, CardInstance... mats) {
        d.ok(p, new Action.ProcedureSummon(x.uid, Arrays.stream(mats).map(m -> m.uid).toList(), Action.ANY_ZONE));
        if (d.decision() instanceof PendingDecision.SelectCards s) d.ok(s.player(), new Action.Select(List.of(0)));
    }

    static int units(RealDuel d, CardInstance x) { return d.e.state().card(x.uid).overlayUnits().size(); }
}
