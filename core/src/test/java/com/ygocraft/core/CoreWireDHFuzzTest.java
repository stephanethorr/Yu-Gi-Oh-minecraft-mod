package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** CORE, fuzz joueur (protocole) : lots D et H croisés. */
class CoreWireDHFuzzTest {
    @Test
    void plays() { CoreWire.play(30, 8_000_000, "DH"); }
}
