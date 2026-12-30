package com.ygocraft.tools;

import java.awt.image.BufferedImage;
import java.util.SplittableRandom;

/**
 * Texture 128×128 du Gardien des ombres (modèle : {@code client/render/GuardianRenderer}) : peau mate tatouée, tunique
 * noire à motifs violets, large collier d'or.
 */
final class GuardianArt {
    private GuardianArt() {}

    private static final int SKIN = 0x9A6B4A, SKIN_D = 0x7A5138, CLOTH = 0x17131D, CLOTH_L = 0x241D2E,
            PURPLE = 0x7B3FC4, PURPLE_L = 0xB27CFF, GOLD = 0xE0B23A, GOLD_D = 0x96701C, GOLD_L = 0xFFE08A, INK = 0x2E1F4F;

    private static final int TOP = 0, BOTTOM = 1, RIGHT = 2, FRONT = 3, LEFT = 4, BACK = 5;

    private interface Paint { int at(int face, int x, int y, int w, int h); }

    private static BufferedImage img;
    private static SplittableRandom rng;

    /** Les six faces d'un pavé à la place que le modèle leur donne. Couleur négative = transparent. */
    private static void box(int u, int v, int w, int h, int d, Paint paint) {
        int[][] faces = {{u + d, v, w, d}, {u + d + w, v, w, d}, {u, v + d, d, h}, {u + d, v + d, w, h},
                {u + d + w, v + d, d, h}, {u + d + w + d, v + d, w, h}};
        for (int f = 0; f < 6; f++)
            for (int y = 0; y < faces[f][3]; y++)
                for (int x = 0; x < faces[f][2]; x++) {
                    int c = paint.at(f, x, y, faces[f][2], faces[f][3]);
                    if (c >= 0) img.setRGB(faces[f][0] + x, faces[f][1] + y, 0xFF000000 | EntityArt.shade(c, rng.nextInt(-4, 5)));
                }
    }

    /** Étoffe noire à plis, avec un liseré violet et des losanges près du bas. */
    private static int cloth(int x, int y, int h) {
        if (y == h - 1) return GOLD_D;
        if (y == h - 2) return PURPLE;
        int d = Math.abs(x % 6 - 3) + Math.abs(y - (h - 6));
        if (d == 2) return PURPLE;
        if (d == 0) return PURPLE_L;
        return x % 4 == 0 ? CLOTH_L : CLOTH;
    }

