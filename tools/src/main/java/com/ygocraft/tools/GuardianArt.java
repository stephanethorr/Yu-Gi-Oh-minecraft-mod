package com.ygocraft.tools;

import java.awt.image.BufferedImage;
import java.util.SplittableRandom;

/**
 * Texture du Gardien des ombres (modèle : {@code client/render/GuardianRenderer}, plan 256×128 peint DEUX fois plus fin,
 * soit 512×256) : colosse à la peau mate tatouée de violet, capuche et tunique noires à galons violets, grand collier d'or.
 */
final class GuardianArt {
    private GuardianArt() {}

    private static final int SKIN = 0x9C6844, SKIN_L = 0xC08A60, SKIN_D = 0x6B422C, CLOTH = 0x211C29, CLOTH_L = 0x3A3246,
            CLOTH_D = 0x121016, PURPLE = 0x6B42A0, PURPLE_L = 0x9D72D6, INK = 0x4A2A78, GOLD = 0xE2B640, GOLD_D = 0x86631C,
            GOLD_L = 0xFFE9A6;

    private static final int TOP = 0, BOTTOM = 1, RIGHT = 2, FRONT = 3, LEFT = 4, BACK = 5;
    /** Pixels de texture par unité de modèle. */
    private static final int FINE = 2;

    private interface Paint { int at(int face, int x, int y, int w, int h); }

    private static BufferedImage img;
    private static SplittableRandom rng;

    /** Les six faces d'un pavé (dimensions en unités de modèle ; la peinture reçoit des pixels). Négatif = transparent. */
    private static void box(int u, int v, int w, int h, int d, Paint paint) {
        int[][] faces = {{u + d, v, w, d}, {u + d + w, v, w, d}, {u, v + d, d, h}, {u + d, v + d, w, h},
                {u + d + w, v + d, d, h}, {u + d + w + d, v + d, w, h}};
        for (int f = 0; f < 6; f++) {
            int fw = faces[f][2] * FINE, fh = faces[f][3] * FINE;
            for (int y = 0; y < fh; y++)
                for (int x = 0; x < fw; x++) {
                    int c = paint.at(f, x, y, fw, fh);
                    if (c >= 0) img.setRGB(faces[f][0] * FINE + x, faces[f][1] * FINE + y,
                            0xFF000000 | EntityArt.shade(c, rng.nextInt(-3, 4)));
                }
        }
    }

    /** Muscle : modelé en rondeur, clair en haut au centre, ombré vers les bords et le bas. */
    private static int muscle(int face, int x, int y, int w, int h) {
        if (face == BOTTOM) return SKIN_D;
        double dx = (x - (w - 1) / 2.0) / (w / 2.0), dy = (y - h * 0.35) / (h * 0.75);
        int light = (int) (30 - 48 * (dx * dx + dy * dy * 0.6));
        return EntityArt.shade(SKIN, Math.max(-34, Math.min(30, light)) / 4 * 4);
    }

    /** Galon à triangles entre deux liserés ({@code y} de 0 à {@code height - 1}). */
    private static int trim(int x, int y, int height) {
        if (y == 0 || y == height - 1) return PURPLE_L;
        int tooth = Math.abs(Math.floorMod(x, 6) - 3);
        return tooth <= (y - 1) * 3 / Math.max(1, height - 2) ? PURPLE_L : PURPLE;
    }

    private static int cloth(int x) {
        return switch (Math.floorMod(x, 11)) { case 0, 1 -> CLOTH_L; case 6 -> CLOTH_D; default -> CLOTH; };
    }

    /** Arabesque anguleuse de la tunique : chevrons emboîtés autour d'une colonne. */
    private static boolean rune(int x, int y, int w) {
        int d = Math.abs(2 * x - (w - 1)) / 2;
        return d <= 8 && (Math.floorMod(y - d, 9) < 2 && d > 1 || d >= 7 && d <= 8 && y % 6 < 4 || d < 1 && y % 9 > 4);
    }

