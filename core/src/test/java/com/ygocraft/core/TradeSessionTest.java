package com.ygocraft.core;

import com.ygocraft.core.trade.TradeSession;
import com.ygocraft.core.trade.TradeSession.Stage;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TradeSessionTest {
    final UUID alice = UUID.randomUUID(), bob = UUID.randomUUID(), eve = UUID.randomUUID();

    @Test
    void doubleConfirmationWithAntiScamLock() {
        TradeSession t = new TradeSession(alice, bob, 0);
        assertNull(t.setCard(alice, 46986414L, 1, 2, 100));
        assertNull(t.setCurrency(bob, 50, 500, 200));
        assertEquals(TradeSession.E_NOT_READY, t.confirm(alice, 10_000), "personne n'est prêt");
        t.setReady(alice, true, 300);
        t.setReady(bob, true, 400);
        assertEquals(TradeSession.E_LOCKED, t.confirm(alice, 1_000), "verrou de 3 s après la mise en prêt");
        assertNull(t.confirm(alice, 3_500));
        assertFalse(t.bothConfirmed());
        assertNull(t.confirm(bob, 3_600));
        assertTrue(t.bothConfirmed());
        assertEquals(1, (int) t.offer(0).cards().get(46986414L));
        assertEquals(50, t.offer(1).currency());
    }

    @Test
    void anyChangeResetsBothPlayersAndRestartsTheLock() {
        TradeSession t = new TradeSession(alice, bob, 0);
        t.setCard(alice, 1L, 1, 1, 0);
        t.setReady(alice, true, 10);
        t.setReady(bob, true, 20);
        t.confirm(alice, 5_000);
        assertEquals(Stage.CONFIRMED, t.stage(0));
        // Bob retire au dernier moment ce qu'il donnait (arnaque classique) → tout est remis à zéro
        t.setCurrency(bob, 10, 100, 5_100);
        t.setCurrency(bob, 0, 100, 5_200);
        assertEquals(Stage.EDITING, t.stage(0));
        assertEquals(Stage.EDITING, t.stage(1));
        t.setReady(alice, true, 5_300);
        t.setReady(bob, true, 5_400);
        assertEquals(TradeSession.E_LOCKED, t.confirm(alice, 6_000));
        assertTrue(t.lockRemaining(6_000) > 0);
    }

    @Test
    void ownershipFundsAndOutsidersAreChecked() {
        TradeSession t = new TradeSession(alice, bob, 0);
        assertEquals(TradeSession.E_NOT_OWNED, t.setCard(alice, 1L, 3, 2, 0));
        assertEquals(TradeSession.E_FUNDS, t.setCurrency(alice, 600, 500, 0));
        assertEquals(TradeSession.E_NOT_IN_TRADE, t.setCard(eve, 1L, 1, 1, 0));
        assertNull(t.setCard(alice, 1L, 2, 2, 0));
        assertNull(t.setCard(alice, 1L, 0, 2, 0));
        assertTrue(t.offer(0).cards().isEmpty(), "0 exemplaire = retiré de l'offre");
        assertEquals(bob, t.partnerOf(alice));
        assertThrows(IllegalArgumentException.class, () -> new TradeSession(alice, alice, 0));
    }
}
