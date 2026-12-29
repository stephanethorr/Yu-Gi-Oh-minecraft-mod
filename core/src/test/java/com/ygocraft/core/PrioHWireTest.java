package com.ygocraft.core;

import com.ygocraft.core.protocol.Message.PromptKind;
import com.ygocraft.engine.state.BattlePosition;
import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.ZoneType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Lot H de PRIO / DRLG, vu du client : effets proposés depuis la main et le Cimetière, cibles qui brillent, repères. */
class PrioHWireTest {

    private static boolean blocked(Bp01WireKit k, CardInstance c) {
        return k.w.view[0].markersOf(c.uid).stream().anyMatch(m -> m.key().equals(com.ygocraft.engine.state.DuelView.Marker.PROCEDURE_BLOCKED));
    }

    @Test
    void graveEffectsAreOfferedByTheirOwnButtonKeys() {
        Bp01WireKit k = Bp01WireKit.turn(1);
        CardInstance core = k.grave("Diamond Core of Koa'ki Meiru", 0);
        CardInstance s1 = k.grave("Sabatiel - The Philosopher's Stone", 0), s2 = k.grave("Sabatiel - The Philosopher's Stone", 0);
        CardInstance mine = k.mon("Mystical Elf", 0), theirs = k.mon("Summoned Skull", 1);
        k.sync();
        assertTrue(k.offered(0, core, "grave_guard"));
        assertFalse(k.offered(0, s1), "il faut 3 exemplaires au Cimetière");
        CardInstance s3 = k.grave("Sabatiel - The Philosopher's Stone", 0);
        k.sync();
        assertTrue(k.offered(0, s1, "grave_stone") && k.offered(0, s3, "grave_stone"));
        assertEquals(2, k.highlighted(0, s2).size());
        assertTrue(k.highlighted(0, s2).contains(mine.uid) && k.highlighted(0, s2).contains(theirs.uid));
        assertFalse(k.offered(1, core), "pas chez l'adversaire");
    }

    @Test
    void procedureMarkersForProminenceHandAndStarduston() {
        Bp01WireKit k = Bp01WireKit.turn(1);
        CardInstance pro = k.hand("Prominence Hand", 0), star = k.hand("Starduston", 0);
        k.sync();
        assertTrue(blocked(k, pro), "grisé sans Main au Terrain");
        assertTrue(blocked(k, star), "grisé sans Duston");
        k.mon("Ice Hand", 0);
        k.mon("White Duston", 0);
        k.sync();
        assertTrue(k.procedure(0, pro) && !blocked(k, pro));
        assertTrue(k.procedure(0, star) && !blocked(k, star));
        assertFalse(k.procedure(1, pro));
    }

    @Test
    void bigBandageHighlightsOnlyBoxersOfGraveAndBanishment() {
        Bp01WireKit k = Bp01WireKit.turn(1);
        CardInstance bandage = k.mon("Battlin' Boxer Big Bandage", 0);
        CardInstance boxer = k.grave("Battlin' Boxer Switchitter", 0), elf = k.grave("Mystical Elf", 0);
        CardInstance foreign = k.grave("Battlin' Boxer Sparrer", 1);
        k.sync();
        assertTrue(k.offered(0, bandage, "level"));
        assertEquals(java.util.List.of(boxer.uid), k.highlighted(0, bandage));
        k.act(0, bandage, boxer);
        k.pass();
        k.done();
        assertFalse(k.offered(0, bandage, "level"));
    }

    @Test
    void magicHandPromptDoesNotRevealTheAddedCard() {
        Bp01WireKit k = Bp01WireKit.turn(1);
        CardInstance magic = k.mon("Magic Hand", 1);
        CardInstance rota = k.hand("Reinforcement of the Army", 0);
        CardInstance captain = k.deck("Marauding Captain", 0);
        k.sync();
        k.act(0, rota);
        k.question(0);
        k.pick(0, captain);
        k.trigger(1, magic);
        assertTrue(k.w.view[1].cards().stream().noneMatch(c -> c.uid() == captain.uid && c.cardId() != 0), "main adverse cachée");
        k.pass();
        k.done();
        assertEquals(ZoneType.GRAVEYARD, k.zone(captain));
        assertEquals(7200, k.lp(0));
    }

    @Test
    void sabatielActivationIsOfferedOnlyWithAKuribohInTheGraveyard() {
        Bp01WireKit k = Bp01WireKit.turn(1);
        CardInstance stone = k.hand("Sabatiel - The Philosopher's Stone", 0);
        k.deck("Polymerization", 0);
        k.sync();
        assertFalse(k.offered(0, stone));
        k.grave("Winged Kuriboh", 0);
        k.sync();
        assertTrue(k.offered(0, stone));
    }

    @Test
    void doubleDragonDescentIsNotOfferedAgainstANonXyzDirectAttack() {
        Bp01WireKit k = Bp01WireKit.turn(2);
        CardInstance trap = k.set("Double Dragon Descent", 0);
        CardInstance skull = k.mon("Summoned Skull", 1);
        k.extra("Number 107: Galaxy-Eyes Tachyon Dragon", 0);
        k.sync();
        assertFalse(k.offered(0, trap));
    }
}
