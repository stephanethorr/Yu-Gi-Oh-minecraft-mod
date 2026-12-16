package com.ygocraft.mod.client.screen;

/** Pixel art 16×16 de la pièce (Face = visage de Creeper, Pile = Œil du Millénium) et du dé. Aucune dépendance Minecraft. */
final class CoinDiceArt {
    private CoinDiceArt() {}

    /** Dessine un rectangle plein en coordonnées de pixel d'art. */
    interface Painter { void rect(int x, int y, int w, int h, int argb); }

    static final int SIZE = 16;
    private static final int GOLD = 0xFFE8B923, GOLD_LIGHT = 0xFFFFE27A, RIM = 0xFFB8860B, RIM_DARK = 0xFF7A5A08,
            HEAD = 0xFFD9A81E, INK = 0xFF8A6408, INK_DARK = 0xFF6B4C05;

    /** Œil du Millénium (œil d'Horus stylisé) : '#' = trait, 'o' = reflet. */
    private static final String[] EYE = {
            "................", "................", "................", "....########....",
            "................", ".....######.....", "...##......##...", "..#...####...#..",
            "..#..#o####..#..", "..#...####...#..", "...##......##...", ".....######.....",
            "......##........", "......#.........", "................", "................"};
    /** Visage « façon Creeper » 8×8 (dessin original) : '#' = yeux, nez et bouche. */
    private static final String[] CREEPER = {
            "........", ".##..##.", ".##..##.", "...##...", "..####..", ".######.", ".#.##.#.", "........"};

    private static boolean inCoin(int x, int y, double r) {
        double dx = x - 7.5, dy = y - 7.5;
        return dx * dx + dy * dy <= r * r;
    }

    /** Pièce : {@code heads} = Face (Creeper), sinon Pile (Œil du Millénium). Les motifs reprennent les teintes de l'or. */
    static void coin(boolean heads, Painter p) {
        for (int y = 0; y < SIZE; y++)
            for (int x = 0; x < SIZE; x++) {
                if (!inCoin(x, y, 8)) continue;
                int c = !inCoin(x, y, 7.3) ? RIM_DARK : !inCoin(x, y, 6.3) ? RIM : GOLD;
                if (c == RIM && x + y < 11) c = GOLD_LIGHT;            // reflet en haut à gauche
                p.rect(x, y, 1, 1, c);
            }
        if (heads) {
            p.rect(4, 4, 8, 8, HEAD);                                  // la tête se fond dans l'or
            for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++)
                if (CREEPER[y].charAt(x) == '#') p.rect(4 + x, 4 + y, 1, 1, INK_DARK);
        } else {
            for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) {
                char ch = EYE[y].charAt(x);
                if (ch != '.' && inCoin(x, y, 6.3)) p.rect(x, y, 1, 1, ch == 'o' ? GOLD_LIGHT : INK);
            }
        }
    }

    private static final int[][][] PIPS = {
            {}, {}, {{0, 0}, {2, 2}}, {{0, 0}, {1, 1}, {2, 2}}, {{0, 0}, {2, 0}, {0, 2}, {2, 2}},
            {{0, 0}, {2, 0}, {1, 1}, {0, 2}, {2, 2}}, {{0, 0}, {2, 0}, {0, 1}, {2, 1}, {0, 2}, {2, 2}}};

    /** Dé : 1 = Œil du Millénium, 2 à 6 = points. */
    static void die(int value, Painter p) {
        p.rect(1, 0, 14, 16, 0xFF8C8C8C);
        p.rect(0, 1, 16, 14, 0xFF8C8C8C);
        p.rect(2, 1, 12, 14, 0xFFF5F0E6);
        p.rect(1, 2, 14, 12, 0xFFF5F0E6);
        p.rect(2, 13, 12, 1, 0xFFDAD2C0);                              // ombre du bas
        if (value == 1) {
            for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) {
                char ch = EYE[y].charAt(x);
                if (ch != '.') p.rect(x, y, 1, 1, ch == 'o' ? 0xFFF5F0E6 : 0xFFB8860B);
            }
            return;
        }
        for (int[] pip : PIPS[Math.max(2, Math.min(6, value))]) p.rect(3 + pip[0] * 4, 3 + pip[1] * 4, 2, 2, 0xFF1E1E24);
    }
}
