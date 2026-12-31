package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** CORE, fuzz joueur (protocole) : lots A et B croisés. */
class CoreWireABFuzzTest {
    @Test
    void plays() { CoreWire.play(30, 1_000_000, "AB"); }
}
