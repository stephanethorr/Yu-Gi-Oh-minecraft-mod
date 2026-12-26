package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Lot F du fuzz joueur : une classe par lot (Gradle ne lance en parallèle que les classes). */
class Bp01WireFuzzFTest {
    @Test
    void lotF() { Bp01WireFuzzTest.play(150, 1_200_000, "F", "Constellar Kaus", "Constellar Sheratan", "Evilswarm Ketos", "Evilswarm Zahak", "Evilswarm Heliotrope", "Des Koala", "Infernity Beetle", "Infernity Necromancer", "7 Colored Fish", "Summoned Skull"); }
}
