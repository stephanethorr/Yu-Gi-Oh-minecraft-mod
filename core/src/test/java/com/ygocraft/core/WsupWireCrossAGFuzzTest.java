package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Lots A et G de WSUP→DPBC mêlés, joués par le protocole (bots qui ne voient que ce que reçoit le client). */
class WsupWireCrossAGFuzzTest {
    @Test
    void lotsAG() { Bp01WireFuzzTest.play(24, 2_1437900, "wsup/lot-A+wsup/lot-G", "Polymerization", "Mystical Elf", "Summoned Skull", "Monster Reborn", "Effect Veiler", "Dark Hole"); }
}
