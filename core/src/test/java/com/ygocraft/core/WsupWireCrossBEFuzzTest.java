package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Lots B et E de WSUP→DPBC mêlés, joués par le protocole (bots qui ne voient que ce que reçoit le client). */
class WsupWireCrossBEFuzzTest {
    @Test
    void lotsBE() { Bp01WireFuzzTest.play(24, 2_1700500, "wsup/lot-B+wsup/lot-E", "Polymerization", "Mystical Elf", "Summoned Skull", "Monster Reborn", "Effect Veiler", "Dark Hole"); }
}
