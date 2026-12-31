package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** CORE, fuzz joueur (protocole) : lots C et D croisés. */
class CoreWireCDFuzzTest {
    @Test
    void plays() { CoreWire.play(30, 2_000_000, "CD"); }
}
