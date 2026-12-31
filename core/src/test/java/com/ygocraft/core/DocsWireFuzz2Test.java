package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Suite de {@link DocsWireFuzzTest} : autres paires de lots, dans leur classe pour tourner en parallèle. */
class DocsWireFuzz2Test {
    @Test void lotsCG() { DocsWireFuzzTest.play(3_300_000, "C", "G"); }
    @Test void lotsDH() { DocsWireFuzzTest.play(3_400_000, "D", "H"); }
}