    static BufferedImage skin() {
        img = new BufferedImage(256 * FINE, 128 * FINE, BufferedImage.TYPE_INT_ARGB);
        rng = new SplittableRandom(5);
        // tête : front et joues tatoués, sourcils froncés, regard blanc, mâchoire carrée
        String[] face = {
                "DssssIIIIIIssssD",
                "ssIsssIIIIsssIss",
                "sIIssssIIssssIIs",
                "sIssssssssssssIs",
                "ddddsssIIsssdddd",
                "sddddsDssDsdddds",
                "sDwwkwDssDwkwwDs",
                "ssDDDDsssDDDDDss",
                "IssssssLDsssssssI",
                "IIsssssLDsssssII",
                "sIIsssDLLDsssIIs",
                "ssIsDDDDDDDDsIss",
                "sssDmmmmmmmmDsss",
                "DsssDDDDDDDDsssD",
                "DDssssIIIIssssDD",
                "DDDsssIIIIsssDDD"};
        box(224, 0, 8, 8, 8, (f, x, y, w, h) -> {
            if (f == FRONT) return switch (face[y].charAt(x)) {
                case 'I' -> INK;
                case 'D' -> SKIN_D;
                case 'd' -> 0x1C1014;
                case 'L' -> SKIN_L;
                case 'w' -> 0xFBF8FF;
                case 'k' -> 0x8A5CFF;
                case 'm' -> 0x45201E;
                default -> SKIN;
            };
            return f == BOTTOM ? SKIN_D : CLOTH_D;
        });
        // capuche ouverte devant, bordée du galon à triangles
        box(184, 0, 10, 10, 10, (f, x, y, w, h) -> {
            if (f == FRONT) {
                int edge = Math.min(Math.min(x, w - 1 - x), y);
                return edge < 4 ? trim(x + y, edge, 4) : edge < 5 ? CLOTH_D : -1;
            }
            if (f == BOTTOM) return -1;
            if (f != TOP && y >= h - 3) return trim(x, y - (h - 3), 3);
            return cloth(x + y / 5);
        });
        // buste : colonne d'arabesques devant, grand motif dans le dos
        box(0, 0, 22, 11, 11, (f, x, y, w, h) -> {
            if (f == FRONT && rune(x, y, w)) return PURPLE_L;
            int m = Math.abs(x - w / 2) + Math.abs(y - h / 2);
            if (f == BACK && (m == 10 || m == 9 || m == 4)) return PURPLE;
            return f == BOTTOM ? CLOTH_D : cloth(x);
        });
        // pectoraux : deux masses bombées bien lisibles, galon à l'intérieur, ombre nette dessous
        box(176, 24, 10, 7, 2, (f, x, y, w, h) -> {
            if (f == TOP) return CLOTH_L;
            if (f != FRONT) return CLOTH_D;
            if (y >= h - 2) return PURPLE;
            if (x < 2 || x >= w - 2) return PURPLE;
            double dx = (x - (w - 1) / 2.0) / (w / 2.0), dy = (y - h * 0.3) / (double) h;
            double r = dx * dx + dy * dy * 2.2;
            return r < 0.18 ? 0x564A66 : r < 0.45 ? CLOTH_L : r < 0.75 ? CLOTH : CLOTH_D;
        });
        // trapèzes
        box(0, 24, 16, 3, 9, (f, x, y, w, h) -> f == TOP ? CLOTH_L : cloth(x));
        // pèlerine sur les épaules, au galon large
        box(66, 0, 26, 5, 13, (f, x, y, w, h) -> f == TOP ? cloth(x) : f == BOTTOM ? CLOTH_D
                : y >= h - 5 ? trim(x, y - (h - 5), 5) : cloth(x));
        // taille
        box(50, 24, 13, 8, 8, (f, x, y, w, h) -> f == FRONT && rune(x, y + 4, w) ? PURPLE_L : cloth(x));
        // ceinture d'or gravée de grecques
        box(92, 24, 14, 2, 9, (f, x, y, w, h) -> f == TOP || f == BOTTOM ? GOLD_D : y == 0 ? GOLD_L : y == h - 1 ? GOLD_D
                : x % 4 == 0 || x % 4 == 2 && y == 1 ? GOLD_D : GOLD);
        // collier : rang de plaques gravées en V, médaillon à l'œil triangulaire, pendeloques
        box(138, 24, 18, 14, 1, (f, x, y, w, h) -> {
            if (f != FRONT) return -1;
            double cx = x - (w - 1) / 2.0, ax = Math.abs(cx);
            // médaillon central
            if (y >= 11 && y <= 21 && ax <= 8 - Math.max(0, y - 16) * 1.5) {
                boolean rim = y == 11 || ax > 7 - Math.max(0, y - 16) * 1.5;
                if (rim) return GOLD_D;
                if (y >= 13 && y <= 18 && ax <= 18 - y) return ax <= 16 - y && y > 13 ? PURPLE_L : GOLD_D;
                return y == 12 ? GOLD_L : GOLD;
            }
            // les deux branches du V : plaques carrées à spirale
            double line = 18 - ax * 0.95;                    // hauteur de la branche à cette distance du centre
            if (ax >= 6 && y >= line - 4 && y <= line + 2) {
                int plate = (int) ((ax - 6) % 5);
                if (plate == 4) return -1;
                int py = (int) (y - (line - 4));
                if (plate == 0 || py == 0) return GOLD_L;
                if (plate == 3 || py >= 6) return GOLD_D;
                return plate == 2 && py >= 2 && py <= 4 ? GOLD_D : GOLD;
            }
            // pendeloques sous les plaques et le médaillon
            if ((int) ax % 4 == 1 && ax < 14 && y > line + 2 && y < line + 8 + (ax < 6 ? 2 : 0) && y > 19 - ax)
                return y >= line + 6 ? GOLD_L : GOLD;
            return -1;
        });
        // épaules : manche large au galon
        box(144, 0, 10, 10, 10, (f, x, y, w, h) -> {
            if (f == TOP) return x < 2 || y < 2 || x >= w - 2 || y >= h - 2 ? PURPLE : CLOTH_L;
            if (f == BOTTOM) return CLOTH_D;
            return y >= h - 6 ? trim(x, y - (h - 6), 6) : y < 3 ? CLOTH_L : cloth(x);
        });
        // revers de manche
        box(0, 44, 11, 4, 11, (f, x, y, w, h) -> f == TOP || f == BOTTOM ? CLOTH_D : trim(x, y, h));
        // avant-bras nus : deux lignes d'écriture tatouée
        String[] glyphs = {"X.XXX..X.X..XXX.", "X.X.X.XX.XX...X.", "XXX.X..X.X.X.XX."};
        box(200, 24, 8, 10, 8, (f, x, y, w, h) -> {
            int row = y >= 5 && y < 8 ? y - 5 : y >= 10 && y < 13 ? y - 10 : -1;
            if (row >= 0 && x > 0 && x < w - 1 && f != BOTTOM && f != TOP && glyphs[row].charAt((x + (y > 8 ? 5 : 0)) % 16) == 'X')
                return INK;
            return muscle(f, x, y, w, h);
        });
        // poings : phalanges, doigts repliés, grande croix tatouée
        box(44, 44, 9, 8, 9, (f, x, y, w, h) -> {
            if (f == FRONT && y >= 8) return x % 4 == 0 ? SKIN_D : x % 4 == 2 && y < 10 ? SKIN_L : muscle(f, x, y, w, h);
            if (f == FRONT && y == 7) return SKIN_D;
            if ((f == LEFT || f == RIGHT) && y < 11 && (Math.abs(x - 4 - y) <= 1 || Math.abs(14 - x - y) <= 1) && y > 1) return INK;
            return muscle(f, x, y, w, h);
        });
        // cuisses et mollets : musculature et tatouages en losange
        box(80, 44, 9, 10, 9, (f, x, y, w, h) -> {
            int m = Math.abs(x - w / 2) + Math.abs(y - h / 2);
            return f != TOP && f != BOTTOM && (m == 7 || m == 3) ? INK : muscle(f, x, y, w, h);
        });
        box(116, 44, 7, 9, 7, (f, x, y, w, h) -> y >= h - 3 ? (y == h - 3 ? GOLD : SKIN_D)
                : f != TOP && (y == 5 || y == 8) && x % 4 < 2 ? INK : muscle(f, x, y, w, h));
        // tablier : arabesques, galons, bas déchiré
        box(144, 44, 10, 17, 1, (f, x, y, w, h) -> {
            if (f != FRONT && f != BACK) return -1;
            if (y > h - 8 && (x / 2 * 7 + y / 3) % 5 < (y - (h - 8)) / 2) return -1;
            if (x < 4) return trim(y, x, 4);
            if (x >= w - 4) return trim(y, w - 1 - x, 4);
            return rune(x, y, w) ? PURPLE_L : cloth(x);
        });
        // jupe de la tunique : galon à triangles et bas déchiré
        box(0, 75, 19, 9, 10, (f, x, y, w, h) -> {
            if (f == TOP) return CLOTH_D;
            if (f == BOTTOM) return -1;
            if (y > h - 4 && (x / 2 * 5 + x / 7) % 4 < y - (h - 4)) return -1;
            if (y >= h - 9 && y < h - 4) return trim(x, y - (h - 9), 5);
            return cloth(x);
        });
        // cape en lambeaux
        box(166, 44, 24, 30, 1, (f, x, y, w, h) -> {
            if (f != FRONT && f != BACK) return -1;
            int column = x / 3, torn = (column * 13 + column / 3 * 7) % 17;
            if (y > h - 3 - torn) return -1;
            if (x < 5) return trim(y, x, 5);
            if (x >= w - 5) return trim(y, w - 1 - x, 5);
            return cloth(x + y / 17);
        });
        return img;
    }
}
