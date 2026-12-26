package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Lot G du fuzz joueur : une classe par lot (Gradle ne lance en parallèle que les classes). */
class Bp01WireFuzzGTest {
    @Test
    void lotG() { Bp01WireFuzzTest.play(150, 1_300_000, "G", "The Six Samurai - Yaichi", "The Six Samurai - Kamon", "Legendary Six Samurai - Kizan", "Crimson Ninja", "Armed Dragon LV3", "Atlantean Dragoons", "Atlantean Heavy Infantry", "Mermaid Archer", "Batteryman AA", "Sonic Bird"); }
}
