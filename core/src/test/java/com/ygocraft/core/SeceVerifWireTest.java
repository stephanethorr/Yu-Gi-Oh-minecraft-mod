package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** SECE / THSF vus du client : les effets du Cimétière des autres lots (bouton), et ce que Constellar Diamond fait disparaître. */
class SeceVerifWireTest {
    private static CardInstance grave(Bp01WireKit k, String n, int p) { return k.w.setup.grave(n, p); }

    private static void offeredToOwnerOnly(Bp01WireKit k, CardInstance c, String key) {
        k.sync();
        assertTrue(k.offered(0, c, key), c.data.name() + " : " + key);
        assertFalse(k.offered(1, c), c.data.name() + " : jamais à l'adversaire");
    }

    @Test
    void graveButtonsOfTheOtherLots() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance gnomes = grave(k, "Mischief of the Gnomes", 0);
        offeredToOwnerOnly(k, gnomes, "grave_shrink");
        CardInstance reload = grave(k, "Blaze Accelerator Reload", 0);
        k.sync();
        assertFalse(k.offered(0, reload), "aucun Volcanic au Deck");
        k.w.setup.deck("Volcanic Shell", 0);
        offeredToOwnerOnly(k, reload, "grave_reload");
        CardInstance twinkle = grave(k, "Constellar Twinkle", 0);
        k.sync();
        assertFalse(k.offered(0, twinkle), "aucun Constellar au Cimetière");
        CardInstance pollux = grave(k, "Constellar Pollux", 0);
        offeredToOwnerOnly(k, twinkle, "grave_twinkle");
        k.act(0, twinkle);
        if (k.zone(pollux) == ZoneType.GRAVEYARD) k.pick(0, pollux);
        k.pass();
        assertEquals(ZoneType.HAND, k.zone(twinkle));
        assertTrue(k.w.seen(0, twinkle.uid).cardId() > 0);
    }

    /** Plantage trouvé par la suite complète : un Piège-Monstre Matériel de Synchro n'a pas de stats de monstre imprimées. */
    @Test
    void aTrapMonsterCanBeSynchroMaterial() {
        RealDuel d = TdgsKit.turn(3);
        CardInstance apophis = d.setCard("Embodiment of Apophis", 0), zombie = d.monster("Plaguespreader Zombie", 0);
        d.activate(0, apophis);
        d.passAll();
        TdgsKit.option(d, 0);                                       // Position d'Invocation
        d.settle();
        CardInstance brionac = TdgsKit.extra(d, "Brionac, Dragon of the Ice Barrier", 0);
        SynchroTest.synchro(d, brionac, zombie, apophis);
        assertEquals(ZoneType.MONSTER_ZONE, TdgsKit.zone(d, brionac));
    }
}
