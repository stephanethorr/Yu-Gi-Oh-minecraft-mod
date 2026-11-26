package com.ygocraft.tools;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.SplittableRandom;

/**
 * Textures des PNJ (format de skin de joueur 64×64, couche de base + couche « chapeau » de la tête) : tenues
 * originales, dessinées pixel par pixel avec un léger grain pour le style Minecraft.
 * Usage : {@code java com.ygocraft.tools.EntityArt <assets/ygocraft>}.
 */
public final class EntityArt {
    private EntityArt() {}

    /** Peintre de skin : une face = un rectangle de la grille 64×64. */
    static final class Skin {
        final BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        final SplittableRandom rng = new SplittableRandom(7);

        void rect(int x, int y, int w, int h, int rgb, int grain) {
            for (int j = 0; j < h; j++)
                for (int i = 0; i < w; i++) img.setRGB(x + i, y + j, 0xFF000000 | shade(rgb, grain == 0 ? 0 : rng.nextInt(-grain, grain + 1)));
        }

        void px(int x, int y, int rgb) { img.setRGB(x, y, 0xFF000000 | rgb); }

        /** Pavé de 6 faces (dessus, dessous, droite, devant, gauche, dos) au format skin : origine u,v, taille w×h×d. */
        void box(int u, int v, int w, int h, int d, int rgb, int grain) {
            rect(u + d, v, w, d, rgb, grain);              // dessus
            rect(u + d + w, v, w, d, rgb, grain);          // dessous
            rect(u, v + d, d, h, rgb, grain);              // droite
            rect(u + d, v + d, w, h, rgb, grain);          // devant
            rect(u + d + w, v + d, d, h, rgb, grain);      // gauche
            rect(u + d + w + d, v + d, w, h, rgb, grain);  // dos
        }

        /** Bande horizontale sur les 4 faces latérales d'un pavé (lignes {@code from}..{@code to} de la hauteur). */
        void band(int u, int v, int w, int h, int d, int from, int to, int rgb, int grain) {
            int y = v + d + from, n = to - from + 1;
            rect(u, y, d, n, rgb, grain);
            rect(u + d, y, w, n, rgb, grain);
            rect(u + d + w, y, d, n, rgb, grain);
            rect(u + d + w + d, y, w, n, rgb, grain);
        }
    }

