package com.ygocraft.core;

import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Audit de fidélité : PSV. */
class AuditPsvTest {

    /** « Activate this card by declaring … » : la déclaration est demandée avant que l'adversaire puisse répondre. */
    private static void declaresAtActivation(String card) {
        RealDuel d = new RealDuel();
        d.monster("Cannon Soldier", 0);
        CardInstance c = d.hand(card, 0);
        d.advanceTo(1, Phase.MAIN1);
        CardInstance[] targets = card.equals("7 Completed") ? new CardInstance[]{d.onField(0, "Cannon Soldier")} : new CardInstance[0];
        if (card.equals("DNA Surgery") || card.equals("The Regulation of Tribe")) {
            c = d.setCard(card, 0);
            d.advanceTo(3, Phase.MAIN1);
        }
        d.activate(0, c, targets);
        assertTrue(d.decision().toString().contains("declare") || d.decision().toString().contains("seven_completed"), d.decision().toString());
    }

    @Test
    void declarationsAreMadeAtActivation() {
        for (String card : List.of("7 Completed", "DNA Surgery", "The Regulation of Tribe", "Prohibition")) declaresAtActivation(card);
    }

    @Test
    void chainDestructionShufflesTheSearchedDeck() {
        RealDuel d = new RealDuel();
        CardInstance trap = d.setCard("Chain Destruction", 1);
        CardInstance fish = d.hand("7 Colored Fish", 0);
        d.deck("7 Colored Fish", 0);
        d.advanceTo(1, Phase.MAIN1);
        List<Integer> before = d.e.state().player(0).deck().stream().filter(c -> !c.data.name().equals("7 Colored Fish")).map(c -> c.uid).toList();
        d.ok(0, new com.ygocraft.engine.action.Action.NormalSummon(fish.uid, List.of()));
        d.untilOffered(1, trap);
        d.activate(1, trap, d.e.state().card(fish.uid));
        d.settle();
        assertNotEquals(before, d.e.state().player(0).deck().stream().map(c -> c.uid).toList());
    }
}
