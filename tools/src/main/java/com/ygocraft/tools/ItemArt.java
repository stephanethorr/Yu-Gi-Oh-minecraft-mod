package com.ygocraft.tools;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Génère les textures pixel et les modèles 3D (style Minecraft : cubes, 1 texel par unité de modèle = 16 px/bloc)
 * du Classeur et du Duel Disk, ainsi que leurs icônes 16×16 d'inventaire.
 *
 * <pre>gradle :tools:run --args="item-art ../mod/src/main/resources/assets/ygocraft"</pre>
 * Chaque texture de modèle est une planche 32×32 : une région de N pixels couvre N unités de modèle
 * (coordonnées UV = pixels / 2, les UV de Minecraft allant de 0 à 16).
 */
public final class ItemArt {
    private ItemArt() {}

    public static void main(String[] args) throws IOException {
        Path assets = Path.of(args.length > 0 ? args[0] : "../mod/src/main/resources/assets/ygocraft");
        writeBinder(assets);
        // Duel Disk : modèle et textures fournis par le propriétaire (2026-12-15), plus générés ici (ne pas les écraser)
        writeDyeRecipes(assets.getParent().getParent().resolve("data/ygocraft"));
        BlockArt.writeDuelTable(assets);
        BlockArt.writeTradeTable(assets);
        ShadowArt.writeAll(assets);
        writeCurrency(assets);
        System.out.println("Item art written to " + assets.toAbsolutePath().normalize());
    }

    // =========================================================================== palette

    static final int LEATHER = 0xFF6B3A1E, LEATHER_D = 0xFF4E2914, LEATHER_L = 0xFF83492A, LEATHER_XD = 0xFF35190B,
            GOLD = 0xFFE8B83A, GOLD_D = 0xFFB0821E, GOLD_L = 0xFFFFE07A, PAGE = 0xFFF1E9D2, PAGE_D = 0xFFD6CBAE,
            SILVER = 0xFFC8CDD6, SILVER_D = 0xFF8A919C, SILVER_L = 0xFFEEF1F5,
            STEEL = 0xFF3E4A5C, STEEL_D = 0xFF2A323F, STEEL_L = 0xFF586780, PURPLE = 0xFF5B3FA8, PURPLE_D = 0xFF3D2A78,
            SLOT = 0xFF22283A, RED = 0xFFD2302A, RED_L = 0xFFFF7A6A, GREEN = 0xFF4CFF6A, BLACK = 0xFF0E1016,
            CARD_BACK = 0xFF7A4A22, CARD_BACK_D = 0xFF3E200C, CARD_BACK_L = 0xFFE8842A,
            PLATE = 0xFFC8C8C8, PLATE_D = 0xFF8C8C8C, PLATE_L = 0xFFF0F0F0, SLOT_G = 0xFF3C3C3C;

    /** Couleur de base (violette) du Duel Disk non teint. */
    static final int DISK_DEFAULT = 0xFF7A5CE0;

