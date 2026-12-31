package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** CORE, fuzz joueur (protocole) : lots E et F croisés. */
class CoreWireEFFuzzTest {
    @Test
    void plays() { CoreWire.play(30, 3_000_000, "EF"); }
}
