package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** CORE, fuzz joueur (protocole) : lots G et H croisés. */
class CoreWireGHFuzzTest {
    @Test
    void plays() { CoreWire.play(30, 4_000_000, "GH"); }
}