    static BufferedImage skin() {
        img = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        rng = new SplittableRandom(5);
        // tête : visage mat, tatouages sous les yeux et au front, regard violet
        String[] face = {
                "kkkkkkkk",
                "sssPPsss",
                "sDDssDDs",
                "swpssspw",
                "sPssssPs",
                "sPssDsPs",
                "ssDmmDss",
                "sssssssx"};
        box(0, 0, 8, 8, 8, (f, x, y, w, h) -> {
            if (f == FRONT) return switch (face[y].charAt(x)) {
                case 'k' -> 0x120D0A;
                case 'P' -> INK;
                case 'D' -> SKIN_D;
                case 'w' -> 0xE8E0FF;
                case 'p' -> PURPLE_L;
                case 'm' -> 0x6A3A34;
                default -> SKIN;
            };
            return f == TOP || f == BACK || y < 2 ? 0x120D0A : SKIN_D;
        });
        // capuche : ouverte devant, bordée de violet
        box(32, 0, 10, 10, 10, (f, x, y, w, h) -> {
            if (f == FRONT) return x == 0 || x == w - 1 || y == 0 ? PURPLE : x == 1 || x == w - 2 || y == 1 ? CLOTH : -1;
            if (f == BOTTOM) return -1;
            if ((f == RIGHT || f == LEFT) && y == h - 2) return PURPLE;
            if (f == BACK && Math.abs(x - 4) + Math.abs(y - 4) == 3) return PURPLE;
            return x % 3 == 0 ? CLOTH_L : CLOTH;
        });
        // épaulières : noir cerclé d'or, joyau violet
        box(72, 0, 6, 4, 7, (f, x, y, w, h) -> y == h - 1 && f != TOP ? GOLD
                : f == TOP && (x == 0 || y == 0 || x == w - 1 || y == h - 1) ? GOLD_D
                : x == w / 2 && y == 1 ? PURPLE_L : CLOTH_L);
        // buste : torse nu tatoué dans l'échancrure, ceinture d'or
        box(0, 20, 10, 14, 5, (f, x, y, w, h) -> {
            if (y == h - 3 || y == h - 2) return x % 3 == 1 ? GOLD_L : GOLD_D;
            if (f == FRONT) {
                int open = 3 - y / 3;
                if (y < 9 && Math.abs(x * 2 - 9) <= open * 2 + 1)
                    return (y >= 3 && (Math.abs(x * 2 - 9) == 1 && y % 2 == 0 || y == 5)) ? INK : SKIN;
                if (y < 10 && Math.abs(x * 2 - 9) <= open * 2 + 3) return PURPLE;
                if (x == 1 || x == w - 2) return y % 3 == 0 ? PURPLE_L : PURPLE;
            }
            if (f == BACK && (Math.abs(x * 2 - 9) + Math.abs(y - 5) * 2 == 7 || x == 4 && y == 5 || x == 5 && y == 5)) return PURPLE_L;
            return x % 4 == 0 ? CLOTH_L : CLOTH;
        });
        // collier d'or à pendeloques et gemmes
        box(34, 20, 12, 3, 7, (f, x, y, w, h) -> {
            if (f == TOP) return (x + y) % 3 == 0 ? GOLD_L : GOLD;
            if (y == 0) return GOLD_L;
            if (y == 1) return x % 3 == 1 ? PURPLE_L : GOLD;
            return x % 2 == 0 ? GOLD_D : -1;
        });
        // pendentif : un œil de l'ombre original (losange d'or, cœur violet)
        box(34, 31, 4, 5, 1, (f, x, y, w, h) -> Math.abs(x * 2 - 3) + Math.abs(y - 2) * 2 > 5 ? -1
                : x >= 1 && x <= 2 && y == 2 ? PURPLE_L : GOLD);
        // bras : manche noire, brassard d'or, avant-bras tatoué, main mate
        box(0, 40, 4, 16, 4, (f, x, y, w, h) -> {
            if (f == TOP) return CLOTH;
            if (f == BOTTOM) return SKIN_D;
            if (y < 7) return y == 6 ? PURPLE : y == 4 && x % 2 == 0 ? PURPLE : CLOTH;
            if (y == 10 || y == 12) return y == 10 ? GOLD_L : GOLD_D;
            if (y == 11) return GOLD;
            return y < 14 && (x + y) % 3 == 0 ? INK : SKIN;
        });
        // jambes et bottes
        box(20, 40, 4, 12, 4, (f, x, y, w, h) -> f == BOTTOM ? GOLD_D : y > 7 ? (y == 8 ? GOLD : 0x100C10) : CLOTH_L);
        // pan de tunique
        box(40, 40, 11, 13, 6, (f, x, y, w, h) -> {
            if (f == TOP) return CLOTH;
            if (f == BOTTOM) return -1;
            if (f == FRONT && x >= 4 && x <= 6) return x == 5 && y % 3 == 1 ? GOLD_L : y == h - 1 ? GOLD : PURPLE;
            return cloth(x, y, h);
        });
        // cape
        box(76, 20, 12, 24, 1, (f, x, y, w, h) -> {
            if (f != BACK && f != FRONT) return CLOTH;
            if (x == 0 || x == w - 1) return PURPLE;
            if (f == BACK && (Math.abs(x * 2 - 11) + Math.abs(y - 9) == 7 || Math.abs(x * 2 - 11) + Math.abs(y - 9) == 3))
                return PURPLE_L;
            return y > h - 3 && (x + y) % 3 == 0 ? -1 : cloth(x, y, h);
        });
        return img;
    }
}