    static int shade(int rgb, int delta) {
        int r = clamp(((rgb >> 16) & 0xFF) + delta), g = clamp(((rgb >> 8) & 0xFF) + delta), b = clamp((rgb & 0xFF) + delta);
        return (r << 16) | (g << 8) | b;
    }

    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }

    /**
     * Marchand de boosters : manteau violet à liserés dorés, ceinture et sacoche, pièce « œil » sur la poitrine,
     * chapeau à large bande dorée, pantalon sombre et bottes de voyage.
     */
    static BufferedImage merchant() {
        Skin s = new Skin();
        int skin = 0xC69071, hair = 0x4A2E1A, coat = 0x5B2A86, coatDark = 0x3E1C5E, gold = 0xE0B23A, goldDark = 0x9C7420,
                pants = 0x2B2238, boots = 0x5A3A22, white = 0xF2F2F2, eye = 0x2B4F7A;
        // tête : peau, cheveux sur le dessus / l'arrière / le haut des côtés
        s.box(0, 0, 8, 8, 8, skin, 6);
        s.rect(8, 0, 8, 8, hair, 8);                                 // dessus
        s.rect(24, 8, 8, 8, hair, 8);                                // arrière
        s.rect(0, 8, 8, 3, hair, 8);
        s.rect(16, 8, 8, 3, hair, 8);
        s.rect(8, 8, 8, 2, hair, 8);                                 // frange
        s.px(9, 12, white); s.px(10, 12, eye); s.px(13, 12, eye); s.px(14, 12, white);   // yeux
        s.rect(9, 11, 2, 1, hair, 0); s.rect(13, 11, 2, 1, hair, 0);                     // sourcils
        s.rect(11, 13, 2, 1, shade(skin, -25), 0);                                       // nez
        s.rect(10, 14, 4, 1, 0x7A4030, 0);                                               // sourire
        s.rect(9, 15, 6, 1, shade(hair, 10), 4);                                         // barbe courte
        // chapeau (couche de surcouche de la tête) : calotte violette + large bande dorée
        s.rect(40, 0, 8, 8, coatDark, 6);                            // dessus
        s.band(32, 0, 8, 8, 8, 0, 2, coatDark, 6);
        s.band(32, 0, 8, 8, 8, 3, 3, gold, 10);
        // corps : manteau, liseré central doré, ceinture, pièce sur la poitrine
        s.box(16, 16, 8, 12, 4, coat, 8);
        s.rect(23, 20, 2, 12, gold, 8);                              // liseré (devant)
        s.band(16, 16, 8, 12, 4, 7, 8, 0x3A2414, 6);                 // ceinture
        s.rect(23, 27, 2, 2, gold, 0);                               // boucle
        s.rect(20, 21, 3, 3, goldDark, 0); s.px(21, 22, gold);       // pièce « œil » (épaule gauche du manteau)
        s.rect(33, 27, 3, 4, 0x6B4A2A, 6);                           // sacoche (dos)
        s.band(16, 16, 8, 12, 4, 10, 11, coatDark, 6);               // bas du manteau
        // bras : manches violettes à revers dorés, mains
        for (int[] a : new int[][]{{40, 16}, {32, 48}}) {
            s.box(a[0], a[1], 4, 12, 4, coat, 8);
            s.band(a[0], a[1], 4, 12, 4, 8, 8, gold, 8);
            s.band(a[0], a[1], 4, 12, 4, 9, 11, skin, 6);
            s.rect(a[0] + 8, a[1], 4, 4, skin, 6);                   // paume (dessous)
        }
        // jambes : pantalon sombre, bottes
        for (int[] l : new int[][]{{0, 16}, {16, 48}}) {
            s.box(l[0], l[1], 4, 12, 4, pants, 8);
            s.band(l[0], l[1], 4, 12, 4, 8, 11, boots, 8);
            s.rect(l[0] + 8, l[1], 4, 4, shade(boots, -20), 4);     // semelle
        }
        return s.img;
    }

    /**
     * Duelliste errant (personnage ORIGINAL, {@link com.ygocraft.core.duelist.DuelistRoster}) : tenue aux couleurs de son
     * personnage + un accessoire propre à son archétype (écharpe, chapeau pointu, casque, capuche, bandana, lunettes,
     * couronne de feuilles, mèches de feu) et un petit Duel Disk au bras gauche.
     */
    static BufferedImage duelist(com.ygocraft.core.duelist.DuelistPersona p) {
        Skin s = new Skin();
        int skin = p.skin(), hair = p.hair(), coat = p.coat(), accent = p.accent(), pants = p.pants(), boots = p.boots(),
                white = 0xF2F2F2, eye = 0x2A2A40;
        s.box(0, 0, 8, 8, 8, skin, 6);
        s.rect(8, 0, 8, 8, hair, 8);
        s.rect(24, 8, 8, 8, hair, 8);
        s.rect(0, 8, 8, 4, hair, 8);
        s.rect(16, 8, 8, 4, hair, 8);
        s.rect(8, 8, 8, 2, hair, 8);
        s.px(9, 12, white); s.px(10, 12, eye); s.px(13, 12, eye); s.px(14, 12, white);
        s.rect(9, 11, 2, 1, shade(hair, -10), 0); s.rect(13, 11, 2, 1, shade(hair, -10), 0);
        s.rect(11, 13, 2, 1, shade(skin, -25), 0);
        s.rect(10, 14, 4, 1, shade(skin, -60), 0);
        // corps : veste, bordure centrale, ceinture à boucle (porte-deck), bas de veste
        s.box(16, 16, 8, 12, 4, coat, 8);
        s.rect(23, 20, 2, 12, accent, 8);
        s.band(16, 16, 8, 12, 4, 0, 0, shade(coat, -30), 4);           // col
        s.band(16, 16, 8, 12, 4, 7, 8, 0x2A2420, 6);                   // ceinture
        s.rect(26, 27, 2, 2, accent, 0);                               // porte-deck
        s.band(16, 16, 8, 12, 4, 10, 11, shade(coat, -25), 6);
        for (int[] a : new int[][]{{40, 16}, {32, 48}}) {
            s.box(a[0], a[1], 4, 12, 4, coat, 8);
            s.band(a[0], a[1], 4, 12, 4, 7, 7, accent, 6);
            s.band(a[0], a[1], 4, 12, 4, 9, 11, skin, 6);
            s.rect(a[0] + 8, a[1], 4, 4, skin, 6);
        }
        // Duel Disk au bras gauche (avant-bras) : plateau gris et pastille de la couleur d'accent
        s.band(32, 48, 4, 12, 4, 5, 6, 0x9AA0A8, 6);
        s.rect(36, 57, 2, 1, accent, 0);
        for (int[] l : new int[][]{{0, 16}, {16, 48}}) {
            s.box(l[0], l[1], 4, 12, 4, pants, 8);
            s.band(l[0], l[1], 4, 12, 4, 8, 11, boots, 8);
            s.rect(l[0] + 8, l[1], 4, 4, shade(boots, -20), 4);
        }
        // accessoire d'archétype (couche « chapeau » de la tête ou détail du corps)
        switch (p.archetype()) {
            case "dragon" -> {                                         // écharpe à écailles + griffe sur la poitrine
                s.band(16, 16, 8, 12, 4, 0, 1, accent, 10);
                s.px(20, 22, white); s.px(21, 23, white); s.px(19, 23, white);
                s.band(32, 0, 8, 8, 8, 1, 1, accent, 6);               // bandeau
            }
            case "spellcaster" -> {                                    // chapeau pointu étoilé
                s.rect(40, 0, 8, 8, coat, 6);
                s.band(32, 0, 8, 8, 8, 0, 2, coat, 6);
                s.band(32, 0, 8, 8, 8, 3, 3, accent, 6);
                s.px(42, 2, accent); s.px(45, 5, accent); s.px(21, 21, accent); s.px(18, 25, accent);
            }
            case "warrior" -> {                                        // casque de fer, épaulettes
                s.rect(40, 0, 8, 8, 0x9CA3AB, 10);
                s.band(32, 0, 8, 8, 8, 0, 2, 0x9CA3AB, 10);
                s.rect(43, 8, 2, 4, 0x9CA3AB, 6);                      // nasal (devant)
                s.band(40, 16, 4, 12, 4, 0, 1, 0xB8BEC6, 8);
                s.band(32, 48, 4, 12, 4, 0, 1, 0xB8BEC6, 8);
            }
            case "fiend" -> {                                          // capuche sombre, yeux rouges
                s.rect(40, 0, 8, 8, coat, 6);
                s.band(32, 0, 8, 8, 8, 0, 7, coat, 6);
                s.rect(40, 8, 8, 2, coat, 6);
                s.rect(40, 8, 1, 8, coat, 6); s.rect(47, 8, 1, 8, coat, 6);
                for (int y = 10; y < 16; y++) for (int x = 41; x < 47; x++) s.img.setRGB(x, y, 0);
                s.px(10, 12, accent); s.px(13, 12, accent);
            }
            case "aqua" -> {                                           // bandana rayé
                s.band(32, 0, 8, 8, 8, 0, 1, accent, 4);
                s.rect(40, 0, 8, 8, accent, 4);
                s.band(16, 16, 8, 12, 4, 3, 3, 0xF2F2F2, 2);
                s.band(16, 16, 8, 12, 4, 5, 5, 0xF2F2F2, 2);
            }
            case "machine" -> {                                        // lunettes de mécano sur le front, salopette
                s.band(32, 0, 8, 8, 8, 2, 2, 0x3A2A1A, 2);
                s.rect(41, 9, 2, 2, accent, 0); s.rect(45, 9, 2, 2, accent, 0);
                s.rect(19, 21, 2, 6, pants, 6); s.rect(25, 21, 2, 6, pants, 6);
            }
            case "plant" -> {                                          // couronne de feuilles
                s.band(32, 0, 8, 8, 8, 0, 0, 0x4E8A2C, 12);
                for (int x = 40; x < 48; x += 2) s.px(x, 8, 0x6BB03A);
                s.px(43, 7, accent); s.px(44, 7, accent);
                s.band(16, 16, 8, 12, 4, 2, 2, 0x6BB03A, 10);
            }
            case "pyro" -> {                                           // mèches de feu, flammes brodées
                s.rect(40, 0, 8, 8, hair, 14);
                s.band(32, 0, 8, 8, 8, 0, 0, accent, 14);
                for (int x = 40; x < 48; x += 3) s.px(x, 8, accent);
                s.px(19, 26, accent); s.px(20, 25, accent); s.px(27, 26, accent); s.px(26, 25, accent);
            }
            default -> { }
        }
        return s.img;
    }

    /** Œuf du marchand (16×16) : œuf violet du manteau, taches dorées, petite pièce « œil » au centre. */
    static BufferedImage merchantEgg() {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        int coat = 0x5B2A86, coatDark = 0x3E1C5E, coatLight = 0x7A44AE, gold = 0xE0B23A, goldDark = 0x9C7420;
        for (int y = 1; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                double dx = (x - 7.5) / 5.6, dy = (y - 9.0) / (y < 9 ? 7.6 : 6.4);
                double d = dx * dx + dy * dy;
                if (d > 1) continue;
                int c = d > 0.78 ? coatDark : (dx + dy < -0.55 ? coatLight : coat);
                img.setRGB(x, y, 0xFF000000 | c);
            }
        int[][] spots = {{5, 5}, {10, 4}, {4, 11}, {11, 12}, {9, 14}};
        for (int[] p : spots) { img.setRGB(p[0], p[1], 0xFF000000 | gold); img.setRGB(p[0] + 1, p[1], 0xFF000000 | goldDark); }
        for (int y = 8; y <= 10; y++) for (int x = 7; x <= 9; x++) img.setRGB(x, y, 0xFF000000 | gold);
        img.setRGB(8, 9, 0xFF000000 | 0x2B4F7A);                     // l'œil de la pièce
        img.setRGB(7, 8, 0xFF000000 | 0xF6D36A);
        return img;
    }

    public static void writeAll(Path assets) throws IOException {
        Path f = assets.resolve("textures/entity/merchant.png");
        Files.createDirectories(f.getParent());
        ImageIO.write(merchant(), "png", f.toFile());
        for (var p : com.ygocraft.core.duelist.DuelistRoster.ALL)
            ImageIO.write(duelist(p), "png", assets.resolve(p.texturePath()).toFile());
        Path egg = assets.resolve("textures/item/merchant_summoner.png");
        ImageIO.write(merchantEgg(), "png", egg.toFile());
        Files.writeString(assets.resolve("models/item/merchant_summoner.json"),
                "{\n  \"parent\": \"minecraft:item/generated\",\n  \"textures\": {\n    \"layer0\": \"ygocraft:item/merchant_summoner\"\n  }\n}\n");
        Files.writeString(assets.resolve("items/merchant_summoner.json"),
                "{\n  \"model\": {\n    \"type\": \"minecraft:model\",\n    \"model\": \"ygocraft:item/merchant_summoner\"\n  }\n}\n");
    }

    public static void main(String[] args) throws IOException {
        writeAll(Path.of(args.length > 0 ? args[0] : "mod/src/main/resources/assets/ygocraft"));
    }
}
