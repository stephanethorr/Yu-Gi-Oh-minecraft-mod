package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** CORE, fuzz joueur (protocole) : lots C et G croisés. */
class CoreWireCGFuzzTest {
    @Test
    void plays() { CoreWire.play(30, 7_000_000, "CG"); }
}
