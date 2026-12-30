package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Lots C et D de WSUP→DPBC mêlés, joués par le protocole (bots qui ne voient que ce que reçoit le client). */
class WsupWireCrossCDFuzzTest {
    @Test
    void lotsCD() { Bp01WireFuzzTest.play(24, 2_148100, "wsup/lot-C+wsup/lot-D", "Polymerization", "Mystical Elf", "Summoned Skull", "Monster Reborn", "Effect Veiler", "Dark Hole"); }
}
