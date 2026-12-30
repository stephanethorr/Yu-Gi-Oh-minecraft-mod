package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Lots A et B de WSUP→DPBC mêlés, joués par le protocole (bots qui ne voient que ce que reçoit le client). */
class WsupWireCrossABFuzzTest {
    @Test
    void lotsAB() { Bp01WireFuzzTest.play(24, 2_3163700, "wsup/lot-A+wsup/lot-B", "Polymerization", "Mystical Elf", "Summoned Skull", "Monster Reborn", "Effect Veiler", "Dark Hole"); }
}
