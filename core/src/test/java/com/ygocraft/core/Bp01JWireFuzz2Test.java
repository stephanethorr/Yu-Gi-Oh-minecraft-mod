package com.ygocraft.core;

import org.junit.jupiter.api.Test;

import java.io.IOException;

/** Seconde moitié des graines de {@link Bp01JWireFuzzTest}. */
class Bp01JWireFuzz2Test {
    @Test
    void theSecondHalfOfTheSeeds() throws IOException {
        int duels = Integer.getInteger("ygocraft.bp01j", 600);
        Bp01JWireFuzzTest.play(duels / 2 + 1, duels);
    }
}
