package com.ygocraft.tools;

import com.ygocraft.tools.ItemArt.Sheet;

import java.io.IOException;
import java.nio.file.Path;
import java.util.SplittableRandom;

/** Textures originales du Royaume des ombres (16×16, noir et gris) et tenue du Gardien. */
public final class ShadowArt {
    private ShadowArt() {}

    public static void main(String[] args) throws IOException {
        writeAll(Path.of(args.length > 0 ? args[0] : "../mod/src/main/resources/assets/ygocraft"));
    }

    public static void writeAll(Path assets) throws IOException {
        Path b = assets.resolve("textures/block");
        save(b, "shadow_sand", grain(0x2A2A2F, 7, 1));
        Sheet ash = grain(0x66666B, 9, 2);
        specks(ash, 0x8A8A8E, 14, 3);
        specks(ash, 0x48484D, 14, 4);
        save(b, "ash_block", ash);
        Sheet dirt = grain(0x2F2A2A, 8, 40);
        specks(dirt, 0x4A4242, 20, 41);
        specks(dirt, 0x17151A, 24, 42);
        save(b, "shadow_dirt", dirt);
        save(b, "ash_gravel", pebbles(43));
        Sheet pale = grain(0x9C9AA2, 6, 50);
        specks(pale, 0xB9B7C0, 16, 51);
        specks(pale, 0x77757E, 12, 52);
        save(b, "pale_sand", pale);
        Sheet paleBark = grain(0xB4B2BA, 6, 53);
        for (int x = 1; x < 16; x += 4) paleBark.fill(x, x % 3, 1, 11, argb(0x85838D, 0));
        save(b, "pale_log", paleBark);
        save(b, "pale_log_top", rings(0xC2C0C8, 0x807E88, 54));
        Sheet paleBricks = grain(0xB0AEB8, 5, 55);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++)
                if (y % 8 == 7 || (x + (y / 8) * 8) % 16 == 15) paleBricks.px(x, y, argb(0x77757F, 0));
                else if (y % 8 == 0) paleBricks.px(x, y, argb(0xC9C7D0, 0));
        save(b, "pale_bricks", paleBricks);
        save(b, "gloom_stone", stone(5));
        Sheet bricks = bricks(6);
        save(b, "gloom_bricks", bricks);
        Sheet cracked = bricks(6);
        crack(cracked, 3, 2, 7);
        crack(cracked, 11, 7, 8);
        crack(cracked, 6, 11, 9);
        save(b, "cracked_gloom_bricks", cracked);
        save(b, "rune_stone", rune());
        save(b, "dead_log", bark(10));
        save(b, "dead_log_top", rings(0x6A625C, 0x3C3733, 11));
        save(b, "dead_planks", planks(12));
        save(b, "dead_branch", bark(13));
        save(b, "dead_leaves", leaves());
        save(b, "ancient_bone", boneSide(14));
        save(b, "ancient_bone_top", rings(0xCFC8B6, 0x8E8675, 15));
        save(b, "ancient_skull", bone(16));
        save(b, "ancient_skull_front", skullFace(16));
        save(b, "bone_litter", litter());
        save(b, "ash_tuft", tuft());
        save(b, "soul_crystal", crystal());
        liquid(assets, "black_water", 0x121218, 0x3A3A48, 0xE4);
        liquid(assets, "blood", 0x5E060A, 0x9C1218, 0xEC);
        sky(assets);
        ItemArt.png(assets.resolve("textures/entity/wraith.png"), wraith());
        ItemArt.png(assets.resolve("textures/item/soul_fragment.png"), soul());
        for (int i = 0; i < 32; i++)
            ItemArt.png(assets.resolve(String.format("textures/item/soul_compass_%02d.png", i)), compass(i));
        ItemArt.png(assets.resolve("textures/entity/shadow_guardian.png"), GuardianArt.skin());
        // duellistes errants du royaume : la même tenue, veste noire
        for (var d : com.ygocraft.core.duelist.DuelistRoster.ALL)
            ItemArt.png(assets.resolve(d.texturePath().replace(".png", "_shadow.png")),
                    EntityArt.duelist(new com.ygocraft.core.duelist.DuelistPersona(d.id(), d.name(), d.archetype(), d.skin(),
                            d.hair(), 0x17171B, d.accent(), d.pants(), d.boots())));
    }

    /** Spectre (64×64) : tunique noire, visage d'ombre sous la capuche, mains pâles, bas en lambeaux. */
    private static java.awt.image.BufferedImage wraith() {
        var img = new java.awt.image.BufferedImage(64, 64, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        SplittableRandom r = new SplittableRandom(99);
        cloth(img, r, 16, 16, 24, 16, 0x1B1B21);                      // buste
        cloth(img, r, 40, 16, 16, 14, 0x202027);                      // manches
        cloth(img, r, 0, 34, 32, 18, 0x16161B);                       // bas de la tunique
        for (int x = 0; x < 32; x++)                                  // lambeaux : le bas des quatre faces est déchiqueté
            for (int y = 51 - r.nextInt(6); y < 52; y++) img.setRGB(x, y, 0);
        cloth(img, r, 0, 0, 32, 16, 0x050506);                        // l'intérieur de la capuche : on ne voit rien
        cloth(img, r, 32, 0, 32, 16, 0x222229);                       // capuche
        for (int y = 9; y < 16; y++) for (int x = 41; x < 47; x++) img.setRGB(x, y, 0);      // son ouverture
        cloth(img, r, 52, 34, 8, 7, 0xA9B4BC);                        // mains
        return img;
    }

    private static void cloth(java.awt.image.BufferedImage img, SplittableRandom r, int x0, int y0, int w, int h, int rgb) {
        for (int y = y0; y < y0 + h; y++)
            for (int x = x0; x < x0 + w; x++) img.setRGB(x, y, argb(rgb, (x % 3 == 0 ? -5 : 0) + r.nextInt(-3, 4)));
    }

    /** Fragment d'âme : une flamme violette à la queue enroulée, cœur clair, deux yeux. */
    private static java.awt.image.BufferedImage soul() {
        String[] art = {
                "................",
                ".........o......",
                "........oxo.....",
                "........oxo.....",
                "......oooxxo....",
                ".....oxxxxxxo...",
                "....oxxllllxxo..",
                "...oxxllwwllxo..",
                "...oxlwwwwwwlo..",
                "...oxlwkwwkwlo..",
                "...oxllwwwwlxo..",
                "....oxllwwlxo...",
                ".....oxxllxo....",
                "..o...oxxxo.....",
                "..oo.oxxoo......",
                "...ooooo........"};
        var img = new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                int c = switch (art[y].charAt(x)) {
                    case 'o' -> 0xFF3B1463;
                    case 'x' -> 0xFF7A35C9;
                    case 'l' -> 0xFFB47CFF;
                    case 'w' -> 0xFFEBD9FF;
                    case 'k' -> 0xFF2A0B4A;
                    default -> 0;
                };
                img.setRGB(x, y, c);
            }
        return img;
    }

    /** Boussole des âmes : boîtier sombre cerclé de violet ; image 16 = aiguille vers le haut (comme le jeu). */
    private static java.awt.image.BufferedImage compass(int frame) {
        var img = new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                double d = Math.hypot(x - 7.5, y - 7.5);
                if (d > 7.6) continue;
                img.setRGB(x, y, d > 6.5 ? 0xFF2A0F4A : d > 5.4 ? (x + y < 15 ? 0xFFB47CFF : 0xFF7A35C9)
                        : d > 4.6 ? 0xFF120A1C : 0xFF1F1530);
            }
        double a = 2 * Math.PI * (frame - 16) / 32;
        for (double k = -3.5; k <= 4.5; k += 0.5) {
            int x = (int) Math.floor(8 + Math.sin(a) * k), y = (int) Math.floor(8 - Math.cos(a) * k);
            img.setRGB(x, y, k > 2.5 ? 0xFFF1E6FF : k > 0 ? 0xFFC45CFF : 0xFF6E6A7E);
        }
        img.setRGB(7, 7, 0xFFEBD9FF);
        return img;
    }

    /** Astres du ciel (64×64, fond transparent). */
    private static void sky(Path assets) throws IOException {
        Path dir = assets.resolve("textures/environment/celestial");
        ItemArt.png(dir.resolve("shadow_crescent.png"), body((x, y, d) -> d <= 26 && Math.hypot(x - 11, y + 7) > 23
                ? shaded(0xD9DAE4, x, y, 26) : d < 31 ? alpha(0x8E90A8, (31 - d) / 31 * 0.5) : 0));
        ItemArt.png(dir.resolve("shadow_red_moon.png"), body((x, y, d) -> d <= 22
                ? shaded(crater(x, y) ? 0x6E1116 : 0x9C1C22, x, y, 22) : d < 31 ? alpha(0x8A1218, (31 - d) / 31) : 0));
        ItemArt.png(dir.resolve("shadow_dead_sun.png"), body((x, y, d) -> {
            if (d <= 17) return 0xFF000000 | 0x040406;
            double rays = 0.6 + 0.4 * Math.sin(Math.atan2(y, x) * 11);
            return d < 32 ? alpha(0xC9C6D8, Math.pow((32 - d) / 15, 2) * rays) : 0;
        }));
        ItemArt.png(dir.resolve("shadow_ringed.png"), planet(0x6E6A78, 0xB6B2C2, 16));
        ItemArt.png(dir.resolve("shadow_ringed_small.png"), planet(0x57606C, 0x8E98A6, 14));
    }

    private interface Pixel { int at(double x, double y, double d); }

    private static java.awt.image.BufferedImage body(Pixel pixel) {
        var img = new java.awt.image.BufferedImage(64, 64, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 64; y++)
            for (int x = 0; x < 64; x++) img.setRGB(x, y, pixel.at(x - 31.5, y - 31.5, Math.hypot(x - 31.5, y - 31.5)));
        return img;
    }

    /** Planète à bandes avec un anneau penché, devant elle en bas et derrière en haut. */
    private static java.awt.image.BufferedImage planet(int rock, int ring, int radius) {
        return body((x, y, d) -> {
            double u = x * 0.92 + y * 0.39, v = -x * 0.39 + y * 0.92, r = Math.hypot(u, v * 3.4);
            boolean onRing = r > radius * 1.25 && r < radius * 1.95 && !(r > radius * 1.55 && r < radius * 1.65);
            if (onRing && (v > 0 || d > radius)) return alpha(ring, r < radius * 1.55 ? 0.95 : 0.6);
            if (d > radius) return 0;
            return shaded(Math.floorMod((int) Math.floor(v / 4), 2) == 0 ? rock : EntityArt.shade(rock, -18), x, y, radius);
        });
    }

    private static boolean crater(double x, double y) {
        return Math.hypot(x + 7, y - 4) < 5 || Math.hypot(x - 8, y + 9) < 4 || Math.hypot(x - 5, y - 11) < 3;
    }

    private static int alpha(int rgb, double a) { return (int) (255 * Math.max(0, Math.min(1, a))) << 24 | rgb; }

    /** Éclairage venant du haut à gauche. */
    private static int shaded(int rgb, double x, double y, double radius) {
        return argb(rgb, (int) (-(x + y) / radius * 28));
    }

    /** Textures animées d'un liquide (16 images : immobile 16×16, écoulement 32×32) et icône de son seau. */
    private static void liquid(Path assets, String name, int dark, int light, int alpha) throws IOException {
        for (boolean flow : new boolean[]{false, true}) {
            int size = flow ? 32 : 16, frames = 16;
            var img = new java.awt.image.BufferedImage(size, size * frames, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            for (int f = 0; f < frames; f++)
                for (int y = 0; y < size; y++)
                    for (int x = 0; x < size; x++) {
                        double t = 2 * Math.PI * f / frames, u = 2 * Math.PI * x / 16, v = 2 * Math.PI * y / 16;
                        double wave = flow ? Math.sin(v - 2 * t + Math.sin(u)) + Math.sin(2 * u + v - t)
                                : Math.sin(u + Math.sin(v + t)) + Math.sin(v * 2 - t + Math.cos(u));
                        int rgb = wave > 1.1 ? light : wave > 0.2 ? mix(dark, light) : dark;
                        img.setRGB(x, f * size + y, alpha << 24 | rgb);
                    }
            String file = name + (flow ? "_flow" : "_still");
            ItemArt.png(assets.resolve("textures/block/" + file + ".png"), img);
            ItemArt.write(assets.resolve("textures/block/" + file + ".png.mcmeta"), "{\n  \"animation\": {\"frametime\": 3}\n}\n");
        }
        // le seau est celui du jeu (modèle) : on ne dessine que le liquide, aux mêmes pixels que dans le seau d'eau
        String[] liquid = {".....ccffff.....", "...cabeddbbac...", "...aeggedgdea...", ".....adeeda....."};
        Sheet s = new Sheet(16);
        for (int y = 0; y < liquid.length; y++)
            for (int x = 0; x < 16; x++) {
                int tone = liquid[y].charAt(x) - 'a';                                   // a = le plus sombre, g = le reflet
                if (tone >= 0) s.px(x, y + 2, 0xFF000000 | blend(dark, light, tone / 4.0));
            }
        ItemArt.png(assets.resolve("textures/item/" + name + "_bucket.png"), s.img);
    }

    private static int blend(int a, int b, double t) {
        int rgb = 0;
        for (int shift = 16; shift >= 0; shift -= 8)
            rgb |= Math.clamp(Math.round((a >> shift & 255) * (1 - t) + (b >> shift & 255) * t), 0, 255) << shift;
        return rgb;
    }

    private static int mix(int a, int b) { return ((a >> 1) & 0x7F7F7F) + ((b >> 1) & 0x7F7F7F); }

    private static void save(Path dir, String name, Sheet s) throws IOException { ItemArt.png(dir.resolve(name + ".png"), s.img); }

    private static int argb(int rgb, int delta) { return 0xFF000000 | EntityArt.shade(rgb, delta); }

    private static Sheet grain(int rgb, int spread, int seed) {
        Sheet s = new Sheet(16);
        SplittableRandom r = new SplittableRandom(seed);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) s.px(x, y, argb(rgb, r.nextInt(-spread, spread + 1)));
        return s;
    }

    private static void specks(Sheet s, int rgb, int n, int seed) {
        SplittableRandom r = new SplittableRandom(seed);
        for (int i = 0; i < n; i++) s.px(r.nextInt(16), r.nextInt(16), argb(rgb, 0));
    }

    private static Sheet stone(int seed) {
        Sheet s = grain(0x45454D, 6, seed);
        SplittableRandom r = new SplittableRandom(seed * 31L);
        for (int i = 0; i < 9; i++) {                                  // veines horizontales
            int x = r.nextInt(16), y = r.nextInt(16), w = r.nextInt(2, 6), d = i % 3 == 0 ? 14 : -14;
            for (int k = 0; k < w; k++) s.px((x + k) % 16, y, argb(0x45454D, d));
        }
        return s;
    }

    /** Cailloux gris serrés sur fond sombre. */
    private static Sheet pebbles(int seed) {
        Sheet s = grain(0x2C2C31, 5, seed);
        SplittableRandom r = new SplittableRandom(seed);
        for (int i = 0; i < 26; i++) {
            int x = r.nextInt(16), y = r.nextInt(16), rgb = r.nextBoolean() ? 0x5C5C63 : 0x45454C;
            s.fill(x, y, 3, 2, argb(rgb, 0));
            s.fill(x, y, 2, 1, argb(rgb, 16));
        }
        return s;
    }

    private static Sheet bricks(int seed) {
        Sheet s = grain(0x4C4C54, 5, seed);
        for (int y = 0; y < 16; y++) {
            int row = y / 4, shift = row % 2 == 0 ? 0 : 4;
            for (int x = 0; x < 16; x++) {
                if (y % 4 == 3 || (x + shift) % 8 == 7) s.px(x, y, argb(0x26262B, 0));
                else if (y % 4 == 0) s.px(x, y, argb(0x4C4C54, 14));
            }
        }
        return s;
    }

    private static void crack(Sheet s, int x, int y, int seed) {
        SplittableRandom r = new SplittableRandom(seed);
        for (int i = 0; i < 6; i++) {
            s.px(x, y, argb(0x1A1A1E, 0));
            x += r.nextInt(-1, 2);
            y += 1;
        }
    }

    private static Sheet rune() {
        Sheet s = stone(20);
        s.border(0, 0, 16, 16, argb(0x2A2A30, 0));
        String[] glyph = {"...##...", "..#..#..", ".#.##.#.", ".#.##.#.", "..#..#..", "...##...", "..####..", ".#....#."};
        for (int y = 0; y < 8; y++)
            for (int x = 0; x < 8; x++) if (glyph[y].charAt(x) == '#') s.fill(x + 4, y + 4, 1, 1, argb(0xD8D8E8, 0));
        return s;
    }

    private static Sheet bark(int seed) {
        Sheet s = grain(0x4E4743, 5, seed);
        SplittableRandom r = new SplittableRandom(seed * 7L);
        for (int x = 0; x < 16; x += r.nextInt(2, 4)) {
            int len = r.nextInt(6, 16), y0 = r.nextInt(16);
            for (int k = 0; k < len; k++) s.px(x, (y0 + k) % 16, argb(0x2C2725, r.nextInt(-4, 5)));
            s.px((x + 1) % 16, y0, argb(0x6E6660, 0));
        }
        return s;
    }

    private static Sheet rings(int light, int dark, int seed) {
        Sheet s = grain(light, 5, seed);
        for (int k = 0; k < 16; k += 3) if (k < 8) s.border(k, k, 16 - 2 * k, 16 - 2 * k, argb(dark, 0));
        s.fill(7, 7, 2, 2, argb(dark, -20));
        return s;
    }

    private static Sheet planks(int seed) {
        Sheet s = grain(0x5C5450, 5, seed);
        for (int y = 3; y < 16; y += 4) s.fill(0, y, 16, 1, argb(0x2E2926, 0));
        int[] joints = {5, 12, 2, 9};
        for (int row = 0; row < 4; row++) s.fill(joints[row], row * 4, 1, 3, argb(0x3A3431, 0));
        return s;
    }

    private static Sheet bone(int seed) {
        Sheet s = grain(0xBFB8A8, 8, seed);
        specks(s, 0x8E8675, 16, seed + 1);
        return s;
    }

    private static Sheet boneSide(int seed) {
        Sheet s = bone(seed);
        for (int x = 2; x < 16; x += 5) s.fill(x, 1, 1, 13, argb(0x948C7C, 0));
        s.fill(0, 0, 16, 1, argb(0xDAD4C4, 0));
        s.fill(0, 15, 16, 1, argb(0x6E675A, 0));
        return s;
    }

    private static Sheet skullFace(int seed) {
        Sheet s = bone(seed);
        int black = argb(0x141416, 0);
        s.fill(2, 5, 4, 4, black);                                     // orbites
        s.fill(10, 5, 4, 4, black);
        s.fill(7, 10, 2, 2, black);                                    // nez
        for (int x = 3; x < 13; x += 2) s.fill(x, 13, 1, 3, black);    // dents
        return s;
    }

    /** Os épars sur fond transparent (modèle en croix). */
    private static Sheet litter() {
        Sheet s = new Sheet(16);
        int light = argb(0xD6D0C0, 0), dark = argb(0x918978, 0);
        for (int i = 0; i < 7; i++) {                                  // os dressé en biais
            s.px(3 + i / 2, 15 - i, light);
            s.px(4 + i / 2, 15 - i, dark);
        }
        s.fill(5, 8, 3, 2, light);
        for (int i = 0; i < 5; i++) s.px(9 + i, 15 - i / 2, light);
        s.fill(13, 12, 2, 2, light);
        s.fill(8, 15, 2, 1, dark);
        return s;
    }

    private static Sheet tuft() {
        Sheet s = new Sheet(16);
        int[][] blades = {{2, 8, -1}, {4, 5, 0}, {6, 9, -1}, {8, 4, 1}, {10, 7, 0}, {12, 6, 1}, {13, 10, 1}};
        for (int[] b : blades)
            for (int y = b[1]; y < 16; y++) s.px(b[0] + b[2] * ((16 - y) / 4), y, argb(0x8B857E, (15 - y) * 3 - 20));
        return s;
    }

    /** Feuilles de cendre : grises, trouées (transparence). */
    private static Sheet leaves() {
        Sheet s = new Sheet(16);
        SplittableRandom r = new SplittableRandom(77);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++)
                if (r.nextInt(10) > 2) s.px(x, y, argb(r.nextInt(3) == 0 ? 0x77737A : 0x56535A, r.nextInt(-10, 11)));
        return s;
    }

    private static Sheet crystal() {
        Sheet s = new Sheet(16);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                int facet = (x + y) / 5 % 3 * 22 + (x - y + 16) / 6 % 2 * 14;
                s.px(x, y, argb(0xA9AEC4, facet - 20));
            }
        s.border(0, 0, 16, 16, argb(0x63677C, 0));
        for (int i = 3; i < 8; i++) s.px(i, 10 - i, argb(0xF4F6FF, 0));
        return s;
    }
}
