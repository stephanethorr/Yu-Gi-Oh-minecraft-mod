package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** ABYR, fuzz joueur (protocole) : lot C. */
class Abyr1WireCFuzzTest {
    @Test
    void plays() { Abyr1Wire.play(150, 2_300_000, "C"); }
}
