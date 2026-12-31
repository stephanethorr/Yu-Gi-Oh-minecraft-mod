package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Lot B BOSH joué comme au client : boutons du Cimetière et de la main, cibles qui brillent, rien de caché. */
class BoshBWireTest {
    @Test
    void lesEffetsDuCimetiereSontProposesAuSeulProprietaire() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance erebus = k.grave(BoshBTest.EREBUS, 0), eidos = k.grave(BoshBTest.EIDOS, 0), pan = k.grave(BoshBTest.PANTHEISM, 0),
                prime = k.grave(BoshBTest.PRIME, 0), vassal = k.grave(BoshBTest.GARUM, 0);
        k.hand(BoshBTest.TENACITY, 0);
        k.grave(BoshBTest.TENACITY, 0);
        k.grave(BoshBTest.EDEA, 0);
        for (int i = 0; i < 3; i++) k.deck(BoshBTest.TENACITY, 0);
        k.sync();
        assertTrue(k.offered(0, erebus, "grave_erebus"));
        assertTrue(k.offered(0, eidos, "grave_eidos"));
        assertTrue(k.offered(0, pan, "grave_pantheism"));
        assertTrue(k.offered(0, prime, "grave_prime"));
        assertFalse(k.offered(0, vassal), "Garum n'a rien au Cimetière");
        for (CardInstance c : new CardInstance[]{erebus, eidos, pan, prime}) assertFalse(k.offered(1, c), "jamais à l'adversaire");
    }

    @Test
    void cibleDeLandrobeEtBoutonDepuisLaMain() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance land = k.hand(BoshBTest.LANDROBE, 0), foe = k.mon("Gemini Elf", 1), mine = k.mon("Beaver Warrior", 0);
        k.sync();
        assertTrue(k.offered(0, land, "landrobe_rise"));
        assertEquals(java.util.List.of(foe.uid), k.highlighted(0, land), "seuls les monstres adverses brillent : " + mine);
        assertFalse(k.offered(1, land));
    }

    @Test
    void luciusNeMontreLaCartePoseeQuAuControleur() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance lucius = k.mon(BoshBTest.LUCIUS, 0), skull = k.hand("Summoned Skull", 0), set = k.set("Mirror Force", 1);
        k.sync();
        assertTrue(k.w.seen(0, set.uid).hidden());
        k.send(0, new com.ygocraft.engine.action.Action.NormalSummon(skull.uid, java.util.List.of(lucius.uid)));
        k.pass();
        k.act(0, lucius, "lucius_look");
        k.pass();
        assertEquals(com.ygocraft.core.protocol.Message.PromptKind.SELECT, k.w.prompt[0].kind());
        assertTrue(k.w.prompt[0].activatable().stream().anyMatch(a -> a.uid() == set.uid), "le contrôleur choisit parmi les cartes Posées");
        assertNotEquals(com.ygocraft.core.protocol.Message.PromptKind.SELECT, k.w.prompt[1].kind(), "l'adversaire n'a pas la question");
        assertEquals(ZoneType.SPELL_TRAP_ZONE, k.w.engine.state().card(set.uid).zone());
    }
}
