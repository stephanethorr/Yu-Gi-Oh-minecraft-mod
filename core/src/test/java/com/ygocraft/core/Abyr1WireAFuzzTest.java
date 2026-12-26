package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** ABYR, fuzz joueur (protocole) : lot A. */
class Abyr1WireAFuzzTest {
    @Test
    void plays() { Abyr1Wire.play(150, 2_100_000, "A"); }
}
