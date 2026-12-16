package com.ygocraft.mod.client.screen;

/** Pixel art 32×32 de la pièce (Face = visage façon Creeper, Pile = Œil du Millénium) et du dé. Aucune dépendance Minecraft. */
final class CoinDiceArt {
    private CoinDiceArt() {}

    /** Dessine un rectangle plein en coordonnées de pixel d'art. */
    interface Painter { void rect(int x, int y, int w, int h, int argb); }

    static final int SIZE = 32;
    private static final int GOLD = 0xFFE8B923, GOLD_LIGHT = 0xFFFFE27A, RIM = 0xFFB8860B, RIM_DARK = 0xFF7A5A08,
            HEAD = 0xFFD9A81E, INK_DARK = 0xFF6B4C05;

    /** Œil 18×11 : '#' contour, 'w' blanc de l'œil, 'i' iris, 'p' pupille, 'o' reflet. */
    private static final String[] EYE = {
            "......######......", "...###wwwwww###...", ".##wwwwiiiiwwww##.", "#wwwwiiiiiiiiwwww#",
            "#wwwiiiiopiiiiwww#", "#wwwiiippppiiiwww#", "#wwwiiiippiiiiwww#", "#wwwwiiiiiiiiwwww#",
            ".##wwwwiiiiwwww##.", "...###wwwwww###...", "......######......"};
    private static final int EYE_W = 18, EYE_H = 11;
    /** Face 16×16 (chaque case = 2×2 pixels), d'après le dessin du propriétaire : 'D' bord sombre, 'r' bord, 'L' reflet,
     *  'g' or, 'h' tête, '#' encre. */
    private static final String[] HEADS = {
            ".....DDDDDD.....", "...DDLLLLLrDD...", "..DLLggggggrrD..", ".DLLggggggggrrD.", ".DLghhhhhhhhgrD.",
            "DLgghhhhhhhhggrD", "DLggh##hh##hggrD", "DLggh##hh##hggrD", "DLgghhh##hhhggrD", "DLgghh####hhggrD",
            "Drgghh####hhggrD", ".Drghh#hh#hhgrD.", ".DrrggggggggrrD.", "..DrrggggggrrD..", "...DDrrrrrrDD...",
            ".....DDDDDD....."};

    private static boolean inCoin(int x, int y, double r) {
        double dx = x - 15.5, dy = y - 15.5;
        return dx * dx + dy * dy <= r * r;
    }

    private static void eye(Painter p, int ox, int oy, int outline, int white, int iris, int pupil, int shine) {
        for (int y = 0; y < EYE_H; y++) for (int x = 0; x < EYE_W; x++) {
            char ch = EYE[y].charAt(x);
            int c = switch (ch) { case '#' -> outline; case 'w' -> white; case 'i' -> iris; case 'p' -> pupil; case 'o' -> shine; default -> 0; };
            if (c != 0) p.rect(ox + x, oy + y, 1, 1, c);
        }
    }

    /** Pièce : {@code heads} = Face (visage), sinon Pile (Œil du Millénium). Les motifs reprennent les teintes de l'or. */
    static void coin(boolean heads, Painter p) {
        if (heads) {
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                int c = switch (HEADS[y].charAt(x)) {
                    case 'D' -> RIM_DARK; case 'r' -> RIM; case 'L' -> GOLD_LIGHT; case 'g' -> GOLD; case 'h' -> HEAD; case '#' -> INK_DARK;
                    default -> 0; };
                if (c != 0) p.rect(x * 2, y * 2, 2, 2, c);
            }
            return;
        }
        for (int y = 0; y < SIZE; y++)
            for (int x = 0; x < SIZE; x++) {
                if (!inCoin(x, y, 16)) continue;
                int c = !inCoin(x, y, 14.6) ? RIM_DARK : !inCoin(x, y, 12.8) ? RIM : GOLD;
                if (c == RIM && x + y < 24) c = GOLD_LIGHT;            // reflet en haut à gauche
                p.rect(x, y, 1, 1, c);
            }
        eye(p, 7, 10, INK_DARK, GOLD_LIGHT, RIM, INK_DARK, 0xFFFFFFFF);
    }

    private static final int[][][] PIPS = {
            {}, {}, {{0, 0}, {2, 2}}, {{0, 0}, {1, 1}, {2, 2}}, {{0, 0}, {2, 0}, {0, 2}, {2, 2}},
            {{0, 0}, {2, 0}, {1, 1}, {0, 2}, {2, 2}}, {{0, 0}, {2, 0}, {0, 1}, {2, 1}, {0, 2}, {2, 2}}};

    /** Dé : 1 = Œil du Millénium (petit, centré), 2 à 6 = points. */
    static void die(int value, Painter p) {
        p.rect(2, 0, 28, 32, 0xFF8C8C8C);
        p.rect(0, 2, 32, 28, 0xFF8C8C8C);
        p.rect(1, 1, 30, 30, 0xFF8C8C8C);
        p.rect(3, 2, 26, 28, 0xFFF5F0E6);
        p.rect(2, 3, 28, 26, 0xFFF5F0E6);
        if (value == 1) {
            eye(p, 7, 10, 0xFF7A5A08, 0xFFFFFFFF, 0xFFD9A81E, 0xFF2A1E00, 0xFFFFFFFF);
            return;
        }
        for (int[] pip : PIPS[Math.max(2, Math.min(6, value))]) p.rect(6 + pip[0] * 8, 6 + pip[1] * 8, 4, 4, 0xFF1E1E24);
    }
}
