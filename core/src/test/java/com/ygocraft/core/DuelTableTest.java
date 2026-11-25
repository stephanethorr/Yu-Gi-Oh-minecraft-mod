package com.ygocraft.core;

import com.ygocraft.core.duel.DuelTable;
import com.ygocraft.core.duel.DuelTable.Outcome;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DuelTableTest {
    final UUID alice = UUID.randomUUID(), bob = UUID.randomUUID(), carol = UUID.randomUUID();
    final Set<String> running = new HashSet<>();
    final Set<UUID> present = new HashSet<>(Set.of(alice, bob, carol));

    Outcome click(DuelTable t, UUID p, boolean sneak) { return t.click(p, sneak, running::contains, present::contains); }

    @Test
    void twoPlayersSitThenSpectatorsWatch() {
        DuelTable t = new DuelTable();
        assertEquals(Outcome.SAT_DOWN, click(t, alice, false));
        assertEquals(Outcome.START_DUEL, click(t, bob, false));
        t.duelStarted("d1");
        running.add("d1");
        assertEquals(Outcome.SPECTATE, click(t, carol, false), "duel en cours : on observe");
        assertEquals(Outcome.TABLE_BUSY, click(t, alice, false));
        running.remove("d1");                                       // duel terminé
        assertEquals(Outcome.SAT_DOWN, click(t, carol, false), "la table se libère après le duel");
    }

    @Test
    void standUpBotDuelAndAbsentPlayersFreeTheirSeat() {
        DuelTable t = new DuelTable();
        click(t, alice, false);
        assertEquals(Outcome.STOOD_UP, click(t, alice, false), "re-clic : on se lève");
        assertEquals(Outcome.START_BOT_DUEL, click(t, alice, true), "Maj + clic seul : entraînement contre le bot");
        t.reset();
        click(t, alice, false);
        present.remove(alice);                                       // Alice est partie
        assertEquals(Outcome.SAT_DOWN, click(t, bob, false), "sa place est libérée, Bob s'assied sans démarrer");
        assertEquals(bob, t.seat(0), "Bob prend la place libérée");
        assertNull(t.seat(1));
        click(t, carol, false);
        assertEquals(Outcome.TABLE_BUSY, click(t, UUID.randomUUID(), false), "deux places seulement");
    }
}
