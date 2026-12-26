package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** ABYR, fuzz joueur (protocole) : lots A et B croisés. */
class Abyr1WireABFuzzTest {
    @Test
    void plays() { Abyr1Wire.play(150, 2_500_000, "AB"); }
}
