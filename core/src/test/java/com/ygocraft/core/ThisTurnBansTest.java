package com.ygocraft.core;

import com.ygocraft.engine.state.CardInstance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Interdictions « ce tour » posées par restrictThisTurn : elles doivent être lues (main et Cimetière). */
class ThisTurnBansTest {
    @Test
    void photonSanctuaryForbidsNonLightSpecialSummonsFromHandAndGrave() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance sanctuary = k.hand("Photon Sanctuary", 0), cyber = k.hand("Cyber Dragon", 0), reborn = k.hand("Monster Reborn", 0),
                dead = k.grave("Beaver Warrior", 0), dragon = k.hand("Beaver Warrior", 0);
        k.grave("Summoned Skull", 0);
        k.mon("Mystical Elf", 1);
        k.sync();
        assertTrue(k.procedure(0, cyber) || k.offered(0, cyber), "avant : Cyber Dragon (LUMIÈRE) proposé");
        assertTrue(k.offered(0, reborn), "avant : Renaissance proposée");
        k.act(0, sanctuary);
        k.done();
        assertTrue(k.procedure(0, cyber), "LUMIÈRE toujours permis");
        assertThrows(AssertionError.class, () -> k.normal(dragon), "TERRE de la main : ni Invocation ni Pose");
        assertFalse(k.offered(0, reborn), "Renaissance : plus aucune cible TERRE/TÉNÈBRES au Cimetière");
    }

    @Test
    void darkFusionMonsterCannotBeTargetedByTheOpponentThisTurn() {
        Bp01WireKit k = Bp01WireKit.turn(3);
        CardInstance fusion = k.hand("Dark Fusion", 0), avian = k.hand("Elemental HERO Avian", 0), burst = k.hand("Elemental HERO Burstinatrix", 0);
        CardInstance wing = k.extra("Evil HERO Inferno Wing", 0), trap = k.set("Compulsory Evacuation Device", 1);
        CardInstance other = k.mon("Mystical Elf", 0);
        k.sync();
        k.act(0, fusion);
        k.done();
        assertEquals(com.ygocraft.engine.state.ZoneType.MONSTER_ZONE, k.zone(wing));
        CardInstance pot = k.hand("Pot of Greed", 0);
        k.sync();
        k.act(0, pot);
        assertEquals(java.util.List.of(other.uid), k.highlighted(1, trap), "le monstre de Dark Fusion ne brille pas");
    }
}
