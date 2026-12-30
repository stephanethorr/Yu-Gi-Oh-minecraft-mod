package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Lots G et H de WSUP→DPBC mêlés, joués par le protocole (bots qui ne voient que ce que reçoit le client). */
class WsupWireCrossGHFuzzTest {
    @Test
    void lotsGH() { Bp01WireFuzzTest.play(24, 2_2790500, "wsup/lot-G+wsup/lot-H", "Polymerization", "Mystical Elf", "Summoned Skull", "Monster Reborn", "Effect Veiler", "Dark Hole"); }
}
