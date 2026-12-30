package com.ygocraft.tools;

import com.ygocraft.tools.ItemArt.Cube;
import com.ygocraft.tools.ItemArt.Sheet;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static com.ygocraft.tools.ItemArt.*;

/**
 * Modèles 3D (style Minecraft : cubes, 1 texel par unité) de la Table de duel et de la Table d'échange, avec leurs
 * planches de texture 32×32. Lancé avec {@link ItemArt} :
 * <pre>gradle :tools:run --args="item-art ../mod/src/main/resources/assets/ygocraft"</pre>
 */
public final class BlockArt {
    private BlockArt() {}

    static final int WOOD = 0xFF5A3A22, WOOD_D = 0xFF3F2716, WOOD_L = 0xFF71492B, WOOD_XD = 0xFF2A190D,
            FELT = 0xFF1F6B45, FELT_D = 0xFF16553A, FELT_L = 0xFF2B8257, LINE = 0xFFD9C07A,
            VELVET = 0xFF8E1F2A, VELVET_D = 0xFF6E1520, VELVET_L = 0xFFA82C38, EMERALD = 0xFF2FD15F, EMERALD_D = 0xFF1B8A3D;

    public static void main(String[] args) throws IOException {
        Path assets = Path.of(args.length > 0 ? args[0] : "../mod/src/main/resources/assets/ygocraft");
        writeDuelTable(assets);
        writeBigDuelTable(assets);
        writeTradeTable(assets);
    }

    /** Bois sombre (planches) : bandes horizontales avec nœuds, sur toute une région. */
    static void wood(Sheet s, int x, int y, int w, int h, int seed) {
        s.noise(x, y, w, h, WOOD, WOOD_D, WOOD_L, seed);
        for (int j = 0; j < h; j += 4) s.fill(x, y + j, w, 1, WOOD_D);
    }

    static String blockModel(String texture, List<Cube> cubes) {
        String json = modelJson(texture, cubes, "{}");
        return json.replace("ygocraft:item/" + texture, "ygocraft:block/" + texture)
                .replace("{\n  \"textures\"", "{\n  \"parent\": \"minecraft:block/block\",\n  \"textures\"")
                .replace("  \"gui_light\": \"front\",\n  \"display\": {}\n", "  \"display\": {}\n");
    }

    /** Pieds (4 coins), traverses basses et plateau en bois communs aux deux tables. */
    static void frame(List<Cube> cubes, Sheet s) {
        double[] legSide = s.uv(0, 0, 3, 11), legEnd = s.uv(0, 0, 3, 3), bar = s.uv(0, 12, 8, 1), barEnd = s.uv(0, 12, 1, 1),
                topSide = s.uv(0, 14, 16, 2), topFace = s.uv(0, 0, 16, 16);
        for (double[] p : new double[][]{{1, 1}, {12, 1}, {1, 12}, {12, 12}})
            cubes.add(cube(p[0], 0, p[1], p[0] + 3, 11, p[1] + 3, legSide, legSide, legSide, legSide, legEnd, legEnd));
        cubes.add(cube(4, 3, 2, 12, 4, 3, bar, bar, barEnd, barEnd, bar, bar));               // traverses
        cubes.add(cube(4, 3, 13, 12, 4, 14, bar, bar, barEnd, barEnd, bar, bar));
        cubes.add(cube(0, 11, 0, 16, 13, 16, topSide, topSide, topSide, topSide, topFace, topFace));   // plateau
    }

    // =========================================================================== Table de duel

