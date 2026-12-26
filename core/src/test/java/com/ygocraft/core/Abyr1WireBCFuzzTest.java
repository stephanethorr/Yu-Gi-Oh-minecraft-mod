package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** ABYR, fuzz joueur (protocole) : lots B et C croisés. */
class Abyr1WireBCFuzzTest {
    @Test
    void plays() { Abyr1Wire.play(150, 2_800_000, "BC"); }
}
