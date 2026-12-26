package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** ABYR, fuzz joueur (protocole) : lot D. */
class Abyr1WireDFuzzTest {
    @Test
    void plays() { Abyr1Wire.play(150, 2_400_000, "D"); }
}
