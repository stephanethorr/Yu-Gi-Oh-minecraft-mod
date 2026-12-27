package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Deuxième série de graines de {@link JotlVFuzzTest}, à part pour tourner sur un autre cœur. */
class JotlVFuzz2Test {
    @Test
    void botsPlayEveryLotTogetherAgain() throws Exception { JotlVFuzzTest.run(500, 7_777_001); }
}
