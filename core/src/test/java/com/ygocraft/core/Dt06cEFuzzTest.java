package com.ygocraft.core;

import org.junit.jupiter.api.Test;

/** Fuzz de bots sur les cartes du lot E (DT06c, DT07, REDU). */
class Dt06cEFuzzTest {
    static final String[] VYLON = {"Vylon Pentachloro", "Vylon Tesseract", "Vylon Stigma", "Vylon Disigma", "Vylon Polytope", "Vylon Segment",
            "Vylon Vanguard", "Vylon Material", "Dark Hole", "Mystical Space Typhoon"};
    static final String[] GISHKI = {"Gishki Vision", "Gishki Emilia", "Gishki Mollusk", "Gishki Avance", "Evigishki Gustkraken", "Evigishki Levianima",
            "Gishki Aquamirror", "Gishki Photomirror", "Aquamirror Illusion", "Dark Hole", "Raigeki Break"};
    static final String[] GUSTO = {"Gusto Falco", "Kamui, Hope of Gusto", "Daigusto Falcos", "Gusto Griffin", "Whirlwind of Gusto", "Dust Storm of Gusto",
            "Gusto Gulldo", "Gusto Egul", "Dark Hole", "Raigeki Break", "Three of a Kind", "Mirror Force"};

    @Test void vylon() { FocusFuzzTest.run(150, 601, deckOf(VYLON)); }
    @Test void gishki() { FocusFuzzTest.run(150, 602, deckOf(GISHKI)); }
    @Test void gusto() { FocusFuzzTest.run(150, 603, deckOf(GUSTO)); }

    private static java.util.function.Function<java.util.SplittableRandom, com.ygocraft.engine.DuelDeck> deckOf(String[] cards) {
        String[] extra = {"Vylon Disigma", "Daigusto Falcos"};
        return rng -> {
            java.util.List<Long> ids = new java.util.ArrayList<>();
            while (ids.size() < 28) ids.add(RealDuel.card(cards[rng.nextInt(cards.length)]).id());
            while (ids.size() < 40) ids.add(RealDuel.card(cards == VYLON ? "Vylon Stigma" : cards == GISHKI ? "Gishki Avance" : "Gusto Falco").id());
            return new com.ygocraft.engine.DuelDeck(ids, java.util.Arrays.stream(extra).map(n -> RealDuel.card(n).id()).toList());
        };
    }
}
