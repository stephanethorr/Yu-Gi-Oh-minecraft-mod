package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** CORE, fuzz joueur (protocole) : lots B et F croisés. */
class CoreWireBFFuzzTest {
    @Test
    void plays() { CoreWire.play(30, 6_000_000, "BF"); }
}
