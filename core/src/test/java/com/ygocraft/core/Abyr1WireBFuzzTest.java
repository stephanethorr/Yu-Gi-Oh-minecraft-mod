package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** ABYR, fuzz joueur (protocole) : lot B. */
class Abyr1WireBFuzzTest {
    @Test
    void plays() { Abyr1Wire.play(150, 2_200_000, "B"); }
}
