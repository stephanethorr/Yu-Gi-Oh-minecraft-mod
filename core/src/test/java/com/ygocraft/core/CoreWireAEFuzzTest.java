package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** CORE, fuzz joueur (protocole) : lots A et E croisés. */
class CoreWireAEFuzzTest {
    @Test
    void plays() { CoreWire.play(30, 5_000_000, "AE"); }
}
