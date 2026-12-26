package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** ABYR, fuzz joueur (protocole) : lots A et D croisés. */
class Abyr1WireADFuzzTest {
    @Test
    void plays() { Abyr1Wire.play(150, 2_700_000, "AD"); }
}
