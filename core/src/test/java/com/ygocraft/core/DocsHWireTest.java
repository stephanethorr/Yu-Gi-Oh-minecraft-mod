package com.ygocraft.core;

import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Lot H (DOCS) côté joueur : ce qui est proposé, les cibles surlignées, les questions traduites. */
class DocsHWireTest {

    @Test
    void wingsOnlyInTheGraveyardWithAVendorAndAsksWithAText() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance wings = k.grave("Fluffal Wings", 0), bear = k.grave("Fluffal Bear", 0), other = k.grave("Beaver Warrior", 0);
        k.sync();
        assertFalse(k.offered(0, wings), "sans Vendeur de Jouets");
        CardInstance toy = k.face("Toy Vendor", 0);
        k.sync();
        assertTrue(k.offered(0, wings, "grave_wings"), "bouton du Cimetière");
        assertEquals(java.util.List.of(bear.uid), k.highlighted(0, wings), "seuls les Peluchimaux sont surlignés");
        assertFalse(k.highlighted(0, wings).contains(other.uid));
        k.act(0, wings, bear);
        k.question(0);
        assertNotNull(toy);
    }

    @Test
    void helpprincessIsProposedFromHandAsATrigger() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance princess = k.hand("Performapal Helpprincess", 0), pal = k.hand("Performapal Friendonkey", 0);
        k.sync();
        k.send(0, new com.ygocraft.engine.action.Action.NormalSummon(pal.uid, java.util.List.of(), -1));
        k.pass();
        if (!k.offered(0, princess)) {                            // le déclencheur de Secondâne passe d'abord : refusé
            k.send(0, new com.ygocraft.engine.action.Action.Pass());
            k.pass();
        }
        assertEquals(PromptKind.TRIGGER, k.w.prompt[0].kind());
        assertTrue(k.offered(0, princess));
        assertEquals(PromptKind.WAIT, k.w.prompt[1].kind());
        k.act(0, princess);
        if (k.w.prompt[0].kind() == PromptKind.TRIGGER) k.send(0, new com.ygocraft.engine.action.Action.Pass());   // Secondâne : refusé
        k.question(0);                                            // position
        k.send(0, new com.ygocraft.engine.action.Action.Select(java.util.List.of(0)));
        k.pass();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(princess));
    }

    @Test
    void vortexNegationIsNotOfferedWithoutAPendulumInTheExtraDeck() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance vortex = k.mon("Odd-Eyes Vortex Dragon", 0);
        CardInstance hole = k.hand("Dark Hole", 1);
        k.sync();
        k.w.advanceTo(4, "MAIN1");
        k.send(1, new com.ygocraft.engine.action.Action.Activate(hole.uid, "activate", java.util.List.of()));
        assertFalse(k.offered(0, vortex), "aucun Pendule face recto : rien");
    }
}