    /** Planche de texture avec ses régions nommées. */
    static final class Sheet {
        final BufferedImage img;
        final int size;
        Sheet(int size) { this.size = size; this.img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB); }
        void px(int x, int y, int c) { if (x >= 0 && y >= 0 && x < size && y < size) img.setRGB(x, y, c); }
        void fill(int x, int y, int w, int h, int c) { for (int i = 0; i < w; i++) for (int j = 0; j < h; j++) px(x + i, y + j, c); }
        void border(int x, int y, int w, int h, int c) {
            for (int i = 0; i < w; i++) { px(x + i, y, c); px(x + i, y + h - 1, c); }
            for (int j = 0; j < h; j++) { px(x, y + j, c); px(x + w - 1, y + j, c); }
        }
        /** Bruit léger (cuir, métal) : variation déterministe autour de la couleur de base. */
        void noise(int x, int y, int w, int h, int base, int dark, int light, int seed) {
            for (int i = 0; i < w; i++) for (int j = 0; j < h; j++) {
                int r = Math.floorMod((x + i) * 73_856_093 ^ (y + j) * 19_349_663 ^ seed * 83_492_791, 17);
                px(x + i, y + j, r < 3 ? dark : r > 14 ? light : base);
            }
        }
        /** UV (0-16) d'une région en pixels. */
        double[] uv(int x, int y, int w, int h) { double k = 16.0 / size; return new double[]{x * k, y * k, (x + w) * k, (y + h) * k}; }
    }

    /** Un cube du modèle et les régions de texture de ses faces (null = face absente). */
    record Cube(double[] from, double[] to, double[][] faces, String rotation) {}

    static final String[] FACE_NAMES = {"north", "south", "east", "west", "up", "down"};

    /** Régions UV teintées par la couleur du Duel Disk (tintindex 1 ; la couche 0 n'est jamais teinte). */
    static final java.util.Set<double[]> TINTED = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    static Cube cube(double x1, double y1, double z1, double x2, double y2, double z2, double[]... faces) {
        return new Cube(new double[]{x1, y1, z1}, new double[]{x2, y2, z2}, faces, null);
    }

    static Cube rotated(Cube c, String axis, double angle, double ox, double oy, double oz) {
        return new Cube(c.from(), c.to(), c.faces(), String.format(Locale.ROOT,
                "\"rotation\": {\"angle\": %s, \"axis\": \"%s\", \"origin\": [%s, %s, %s]}", n(angle), axis, n(ox), n(oy), n(oz)));
    }

    static String n(double d) { return d == Math.rint(d) ? Long.toString((long) d) : String.format(Locale.ROOT, "%.3f", d).replaceAll("0+$", ""); }

    static String modelJson(String texture, List<Cube> cubes, String display) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"textures\": {\n    \"0\": \"ygocraft:item/").append(texture).append("\",\n    \"particle\": \"ygocraft:item/")
                .append(texture).append("\"\n  },\n  \"elements\": [\n");
        for (int i = 0; i < cubes.size(); i++) {
            Cube c = cubes.get(i);
            sb.append("    {\n      \"from\": [").append(n(c.from()[0])).append(", ").append(n(c.from()[1])).append(", ").append(n(c.from()[2]))
                    .append("],\n      \"to\": [").append(n(c.to()[0])).append(", ").append(n(c.to()[1])).append(", ").append(n(c.to()[2])).append("],\n");
            if (c.rotation() != null) sb.append("      ").append(c.rotation()).append(",\n");
            sb.append("      \"faces\": {\n");
            List<String> faces = new ArrayList<>();
            for (int f = 0; f < 6; f++) {
                double[] uv = f < c.faces().length ? c.faces()[f] : null;
                if (uv == null) continue;
                faces.add("        \"" + FACE_NAMES[f] + "\": {\"uv\": [" + n(uv[0]) + ", " + n(uv[1]) + ", " + n(uv[2]) + ", " + n(uv[3]) + "], \"texture\": \"#0\""
                        + (TINTED.contains(uv) ? ", \"tintindex\": 1" : "") + "}");
            }
            sb.append(String.join(",\n", faces)).append("\n      }\n    }").append(i < cubes.size() - 1 ? ",\n" : "\n");
        }
        sb.append("  ],\n  \"gui_light\": \"front\",\n  \"display\": ").append(display).append("\n}\n");
        return sb.toString();
    }

    /** Définition d'objet : icône plate dans l'inventaire, modèle 3D partout ailleurs. */
    static String itemDefinition(String name) {
        return "{\n  \"model\": {\n    \"type\": \"minecraft:select\",\n    \"property\": \"minecraft:display_context\",\n"
                + "    \"cases\": [\n      {\n        \"when\": [\"gui\"],\n        \"model\": {\"type\": \"minecraft:model\", \"model\": \"ygocraft:item/" + name + "\"}\n"
                + "      }\n    ],\n    \"fallback\": {\"type\": \"minecraft:model\", \"model\": \"ygocraft:item/" + name + "_3d\"}\n  }\n}\n";
    }

    /**
     * Comme {@link #itemDefinition} mais teinté : couche / faces d'indice 1 = composant {@code minecraft:dyed_color}
     * (couleur de base violette si absent), indice 0 = sans teinte.
     */
    static String dyedItemDefinition(String name, int defaultColor) {
        String tints = "\"tints\": [{\"type\": \"minecraft:constant\", \"value\": -1}, {\"type\": \"minecraft:dye\", \"default\": "
                + defaultColor + "}]";
        return "{\n  \"model\": {\n    \"type\": \"minecraft:select\",\n    \"property\": \"minecraft:display_context\",\n"
                + "    \"cases\": [\n      {\n        \"when\": [\"gui\"],\n        \"model\": {\"type\": \"minecraft:model\", \"model\": \"ygocraft:item/"
                + name + "\", " + tints + "}\n      }\n    ],\n    \"fallback\": {\"type\": \"minecraft:model\", \"model\": \"ygocraft:item/"
                + name + "_3d\", " + tints + "}\n  }\n}\n";
    }

    /** Couleurs des 16 colorants (couleur de texture des teintures de Minecraft). */
    static final String[][] DYES = {
            {"white", "F9FFFE"}, {"orange", "F9801D"}, {"magenta", "C74EBD"}, {"light_blue", "3AB3DA"}, {"yellow", "FED83D"},
            {"lime", "80C71F"}, {"pink", "F38BAA"}, {"gray", "474F52"}, {"light_gray", "9D9D97"}, {"cyan", "169C9C"},
            {"purple", "8932B8"}, {"blue", "3C44AA"}, {"brown", "835432"}, {"green", "5E7C16"}, {"red", "B02E26"},
            {"black", "1D1D21"}};

    /** Recettes de recoloration : Duel Disk (de n'importe quelle couleur) + colorant → Duel Disk de cette couleur. */
    static void writeDyeRecipes(Path data) throws IOException {
        for (String[] d : DYES) {
            int rgb = Integer.parseInt(d[1], 16);
            write(data.resolve("recipe/duel_disk_" + d[0] + ".json"), "{\n  \"type\": \"minecraft:crafting_shapeless\",\n"
                    + "  \"group\": \"ygocraft_duel_disk_dye\",\n  \"category\": \"equipment\",\n"
                    + "  \"ingredients\": [\"ygocraft:duel_disk\", \"minecraft:" + d[0] + "_dye\"],\n"
                    + "  \"result\": {\"id\": \"ygocraft:duel_disk\", \"components\": {\"minecraft:dyed_color\": " + rgb + "}}\n}\n");
        }
    }

    static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    static void png(Path file, BufferedImage img) throws IOException {
        Files.createDirectories(file.getParent());
        ImageIO.write(img, "png", file.toFile());
    }


    // =========================================================================== Monnaie

    /** Pièce 16×16 : disque doré, pyramide sombre et œil (symbole original de la monnaie du mod). */
    static BufferedImage coinIcon() {
        Sheet s = new Sheet(16);
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                double dx = x - 7.5, dy = y - 7.5, d = Math.sqrt(dx * dx + dy * dy);
                if (d > 7.6) continue;
                s.px(x, y, d > 6.5 ? GOLD_D : (dx + dy < -4 ? GOLD_L : GOLD));
            }
        for (int y = 4; y <= 11; y++) {                              // pyramide (triangle sombre)
            int half = (y - 3) * 5 / 8 + 1;
            for (int x = 8 - half; x < 8 + half; x++) s.px(x, y, y == 11 || x == 8 - half || x == 7 + half ? GOLD_D : 0xFFC08E26);
        }
        s.fill(6, 8, 4, 2, 0xFFF4F0E0);                              // œil
        s.px(7, 8, 0xFF201040); s.px(8, 8, 0xFF201040); s.px(7, 9, 0xFF201040); s.px(8, 9, 0xFF201040);
        s.px(5, 8, GOLD_D); s.px(10, 9, GOLD_D);
        return s.img;
    }

    /** Sac d'argent : bourse nouée ({@code w} = largeur du ventre), cordon doré, pièce sur le devant. */
    static BufferedImage moneyBag(int w, int body, int bodyD, int bodyL) {
        Sheet s = new Sheet(16);
        int cx = 8, top = 16 - w - 2;
        s.fill(cx - 2, top, 4, 2, bodyD);                            // col noué
        s.fill(cx - 3, top - 1, 6, 1, bodyL);                        // ouverture
        s.fill(cx - 2, top + 2, 4, 1, GOLD);                         // cordon
        for (int y = top + 3; y < 16; y++) {
            double t = (y - (top + 3)) / (double) Math.max(1, 15 - (top + 3));
            int half = (int) Math.round(2 + (w / 2.0 - 2) * Math.sin(Math.PI * Math.min(1, t * 0.95 + 0.25)));
            for (int x = cx - half; x < cx + half; x++)
                s.px(x, y, x == cx - half || x == cx + half - 1 || y == 15 ? bodyD : (x < cx - half / 2 ? bodyL : body));
        }
        int coinY = top + 3 + (16 - top - 3) / 2 - 1;
        s.fill(cx - 1, coinY - 1, 3, 3, GOLD); s.px(cx, coinY, GOLD_D); s.px(cx - 1, coinY - 1, GOLD_L);
        return s.img;
    }

    static void writeCurrency(Path assets) throws IOException {
        png(assets.resolve("textures/gui/currency.png"), coinIcon());
        String[][] bags = {{"money_bag_small", "10"}, {"money_bag_medium", "12"}, {"money_bag_large", "14"}};
        int[][] colors = {{0xFF8A5A2E, 0xFF5E3A1A, 0xFFA8743E}, {0xFF9E2B2B, 0xFF6A1818, 0xFFC04848}, {0xFF5B3FA8, 0xFF3D2A78, 0xFF7A5CE0}};
        for (int i = 0; i < 3; i++) {
            String name = bags[i][0];
            png(assets.resolve("textures/item/" + name + ".png"), moneyBag(Integer.parseInt(bags[i][1]), colors[i][0], colors[i][1], colors[i][2]));
            write(assets.resolve("models/item/" + name + ".json"),
                    "{\n  \"parent\": \"minecraft:item/generated\",\n  \"textures\": {\n    \"layer0\": \"ygocraft:item/" + name + "\"\n  }\n}\n");
            write(assets.resolve("items/" + name + ".json"),
                    "{\n  \"model\": {\n    \"type\": \"minecraft:model\",\n    \"model\": \"ygocraft:item/" + name + "\"\n  }\n}\n");
        }
    }
    // =========================================================================== Classeur

    static void writeBinder(Path assets) throws IOException {
        Sheet s = new Sheet(32);
        // couverture avant (10×14) : cuir, liseré doré, coins plus sombres
        s.noise(0, 0, 10, 14, LEATHER, LEATHER_D, LEATHER_L, 1);
        s.border(0, 0, 10, 14, LEATHER_XD);
        s.border(1, 1, 8, 12, GOLD_D);
        // couverture arrière (10×14)
        s.noise(10, 0, 10, 14, LEATHER, LEATHER_D, LEATHER_L, 2);
        s.border(10, 0, 10, 14, LEATHER_XD);
        // tranche des couvertures (cuir sombre)
        s.noise(20, 0, 2, 14, LEATHER_D, LEATHER_XD, LEATHER, 3);
        // dos (4×14) : cuir avec nervures
        s.noise(22, 0, 4, 14, LEATHER_D, LEATHER_XD, LEATHER, 4);
        for (int y : new int[]{2, 5, 8, 11}) s.fill(22, y, 4, 1, LEATHER_XD);
        // pages (tranche) 3×13 et dessus 10×3 : lignes crème
        for (int j = 0; j < 13; j++) s.fill(26, j, 3, 1, j % 2 == 0 ? PAGE : PAGE_D);
        for (int i = 0; i < 10; i++) s.fill(i, 14, 1, 3, i % 2 == 0 ? PAGE : PAGE_D);
        // métal (coins) 2×2, or 2×2, fermoir 3×2
        s.fill(10, 14, 2, 2, SILVER); s.px(10, 14, SILVER_L); s.px(11, 15, SILVER_D);
        s.fill(12, 14, 2, 2, GOLD); s.px(12, 14, GOLD_L); s.px(13, 15, GOLD_D);
        s.fill(14, 14, 3, 2, GOLD_D); s.px(15, 14, GOLD_L);
        // œil (4×4) gravé or sur cuir
        s.fill(0, 18, 4, 4, GOLD_D);
        s.fill(1, 18, 2, 1, GOLD_L); s.fill(0, 19, 4, 2, GOLD); s.fill(1, 21, 2, 1, GOLD_L);
        s.fill(1, 19, 2, 2, LEATHER_XD); s.px(2, 19, RED);
        // bandes dorées du dos (1×1)
        s.fill(17, 14, 1, 1, GOLD);

        double[] front = s.uv(0, 0, 10, 14), back = s.uv(10, 0, 10, 14), edge = s.uv(20, 0, 2, 14),
                edgeTop = s.uv(20, 0, 2, 1), spine = s.uv(22, 0, 4, 14), pagesSide = s.uv(26, 0, 3, 13),
                pagesTop = s.uv(0, 14, 10, 3), metal = s.uv(10, 14, 2, 2), gold = s.uv(12, 14, 2, 2), clasp = s.uv(14, 14, 3, 2),
                eye = s.uv(0, 18, 4, 4), band = s.uv(17, 14, 1, 1);
        List<Cube> cubes = new ArrayList<>();
        // faces : north, south, east, west, up, down
        cubes.add(cube(3, 1, 6, 13, 15, 6.75, back, front, edge, edge, edgeTop, edgeTop));               // couverture arrière
        cubes.add(cube(3, 1, 9.25, 13, 15, 10, back, front, edge, edge, edgeTop, edgeTop));              // couverture avant
        cubes.add(cube(2.25, 1, 6, 3, 15, 10, edge, edge, spine, spine, edgeTop, edgeTop));              // dos
        cubes.add(cube(3, 1.5, 6.75, 12.5, 14.5, 9.25, null, null, pagesSide, null, pagesTop, pagesTop)); // pages
        for (double[] c : new double[][]{{11.5, 1}, {11.5, 13.5}}) {                                     // coins métalliques
            cubes.add(cube(c[0], c[1], 9.9, 13.25, c[1] + 1.5, 10.25, metal, metal, metal, metal, metal, metal));
            cubes.add(cube(c[0], c[1], 5.75, 13.25, c[1] + 1.5, 6.1, metal, metal, metal, metal, metal, metal));
        }
        cubes.add(cube(12.5, 6.75, 6.4, 13.6, 9.25, 10.4, clasp, clasp, clasp, clasp, gold, gold));       // fermoir
        cubes.add(cube(6, 6, 10, 10, 10, 10.3, eye, eye, gold, gold, gold, gold));                        // œil doré
        for (double y : new double[]{3.5, 11.5})                                                          // bandes du dos
            cubes.add(cube(2, y, 5.8, 3.2, y + 0.75, 10.2, band, band, band, band, band, band));

        String display = """
                {
                    "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 1.5, 0.5], "scale": [0.55, 0.55, 0.55]},
                    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 1.5, 0.5], "scale": [0.55, 0.55, 0.55]},
                    "firstperson_righthand": {"rotation": [0, -20, 5], "translation": [3, 1, -3], "scale": [0.4, 0.4, 0.4]},
                    "firstperson_lefthand": {"rotation": [0, 20, -5], "translation": [3, 1, -3], "scale": [0.4, 0.4, 0.4]},
                    "ground": {"translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
                    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 1], "scale": [0.9, 0.9, 0.9]},
                    "head": {"translation": [0, 13, 0], "scale": [0.8, 0.8, 0.8]},
                    "on_shelf": {"rotation": [0, 180, 0], "scale": [0.9, 0.9, 0.9]}
                  }""";
        png(assets.resolve("textures/item/binder_model.png"), s.img);
        write(assets.resolve("models/item/binder_3d.json"), modelJson("binder_model", cubes, display));
        write(assets.resolve("items/binder.json"), itemDefinition("binder"));
        png(assets.resolve("textures/item/binder.png"), binderIcon());
    }

    /** Icône 16×16 : classeur vu de face, en légère perspective (dos et tranche visibles). */
    static BufferedImage binderIcon() {
        Sheet s = new Sheet(16);
        s.fill(4, 1, 1, 14, LEATHER_XD);                     // dos (ombre)
        s.noise(5, 1, 9, 14, LEATHER, LEATHER_D, LEATHER_L, 7);
        s.fill(3, 1, 2, 14, LEATHER_D);
        for (int y : new int[]{3, 12}) s.fill(3, y, 2, 1, GOLD);
        s.border(5, 1, 9, 14, LEATHER_XD);
        s.border(6, 2, 7, 12, GOLD_D);
        for (int j = 2; j < 14; j++) s.px(14, j, j % 2 == 0 ? PAGE : PAGE_D);   // tranche des pages
        s.fill(8, 6, 3, 1, GOLD_L); s.fill(7, 7, 5, 2, GOLD); s.fill(8, 9, 3, 1, GOLD_L);   // œil
        s.fill(9, 7, 1, 2, LEATHER_XD); s.px(9, 7, RED);
        s.fill(13, 7, 2, 3, GOLD_D); s.px(14, 8, GOLD_L);                       // fermoir
        s.px(13, 1, SILVER); s.px(13, 14, SILVER);
        return s.img;
    }

    // =========================================================================== Duel Disk

    static void writeDuelDisk(Path assets) throws IOException {
        Sheet s = new Sheet(32);
        // corps (bracelet) 8×8 : acier avec rainures
        s.noise(0, 0, 8, 8, STEEL, STEEL_D, STEEL_L, 11);
        s.fill(0, 3, 8, 1, STEEL_D); s.border(0, 0, 8, 8, STEEL_D);
        // plateau (dessus 6×16) : violet, bord doré, 5 emplacements de cartes
        s.fill(8, 0, 6, 16, PLATE);                       // gris : teinté par la couleur du disque
        s.border(8, 0, 6, 16, PLATE_L);
        for (int k = 0; k < 5; k++) { s.fill(9, 1 + k * 3, 4, 2, SLOT_G); s.px(9, 1 + k * 3, PLATE_D); }
        // tranche du plateau 2×16 : or
        s.fill(14, 0, 2, 16, GOLD); for (int j = 0; j < 16; j += 3) s.px(14, j, GOLD_L);
        // dos de carte (dessus du deck) 3×3 et tranche du deck (cartes empilées) 3×2
        s.fill(16, 0, 3, 3, CARD_BACK); s.px(17, 1, CARD_BACK_L); s.px(16, 0, CARD_BACK_D);
        s.fill(19, 0, 3, 2, PAGE); s.fill(19, 1, 3, 1, PAGE_D);
        // compteur de LP 3×3 : écran noir, chiffres verts
        s.fill(16, 4, 3, 3, BLACK); s.px(16, 5, GREEN); s.px(17, 5, GREEN); s.px(18, 5, GREEN);
        // gemme 2×2
        s.fill(22, 0, 2, 2, RED); s.px(22, 0, RED_L);
        // dessous du plateau 6×16 (acier)
        s.noise(0, 16, 6, 16, STEEL_D, STEEL_D, STEEL, 12);

        double[] body = s.uv(0, 0, 8, 8), bodySide = s.uv(0, 0, 8, 3), wingTop = s.uv(8, 0, 6, 16), wingEdge = s.uv(14, 0, 2, 16),
                wingEdgeShort = s.uv(14, 0, 2, 6), wingUnder = s.uv(0, 16, 6, 16), deckTop = s.uv(16, 0, 3, 3), deckSide = s.uv(19, 0, 3, 2),
                lp = s.uv(16, 4, 3, 3), gem = s.uv(22, 0, 2, 2);
        TINTED.add(wingTop);
        List<Cube> cubes = new ArrayList<>();
        cubes.add(cube(5.5, 5, 3, 10.5, 9, 13, bodySide, bodySide, body, body, body, body));            // bracelet
        cubes.add(cube(6, 9, 4, 10, 10, 7.5, deckSide, deckSide, deckSide, deckSide, deckTop, null));    // deck inséré
        cubes.add(cube(6.25, 9, 8.5, 9.75, 9.75, 11.5, lp, lp, lp, lp, lp, null));                       // compteur de LP
        cubes.add(cube(7.25, 9, 12, 8.75, 10, 12.75, gem, gem, gem, gem, gem, null));                     // gemme
        // plateau en éventail : 3 lames (centrale + 2 inclinées de 22,5°)
        Cube wing = cube(10.5, 7, 4, 16.5, 7.5, 12, wingEdgeShort, wingEdgeShort, wingEdge, wingEdge, wingTop, wingUnder);
        cubes.add(wing);
        cubes.add(rotated(cube(10.5, 6.6, 1, 15.5, 7, 7, wingEdgeShort, wingEdgeShort, wingEdge, wingEdge, wingTop, wingUnder),
                "y", 22.5, 10.5, 7, 4));
        cubes.add(rotated(cube(10.5, 6.6, 9, 15.5, 7, 15, wingEdgeShort, wingEdgeShort, wingEdge, wingEdge, wingTop, wingUnder),
                "y", -22.5, 10.5, 7, 12));

        String display = """
                {
                    "thirdperson_righthand": {"rotation": [0, 180, 0], "translation": [0, 0, 1], "scale": [0.6, 0.6, 0.6]},
                    "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 0, 1], "scale": [0.6, 0.6, 0.6]},
                    "firstperson_righthand": {"rotation": [20, 160, 0], "translation": [3, 2, -3], "scale": [0.4, 0.4, 0.4]},
                    "firstperson_lefthand": {"rotation": [20, 200, 0], "translation": [3, 2, -3], "scale": [0.4, 0.4, 0.4]},
                    "ground": {"translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
                    "fixed": {"rotation": [90, 0, 0], "translation": [0, 0, -2], "scale": [0.9, 0.9, 0.9]},
                    "head": {"translation": [0, 13, 0], "scale": [0.8, 0.8, 0.8]},
                    "on_shelf": {"scale": [0.9, 0.9, 0.9]}
                  }""";
        png(assets.resolve("textures/item/duel_disk_model.png"), s.img);
        write(assets.resolve("models/item/duel_disk_3d.json"), modelJson("duel_disk_model", cubes, display));
        write(assets.resolve("items/duel_disk.json"), dyedItemDefinition("duel_disk", DISK_DEFAULT));
        png(assets.resolve("textures/item/duel_disk.png"), pixelArt(DISK_ICON, false));
        png(assets.resolve("textures/item/duel_disk_plate.png"), pixelArt(DISK_ICON, true));
        write(assets.resolve("models/item/duel_disk.json"), """
                {
                  "parent": "minecraft:item/generated",
                  "textures": {
                    "layer0": "ygocraft:item/duel_disk",
                    "layer1": "ygocraft:item/duel_disk_plate"
                  }
                }
                """);
    }

    /** Icône 16×16 : Duel Disk de trois quarts (bracelet avec deck et compteur, lame dorée à emplacements de cartes). */
    static final String[] DISK_ICON = {
                "................",
                "...........gGL..",
                "..........gPPG..",
                ".........gPSPG..",
                "........gPSPPg..",
                ".......gPPPSg...",
                "......gPSPPg....",
                "..BbB.PPSPg.....",
                ".mBBBmPPPg......",
                "mMhhhMPPg.......",
                "mMKEKMMg........",
                "mMhhhhMm........",
                "mMMRMMMm........",
                ".mMMMMm.........",
                "..mmmm..........",
                "................"};

    /** Dessin à partir de lignes de caractères (une lettre = une couleur de la palette, '.' = transparent). */
    static BufferedImage pixelArt(String[] rows, boolean plateLayer) {
        Sheet s = new Sheet(rows.length);
        for (int y = 0; y < rows.length; y++)
            for (int x = 0; x < rows[y].length(); x++) {
                char ch = rows[y].charAt(x);
                boolean plate = ch == 'P' || ch == 'p' || ch == 'S';      // plateau : couche teinte, en gris
                if (plate != plateLayer) continue;
                if (plate) { s.px(x, y, ch == 'P' ? PLATE : ch == 'p' ? PLATE_D : SLOT_G); continue; }
                int c = switch (ch) {
                    case 'G' -> GOLD; case 'g' -> GOLD_D; case 'L' -> GOLD_L; case 'P' -> PURPLE; case 'p' -> PURPLE_D;
                    case 'S' -> SLOT; case 'M' -> STEEL; case 'm' -> STEEL_D; case 'h' -> STEEL_L; case 'B' -> CARD_BACK;
                    case 'b' -> CARD_BACK_L; case 'K' -> BLACK; case 'E' -> GREEN; case 'R' -> RED;
                    default -> 0;
                };
                if (c != 0) s.px(x, y, c);
            }
        return s.img;
    }
}
