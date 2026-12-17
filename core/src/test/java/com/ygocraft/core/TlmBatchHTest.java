package com.ygocraft.core;

import com.ygocraft.engine.event.DuelEvent;
import com.ygocraft.engine.phase.Phase;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** TLM, lot H : Grave Lure, Pikeru's Second Sight. */
class TlmBatchHTest {

    @Test
    void graveLureSendsTheShownCardWhenDrawn() {
        RealDuel d = new RealDuel();
        d.advanceTo(1, Phase.MAIN1);
        d.activate(0, d.setCard("Grave Lure", 0));
        d.settle();
        int lure = d.events(DuelEvent.CardRevealed.class).getLast().uid();
        CardInstance c = d.e.state().card(lure);
        assertEquals(ZoneType.DECK, c.zone());
        d.e.state().reorderDeckTop(1, List.of(c));                        // le mélange l'a placée ailleurs : on la remet dessus
        d.advanceTo(2, Phase.MAIN1);
        assertEquals(ZoneType.GRAVEYARD, d.e.state().card(lure).zone());
        d.advanceTo(4, Phase.MAIN1);
        assertEquals(5 + 1, d.handSize(1), "les autres pioches restent en main");
    }

    @Test
    void pikerusSecondSightShowsDrawsUntilTheSecondOpponentEndPhase() {
        RealDuel d = new RealDuel();
        d.advanceTo(3, Phase.MAIN1);
        d.activate(0, d.setCard("Pikeru's Second Sight", 0));
        d.settle();
        d.advanceTo(9, Phase.MAIN1);
        List<Integer> shownTurns = d.log.stream().filter(e -> e instanceof DuelEvent.CardRevealed r && r.player() == 1)
                .map(e -> 0).toList();
        assertEquals(2, shownTurns.size(), "pioches des tours 4 et 6, pas 8");
    }
}
