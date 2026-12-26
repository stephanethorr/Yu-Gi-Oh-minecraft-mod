package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.card.CardData;
import com.ygocraft.engine.effect.EffectParts.RestrictionKind;
import com.ygocraft.engine.effect.EffectParts.SummonProcedure;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.DuelView;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Le bouton d'Invocation de l'écran suit le marqueur serveur : vérifié sur toutes les cartes à procédure du mod. */
class ProcedureButtonTest {

    private static Integer pick(RealDuel d, CardInstance c) {
        return d.e.viewFor(0).markersOf(c.uid).stream().filter(m -> m.key().equals(DuelView.Marker.PROCEDURE))
                .map(DuelView.Marker::value).findFirst().orElse(null);
    }

    @Test
    void everyProcedureCardHasItsButton() {
        List<String> wrong = new ArrayList<>();
        int checked = 0;
        for (CardData card : RealDuel.catalog().all()) {
            var script = RealDuel.scripts().get(card.id());
            if (script == null || !card.isMonster() || card.isExtraDeck()) continue;
            SummonProcedure p = script.effects().stream().map(e -> e.summonProcedure()).filter(x -> x != null).findFirst().orElse(null);
            if (p == null || p.materials() == null || RealDuel.scripts().declares(card.id(), RestrictionKind.PROCEDURE_ONLY_FROM_DECK)) continue;
            checked++;
            RealDuel d = new RealDuel();
            Integer hand = pick(d, d.hand(card.name(), 0));
            if (hand == null) wrong.add(card.name() + " : pas de bouton");
            // banishEach / sendingEach : le serveur demande les cartes, l'écran ne doit rien désigner
            else if (p.banishCount() > 0 && hand != DuelView.Marker.PICK_NOTHING) wrong.add(card.name() + " : désigne des monstres");
            if (RealDuel.scripts().declares(card.id(), RestrictionKind.PROCEDURE_ALSO_FROM_GRAVEYARD)
                    && pick(d, d.grave(card.name(), 0)) == null) wrong.add(card.name() + " : pas de bouton au Cimetière");
            if (card.text().contains("annot be Normal Summoned")) {          // l'écran cache ce bouton : le serveur aussi refuse
                RealDuel n = new RealDuel();
                for (int i = 0; i < 2; i++) n.monster("Beaver Warrior", 0);
                CardInstance c = n.hand(card.name(), 0);
                if (n.submit(0, new Action.NormalSummon(c.uid, List.of(), Action.ANY_ZONE)).accepted()) wrong.add(card.name() + " : Invocable Normalement");
            }
        }
        assertTrue(checked > 100, "cartes vues : " + checked);
        assertEquals(List.of(), wrong);
    }

    /** L'écran envoie une liste vide pour ces procédures : le serveur doit demander les cartes, pas refuser. */
    @Test
    void leyvatenAcceptsTheEmptyListOfTheScreen() {
        RealDuel d = TdgsKit.turn(3);
        CardInstance arma = d.grave("Dragunity Arma Leyvaten", 0);
        StblCTest.equipped(d, "Dragunity Phalanx", d.monster("Dragunity Dux", 0));
        assertEquals(DuelView.Marker.PICK_NOTHING, pick(d, arma));
        d.ok(0, new Action.ProcedureSummon(arma.uid, List.of(), Action.ANY_ZONE));
        d.settle();
        assertNotNull(d.onField(0, "Dragunity Arma Leyvaten"));
    }
}
