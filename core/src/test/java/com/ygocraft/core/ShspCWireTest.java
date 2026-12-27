package com.ygocraft.core;

import com.ygocraft.engine.action.Action;
import com.ygocraft.engine.state.DuelView;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** SHSP lot C, vu du client : ce qui est proposé à l'écran (main ET Cimetière), les marqueurs, rien de caché. */
class ShspCWireTest {
    private static boolean marked(WireDuelTest.Wire w, int viewer, int uid, String kind) {
        return w.view[viewer].markersOf(uid).stream().anyMatch(m -> m.key().equals(kind));
    }

    @Test
    void forkAndCommanderAreOfferedFromHandToTheirOwnerOnly() {
        WireDuelTest.Wire w = new WireDuelTest.Wire(true);
        CardInstance fork = w.setup.hand("Malicevorous Fork", 0);
        w.setup.hand("Malicevorous Knife", 0);
        CardInstance commander = w.setup.hand("Archfiend Commander", 0);
        w.setup.monster("Archfiend Giant", 0);
        w.refresh();
        assertEquals("serve", w.offered(0, fork.uid).effectKey());
        assertTrue(marked(w, 0, commander.uid, DuelView.Marker.PROCEDURE), "bouton « Invoquer » de sa procédure");
        assertFalse(w.isOffered(1, fork.uid));
        assertTrue(w.seen(1, fork.uid).hidden());
        assertTrue(w.seen(1, commander.uid).hidden());
    }

    @Test
    void sorcererIsOfferedInTheGraveAndThenMarksTheVampireInHand() {
        WireDuelTest.Wire w = new WireDuelTest.Wire(true);
        CardInstance mage = w.setup.grave("Vampire Sorcerer", 0);
        CardInstance duke = w.setup.hand("Vampire Duke", 0);
        w.refresh();
        assertEquals("grave_coffin", w.offered(0, mage.uid).effectKey());
        assertFalse(w.isOffered(1, mage.uid));
        assertFalse(marked(w, 0, duke.uid, DuelView.Marker.NO_TRIBUTE));
        w.send(0, new Action.Activate(mage.uid, "grave_coffin", java.util.List.of()));
        w.setup.settle();
        w.refresh();
        assertTrue(marked(w, 0, duke.uid, DuelView.Marker.NO_TRIBUTE), "le Duc peut s'Invoquer sans Sacrifice : marqueur en main");
        assertFalse(marked(w, 1, duke.uid, DuelView.Marker.NO_TRIBUTE), "l'adversaire n'apprend rien sur la main");
    }

    @Test
    void takeoverAndBurstAreOfferedOnlyWhenUsable() {
        WireDuelTest.Wire w = new WireDuelTest.Wire(true);
        CardInstance takeover = w.setup.setCard("Vampire Takeover", 0);
        CardInstance burst = w.setup.setCard("Burst Rebirth", 0);
        w.setup.deck("Vampire Kingdom", 0);
        w.refresh();
        assertFalse(w.isOffered(0, takeover.uid));
        assertFalse(w.isOffered(0, burst.uid), "Cimetière vide");
        w.setup.monster("Vampire Sorcerer", 0);
        w.setup.grave("Summoned Skull", 0);
        w.refresh();
        assertTrue(w.isOffered(0, takeover.uid));
        assertTrue(w.isOffered(0, burst.uid));
        assertTrue(w.seen(1, takeover.uid).hidden());
    }

    @Test
    void swordsHighlightsTheEquipInTheGraveAndTheMonsters() {
        WireDuelTest.Wire w = new WireDuelTest.Wire(true);
        CardInstance swords = w.setup.hand("Swords at Dawn", 0);
        CardInstance axe = w.setup.grave("Axe of Despair", 0);
        CardInstance elf = w.setup.monster("Gemini Elf", 0);
        CardInstance theirs = w.setup.monster("Gemini Elf", 1);
        CardInstance down = w.setup.monster("Gemini Elf", 1, com.ygocraft.engine.state.BattlePosition.FACE_DOWN_DEFENSE);
        w.refresh();
        var offer = w.offered(0, swords.uid);
        assertTrue(offer.targetCandidates().containsAll(java.util.List.of(axe.uid, elf.uid, theirs.uid)));
        assertFalse(offer.targetCandidates().contains(down.uid));
    }
}
