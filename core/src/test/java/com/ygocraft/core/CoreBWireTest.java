package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import com.ygocraft.engine.state.PlayerState;
import com.ygocraft.engine.state.ZoneType;
import com.ygocraft.engine.action.Action;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** CORE lot B vu comme un joueur : boutons proposés, cibles qui brillent, procédures, rien de caché. */
class CoreBWireTest {
    @Test
    void toonSpellsHighlightOnlyLegalTargetsAndNeedToonWorld() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance shadow = k.hand("Shadow Toon", 0), comic = k.hand("Comic Hand", 0), mimic = k.hand("Mimicat", 0),
                roll = k.hand("Toon Rollback", 0);
        CardInstance toon = k.mon("Toon Cyber Dragon", 0), elf = k.mon("Mystical Elf", 0), foe = k.mon("Blue-Eyes White Dragon", 1),
                down = k.mon("Beaver Warrior", 1, TdgsKit.DOWN), loot = k.grave("Mirror Force", 1);
        k.sync();
        assertFalse(k.offered(0, shadow), "sans « Toon World »");
        assertFalse(k.offered(0, comic));
        assertFalse(k.offered(0, mimic));
        assertTrue(k.offered(0, roll), "le bouton est là sans Toon World");
        assertEquals(List.of(toon.uid), k.highlighted(0, roll));
        assertTrue(k.w.seen(1, shadow.uid).hidden(), "main cachée");
        assertTrue(k.w.seen(0, down.uid).hidden(), "monstre face verso adverse caché");

        k.hand("Toon Kingdom", 0);
        CardInstance world = k.w.engine.state().player(0).hand().stream().filter(c -> c.data.name().equals("Toon Kingdom")).findFirst().orElseThrow();
        k.sync();
        k.act(0, world);
        k.done();
        assertEquals(ZoneType.FIELD_ZONE, k.zone(world));
        assertEquals(List.of(foe.uid), k.highlighted(0, shadow), "face recto seulement");
        assertEquals(List.of(foe.uid), k.highlighted(0, comic));
        assertEquals(List.of(loot.uid), k.highlighted(0, mimic));
        assertFalse(k.offered(1, shadow));
    }

    @Test
    void handProceduresShineOnlyWhenPossible() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance toon = k.hand("Toon Cyber Dragon", 0), escher = k.hand("Escher the Frost Vassal", 0);
        k.sync();
        assertTrue(WsupBWireTest.blocked(k, toon), "procédure grisée");
        assertTrue(WsupBWireTest.blocked(k, escher));
        k.mon("Mystical Elf", 1);
        k.set("Mirror Force", 1);
        k.set("Mirror Force", 1);
        k.sync();
        assertTrue(k.procedure(0, toon) && !WsupBWireTest.blocked(k, toon));
        assertTrue(k.procedure(0, escher) && !WsupBWireTest.blocked(k, escher));
    }

    @Test
    void pendulumZoneButtonsAreDistinctFromMonsterZoneButtons() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance pend = k.hand("Magical Abductor", 0), ecc = k.hand("Archfiend Eccentrick", 0);
        k.deck("Dragong", 0);
        CardInstance back = k.set("Mirror Force", 1);
        k.sync();
        k.send(0, new Action.ActivatePendulumScale(pend.uid, PlayerState.PENDULUM_LEFT));
        k.done();
        k.send(0, new Action.ActivatePendulumScale(ecc.uid, PlayerState.PENDULUM_RIGHT));
        k.done();
        assertFalse(k.offered(0, pend), "pas 3 compteurs");
        assertTrue(k.offered(0, ecc, "pend_ec_break"));
        assertFalse(k.offered(0, ecc, "ec_tribute"));
        assertEquals(Set.of(back.uid, pend.uid), Set.copyOf(k.highlighted(0, ecc)), "l'autre Magie/Piège, jamais elle-même");
    }

    @Test
    void toonKingdomQuestionIsTranslatedAndNeverShowsTheDeckCard() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance world = k.hand("Toon Kingdom", 0), toon = k.mon("Toon Mermaid", 0), hole = k.hand("Dark Hole", 0);
        k.sync();
        k.act(0, world);
        k.done();
        k.act(0, hole);
        var q = k.question(0);
        assertEquals("ygocraft.select.banish_deck_instead", q.trigger());
        assertEquals(List.of(world.uid), q.activatable().stream().map(a -> a.uid()).toList());
        k.pick(0, world);
        k.done();
        assertEquals(ZoneType.MONSTER_ZONE, k.zone(toon));
    }
}