    static void writeDuelTable(Path assets) throws IOException {
        Sheet s = new Sheet(32);
        wood(s, 0, 0, 16, 16, 21);
        s.fill(0, 12, 8, 1, WOOD_XD);
        for (int i = 0; i < 16; i++) s.px(i, 14, WOOD_L);
        s.fill(0, 15, 16, 1, WOOD_D);
        // tapis de jeu 14×14 : feutre vert, liseré doré, 2 × 5 zones de monstres + 5 zones Magie/Piège par côté
        s.noise(16, 16, 14, 14, FELT, FELT_D, FELT_L, 22);
        s.border(16, 16, 14, 14, LINE);
        s.fill(17, 22, 12, 2, FELT_D);
        s.fill(17, 23, 12, 1, LINE);                                   // ligne centrale
        for (int k = 0; k < 5; k++)
            for (int[] row : new int[][]{{18}, {20}, {25}, {27}}) {
                int zx = 17 + k * 2 + (k > 2 ? 1 : 0), zy = row[0];
                s.border(zx + (k == 0 ? 0 : 0), zy, 2, 2, row[0] == 20 || row[0] == 25 ? LINE : FELT_L);
            }
        // dos de carte (dessus des decks) 3×3 et tranche 3×2
        s.fill(16, 0, 3, 3, CARD_BACK); s.px(17, 1, CARD_BACK_L); s.px(16, 0, CARD_BACK_D);
        s.fill(19, 0, 3, 2, PAGE); s.fill(19, 1, 3, 1, PAGE_D);

        List<Cube> cubes = new ArrayList<>();
        frame(cubes, s);
        double[] mat = s.uv(16, 16, 14, 14), matSide = s.uv(16, 16, 14, 1), deckTop = s.uv(16, 0, 3, 3), deckSide = s.uv(19, 0, 3, 2);
        cubes.add(cube(1, 13, 1, 15, 13.25, 15, matSide, matSide, matSide, matSide, mat, null));      // tapis
        cubes.add(cube(12.5, 13.25, 1.5, 14.5, 14.5, 4.5, deckSide, deckSide, deckSide, deckSide, deckTop, null));   // decks
        cubes.add(cube(1.5, 13.25, 11.5, 3.5, 14.5, 14.5, deckSide, deckSide, deckSide, deckSide, deckTop, null));
        png(assets.resolve("textures/block/duel_table_model.png"), s.img);
        write(assets.resolve("models/block/duel_table.json"), blockModel("duel_table_model", cubes));
    }

    /**
     * Grande Table de duel (3 × 2 blocs, posée par un joueur) : un seul modèle porté par le bloc principal (x 0..16,
     * z 0..16), qui déborde à gauche, à droite et vers l'arrière (−z). Tapis 46×30 : par camp, 5 cases Monstre (au
     * centre) et 5 cases Magie/Piège, au pas d'un demi-bloc (les hologrammes tombent dessus).
     */
    static void writeBigDuelTable(Path assets) throws IOException {
        Sheet s = new Sheet(64);
        s.noise(0, 0, 46, 30, FELT, FELT_D, FELT_L, 23);
        s.border(0, 0, 46, 30, LINE);
        s.fill(2, 14, 42, 1, LINE); s.fill(2, 15, 42, 1, FELT_D);                       // ligne centrale
        for (int k = 0; k < 5; k++) {
            for (int y : new int[]{8, 16}) s.border(4 + k * 8, y, 7, 6, LINE);          // Monstres
            for (int y : new int[]{2, 22}) s.border(4 + k * 8, y, 7, 6, FELT_L);        // Magies / Pièges
        }
        wood(s, 0, 32, 48, 16, 24);
        s.fill(48, 0, 3, 3, CARD_BACK); s.px(49, 1, CARD_BACK_L); s.px(48, 0, CARD_BACK_D);
        s.fill(52, 0, 3, 2, PAGE); s.fill(52, 1, 3, 1, PAGE_D);

        double[] leg = s.uv(0, 32, 3, 11), legEnd = s.uv(0, 32, 3, 3), bar = s.uv(0, 44, 40, 1), barEnd = s.uv(0, 44, 1, 1),
                side = s.uv(0, 46, 48, 2), top = s.uv(0, 32, 48, 16), mat = s.uv(0, 0, 46, 30), matSide = s.uv(0, 0, 46, 1),
                deckTop = s.uv(48, 0, 3, 3), deckSide = s.uv(52, 0, 3, 2);
        List<Cube> cubes = new ArrayList<>();
        for (double x : new double[]{-15, 28})
            for (double z : new double[]{-15, 12})
                cubes.add(cube(x, 0, z, x + 3, 11, z + 3, leg, leg, leg, leg, legEnd, legEnd));
        for (double z : new double[]{-14, 13}) cubes.add(cube(-12, 3, z, 28, 4, z + 1, bar, bar, barEnd, barEnd, bar, bar));
        cubes.add(cube(-16, 11, -16, 32, 13, 16, side, side, side, side, top, top));                 // plateau
        cubes.add(cube(-15, 13, -15, 31, 13.25, 15, matSide, matSide, matSide, matSide, mat, null)); // tapis
        cubes.add(cube(29, 13.25, -14, 31, 14.5, -11, deckSide, deckSide, deckSide, deckSide, deckTop, null));   // decks
        cubes.add(cube(-15, 13.25, 11, -13, 14.5, 14, deckSide, deckSide, deckSide, deckSide, deckTop, null));
        png(assets.resolve("textures/block/duel_table_big_model.png"), s.img);
        write(assets.resolve("models/block/duel_table_big.json"), blockModel("duel_table_big_model", cubes));
    }

