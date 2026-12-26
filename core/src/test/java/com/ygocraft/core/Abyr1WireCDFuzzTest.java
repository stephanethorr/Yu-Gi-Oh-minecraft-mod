package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** ABYR, fuzz joueur (protocole) : lots C et D croisés. */
class Abyr1WireCDFuzzTest {
    @Test
    void plays() { Abyr1Wire.play(150, 2_600_000, "CD"); }
}
