package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Lots E et F de WSUP→DPBC mêlés, joués par le protocole (bots qui ne voient que ce que reçoit le client). */
class WsupWireCrossEFFuzzTest {
    @Test
    void lotsEF() { Bp01WireFuzzTest.play(24, 2_1951100, "wsup/lot-E+wsup/lot-F", "Polymerization", "Mystical Elf", "Summoned Skull", "Monster Reborn", "Effect Veiler", "Dark Hole"); }
}