    // =========================================================================== Table d'échange

    static void writeTradeTable(Path assets) throws IOException {
        Sheet s = new Sheet(32);
        wood(s, 0, 0, 16, 16, 31);
        s.fill(0, 12, 8, 1, WOOD_XD);
        for (int i = 0; i < 16; i++) s.px(i, 14, WOOD_L);
        s.fill(0, 15, 16, 1, WOOD_D);
        // nappe de velours rouge 14×14, bordure dorée
        s.noise(16, 16, 14, 14, VELVET, VELVET_D, VELVET_L, 32);
        s.border(16, 16, 14, 14, GOLD);
        s.border(17, 17, 12, 12, GOLD_D);
        // or (balance) 2×2, argent (plateaux) 2×2, dos de carte 3×3, émeraude 2×2
        s.fill(16, 0, 2, 2, GOLD); s.px(16, 0, GOLD_L); s.px(17, 1, GOLD_D);
        s.fill(18, 0, 2, 2, SILVER); s.px(18, 0, SILVER_L); s.px(19, 1, SILVER_D);
        s.fill(20, 0, 3, 3, CARD_BACK); s.px(21, 1, CARD_BACK_L);
        s.fill(23, 0, 2, 2, EMERALD); s.px(23, 0, 0xFF8CFFB0); s.px(24, 1, EMERALD_D);

        List<Cube> cubes = new ArrayList<>();
        frame(cubes, s);
        double[] cloth = s.uv(16, 16, 14, 14), clothSide = s.uv(16, 16, 14, 1), gold = s.uv(16, 0, 2, 2), silver = s.uv(18, 0, 2, 2),
                card = s.uv(20, 0, 3, 3), emerald = s.uv(23, 0, 2, 2);
        cubes.add(cube(1, 13, 1, 15, 13.25, 15, clothSide, clothSide, clothSide, clothSide, cloth, null));   // nappe
        // balance dorée : socle, colonne, fléau, suspentes, plateaux
        cubes.add(cube(6.5, 13.25, 6.5, 9.5, 14, 9.5, gold, gold, gold, gold, gold, null));
        cubes.add(cube(7.5, 14, 7.5, 8.5, 21, 8.5, gold, gold, gold, gold, gold, null));
        cubes.add(cube(2.5, 21, 7.5, 13.5, 21.75, 8.5, gold, gold, gold, gold, gold, gold));
        cubes.add(cube(3.25, 17.5, 7.75, 3.75, 21, 8.25, gold, gold, gold, gold, null, null));
        cubes.add(cube(12.25, 17.5, 7.75, 12.75, 21, 8.25, gold, gold, gold, gold, null, null));
        cubes.add(cube(1.5, 17, 6, 5.5, 17.5, 10, silver, silver, silver, silver, silver, silver));
        cubes.add(cube(10.5, 17, 6, 14.5, 17.5, 10, silver, silver, silver, silver, silver, silver));
        // une carte sur un plateau, une émeraude sur l'autre
        cubes.add(cube(2.5, 17.5, 7, 4.5, 17.75, 9, card, card, card, card, card, null));
        cubes.add(cube(11.75, 17.5, 7.25, 13.25, 18.5, 8.75, emerald, emerald, emerald, emerald, emerald, null));
        png(assets.resolve("textures/block/trade_table_model.png"), s.img);
        write(assets.resolve("models/block/trade_table.json"), blockModel("trade_table_model", cubes));
    }
}
