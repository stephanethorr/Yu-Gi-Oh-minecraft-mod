import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

/**
 * Dessine les quatre « lieux » (boutique de cartes, arène de duel, ruines, zone de duel) et écrit leurs modèles de structure dans
 * mod/src/main/resources/data/ygocraft/structure/places/. À relancer après une retouche, depuis la racine du dépôt :
 * {@code java tools/places/PlacesStructures.java}. Repères : x vers l'est, y vers le haut (0 = le sol), z vers le sud
 * (les entrées sont au sud).
 */
public class PlacesStructures {
    static final int DATA_VERSION = 5023;                       // Minecraft 26.3 (version.json : world_version)

    public static void main(String[] args) throws IOException {
        Path dir = Path.of("mod/src/main/resources/data/ygocraft/structure/places");
        Files.createDirectories(dir);
        shop().write(dir.resolve("shop.nbt"));
        arena().write(dir.resolve("arena.nbt"));
        ruins().write(dir.resolve("ruins.nbt"));
        zone().write(dir.resolve("zone.nbt"));
    }

    static Model shop() {
        Model m = new Model(15, 12, 13);
        m.fill(0, 1, 0, 14, 11, 12, "air");
        // parvis usé et plancher
        for (int x = 0; x <= 10; x++) for (int z = 9; z <= 12; z++)
            m.set(x, 0, z, mix(x, z, "stone_bricks", "stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks", "cobblestone"));
        for (int x = 1; x <= 9; x++) for (int z = 1; z <= 8; z++) m.set(x, 0, z, (x + z) % 2 == 0 ? "spruce_planks" : "dark_oak_planks");
        // murs : soubassement, torchis, ossature
        m.walls(1, 1, 1, 9, 1, 8, "cobblestone");
        m.walls(1, 2, 1, 9, 3, 8, "white_terracotta");
        m.walls(1, 4, 1, 9, 4, 8, "stripped_spruce_log", "axis", "x");
        for (int x : new int[] {1, 9}) {
            m.fill(x, 4, 2, x, 4, 7, "stripped_spruce_log", "axis", "z");
            for (int z : new int[] {1, 4, 8}) m.fill(x, 1, z, x, 4, z, "spruce_log");
            for (int z : new int[] {2, 3, 5, 6}) m.set(x, 2, z, "glass_pane");
        }
        // devanture ouverte sur toute la largeur
        m.fill(3, 1, 8, 7, 3, 8, "air");
        for (int x : new int[] {2, 8}) m.fill(x, 1, 8, x, 4, 8, "spruce_log");
        // pignons (devant et derrière) et toit à faîte nord-sud
        for (int i = 0; i < 5; i++) {
            for (int z : new int[] {1, 8}) m.fill(1 + i, 5 + i, z, 9 - i, 5 + i, z, i % 2 == 0 ? "spruce_planks" : "stripped_spruce_wood");
            m.fill(i, 4 + i, 0, i, 4 + i, 9, "dark_prismarine_stairs", "facing", "east");
            m.fill(10 - i, 4 + i, 0, 10 - i, 4 + i, 9, "dark_prismarine_stairs", "facing", "west");
        }
        m.fill(5, 9, 0, 5, 9, 9, "dark_prismarine_slab");
        for (int x : new int[] {4, 5, 6}) m.set(x, 6, 8, "purple_stained_glass");
        m.set(5, 7, 8, "purple_stained_glass");
        // cheminée qui fume
        m.fill(2, 1, 2, 2, 8, 2, "bricks");
        m.set(2, 9, 2, "campfire");
        // auvent rayé sur poteaux
        for (int x = 2; x <= 8; x++) m.set(x, 4, 9, x % 2 == 0 ? "red_wool" : "white_wool");
        for (int x : new int[] {2, 8}) m.fill(x, 1, 9, x, 3, 9, "spruce_fence");
        m.set(3, 3, 9, "lantern", "hanging", "true");
        m.set(7, 3, 9, "lantern", "hanging", "true");
        // comptoir, étagères, réserve
        m.fill(3, 1, 6, 6, 1, 6, "barrel", "facing", "up");
        m.set(3, 2, 6, "amethyst_cluster", "facing", "up");
        m.set(6, 2, 6, "candle", "candles", "3", "lit", "true");
        m.fill(3, 1, 2, 7, 3, 2, "bookshelf");
        m.set(5, 2, 2, "gold_block");
        m.fill(8, 1, 5, 8, 2, 5, "barrel", "facing", "west");
        m.chest(8, 1, 3, "west", "shop");
        m.fill(4, 1, 7, 6, 1, 8, "red_carpet");
        m.set(3, 4, 5, "shroomlight");
        m.set(7, 4, 5, "shroomlight");
        // grande carte en enseigne
        m.fill(0, 1, 11, 2, 5, 11, "smooth_quartz");
        m.fill(0, 2, 11, 2, 4, 11, "purple_wool");
        m.set(1, 3, 11, "gold_block");
        m.set(0, 4, 11, "yellow_wool");
        m.set(2, 2, 11, "yellow_wool");
        // jardinières, caisses
        for (int z = 2; z <= 7; z++) if (z != 4) m.set(0, 1, z, "flowering_azalea_leaves", "persistent", "true");
        m.set(9, 1, 9, "barrel", "facing", "up");
        m.set(10, 1, 9, "barrel", "facing", "south");
        m.set(9, 2, 9, "potted_red_tulip");
        // terrasse de jeu à l'est : table, deux sièges, toile tendue
        for (int x = 10; x <= 14; x++) for (int z = 2; z <= 8; z++) m.set(x, 0, z, "spruce_planks");
        for (int x : new int[] {11, 14}) for (int z : new int[] {3, 7}) m.fill(x, 1, z, x, 3, z, "spruce_fence");
        for (int x = 11; x <= 14; x++) for (int z = 3; z <= 7; z++)
            if (x == 11 || x == 14 || z == 3 || z == 7) m.set(x, 4, z, (x + z) % 2 == 0 ? "purple_wool" : "white_wool");
        m.set(12, 1, 5, "ygocraft:duel_table");
        m.set(12, 1, 4, "spruce_stairs", "facing", "north");
        m.set(12, 1, 6, "spruce_stairs", "facing", "south");
        m.set(14, 1, 8, "lantern");
        m.set(14, 1, 2, "composter");
        m.entity(5.5, 1, 4.5, 0f, Map.of("id", "ygocraft:merchant", "NoAI", (byte) 1, "Silent", (byte) 1,
                "PersistenceRequired", (byte) 1, "CustomName", Map.of("translate", "entity.ygocraft.merchant"),
                "CustomNameVisible", (byte) 1));
        return m;
    }

    static Model arena() {
        Model m = new Model(27, 12, 27);
        final int c = 13;
        m.fill(0, 1, 0, 26, 11, 26, "air");
        for (int x = 0; x <= 26; x++) for (int z = 0; z <= 26; z++) {
            int dx = x - c, dz = z - c;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > 13.4) continue;
            String out = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? "east" : "west") : (dz > 0 ? "south" : "north");
            m.set(x, 0, z, d <= 8.4 ? mix(x, z, "smooth_sandstone", "smooth_sandstone", "cut_sandstone", "sandstone")
                    : d <= 9.4 ? "chiseled_sandstone" : "stone_bricks");
            if (d <= 5.3) {                                                  // plateau : camp rouge, camp bleu
                m.set(x, 1, z, d > 4.3 ? "chiseled_polished_blackstone" : dx == 0 ? "gold_block"
                        : dx < 0 ? "red_nether_bricks" : "dark_prismarine");
            } else if (d > 8.4 && d <= 9.4) {
                m.set(x, 1, z, "sandstone_wall");
            } else if (d > 9.4 && d <= 12.4) {                               // trois rangs de gradins
                int rank = d <= 10.4 ? 1 : d <= 11.4 ? 2 : 3;
                for (int y = 1; y < rank; y++) m.set(x, y, z, "stone_bricks");
                m.set(x, rank, z, mix(x, z, "stone_brick_stairs", "stone_brick_stairs", "mossy_stone_brick_stairs"), "facing", out);
            } else if (d > 12.4) {                                           // mur extérieur à arcades
                double sector = Math.atan2(dz, dx) / (Math.PI / 8);
                boolean pillar = Math.abs(sector - Math.round(sector)) < 0.2;
                m.fill(x, 1, z, x, 4, z, mix(x, z, "stone_bricks", "stone_bricks", "cracked_stone_bricks", "mossy_stone_bricks"));
                if (pillar) {
                    m.fill(x, 1, z, x, 8, z, "quartz_pillar");
                    m.set(x, 9, z, "chiseled_quartz_block");
                    m.set(x, 10, z, "lantern");
                } else {
                    m.set(x, 7, z, "smooth_sandstone");
                    if (Math.floorMod((int) Math.floor(sector), 2) == 0) m.set(x, 6, z, dx < 0 ? "red_wool" : "blue_wool");
                }
            }
        }
        // entrée au sud, entre deux tours
        for (int x = c - 1; x <= c + 1; x++) for (int z = c + 8; z <= 26; z++) {
            m.set(x, 0, z, "polished_blackstone");
            m.fill(x, 1, z, x, 5, z, "air");
        }
        for (int x : new int[] {c - 2, c + 2}) {
            m.fill(x, 1, 25, x, 8, 26, "polished_blackstone_bricks");
            m.set(x, 9, 26, "soul_lantern");
        }
        m.fill(c - 1, 6, 26, c + 1, 7, 26, "polished_blackstone_bricks");
        m.set(c, 7, 26, "gold_block");
        // loge du champion au nord, escalier, trône et dais ; le repère « champion » est posé dessus
        m.fill(c - 3, 1, 1, c + 3, 2, 4, "polished_blackstone_bricks");
        m.fill(c - 3, 3, 1, c + 3, 3, 4, "polished_blackstone");
        m.fill(c - 3, 4, 1, c + 3, 7, 4, "air");
        for (int i = 0; i < 3; i++) {
            m.fill(c - 1, 1, 7 - i, c + 1, 1 + i, 7 - i, "polished_blackstone_bricks");
            m.fill(c - 1, 1 + i, 7 - i, c + 1, 1 + i, 7 - i, "polished_blackstone_brick_stairs", "facing", "north");
        }
        m.fill(c - 2, 4, 1, c + 2, 7, 1, "purple_wool");
        for (int x : new int[] {c - 3, c + 3}) {
            m.fill(x, 4, 1, x, 8, 1, "quartz_pillar");
            m.fill(x, 4, 4, x, 8, 4, "quartz_pillar");
        }
        m.fill(c - 3, 9, 1, c + 3, 9, 4, "quartz_slab");
        m.set(c, 8, 1, "gold_block");
        m.set(c, 4, 2, "quartz_stairs", "facing", "north");
        m.chest(c + 2, 4, 2, "south", "arena");
        m.entity(c + 0.5, 4, 3.5, 0f, Map.of("id", "minecraft:marker", "Tags", List.of("ygocraft.places.champion")));
        // la table de duel au centre, les feux de chaque camp et le duelliste de l'arène
        m.set(c, 2, c, "ygocraft:duel_table");
        for (int z : new int[] {c - 3, c + 3}) {
            m.set(c - 3, 2, z, "lantern");
            m.set(c + 3, 2, z, "soul_lantern");
        }
        m.entity(c + 0.5, 2, c - 2.5, 0f, Map.of("id", "ygocraft:duelist", "Tags", List.of("ygocraft.places.resident"),
                "PersistenceRequired", (byte) 1));
        return m;
    }

    /**
     * Plateforme de duel surélevée : camp bleu au nord, camp rouge au sud. De chaque côté, comme sur un vrai tapis,
     * 5 zones Magie/Piège et 5 zones Monstre (une zone = une carte de 2 × 3 blocs), séparées par une ligne au milieu.
     */
    static Model zone() {
        Model m = new Model(22, 15, 35);
        m.fill(0, 1, 0, 21, 14, 34, "air");
        for (int x = 2; x <= 19; x++) for (int z = 4; z <= 30; z++) {
            if ((x == 2 || x == 19) && (z == 4 || z == 30)) continue;                    // coins coupés
            boolean edge = x == 2 || x == 19 || z <= 7 || z >= 27;
            String camp = z <= 7 ? "blue_concrete" : z >= 27 ? "red_concrete" : "light_gray_concrete";
            m.set(x, 0, z, "polished_deepslate");
            m.set(x, 1, z, edge ? camp : "gray_concrete");
            m.set(x, 2, z, edge ? camp : "gray_concrete");
            m.set(x, 3, z, edge ? camp : "polished_deepslate");
        }
        for (int c = 0; c < 5; c++) {
            card(m, c, 9, "cyan_concrete");                  // Magie/Piège
            card(m, c, 13, "orange_terracotta");             // Monstre
            card(m, c, 19, "orange_terracotta");
            card(m, c, 23, "cyan_concrete");
        }
        for (int x = 3; x <= 18; x++) m.set(x, 3, 17, "gold_block");                     // la séparation
        for (int x : new int[] {3, 18}) for (int z : new int[] {8, 17, 26}) m.set(x, 3, z, "sea_lantern");
        // emblème maison sur les deux grands flancs : une carte entre deux traits
        for (int x : new int[] {2, 19}) {
            m.fill(x, 1, 16, x, 3, 18, "black_concrete");
            m.set(x, 2, 17, "gold_block");
            for (int z : new int[] {11, 12, 13, 21, 22, 23}) m.set(x, 2, z, "black_concrete");
        }
        camp(m, 7, 4, 14, "blue_concrete", "light_blue_concrete", "south");
        camp(m, 27, 30, 7, "red_concrete", "pink_concrete", "north");
        // escaliers d'accès, à chaque bout
        for (int i = 0; i < 4; i++) for (int x = 9; x <= 12; x++) {
            if (i > 0) { m.fill(x, 1, i, x, i, i, "gray_concrete"); m.fill(x, 1, 34 - i, x, i, 34 - i, "gray_concrete"); }
            m.set(x, 1 + i, i, "polished_andesite_stairs", "facing", "south");
            m.set(x, 1 + i, 34 - i, "polished_andesite_stairs", "facing", "north");
        }
        // quatre mâts lumineux
        for (int x : new int[] {1, 20}) for (int z : new int[] {4, 30}) {
            String color = z == 4 ? "blue_concrete" : "red_concrete", light = z == 4 ? "pearlescent_froglight" : "ochre_froglight";
            m.fill(x, 0, z, x, 8, z, "andesite_wall");
            m.set(x, 9, z, color);
            m.fill(x, 10, z - 1, x, 13, z + 1, color);
            m.fill(x, 11, z, x, 13, z, light);
        }
        m.set(10, 4, 17, "ygocraft:duel_table");
        m.chest(9, 8, 29, "north", "zone");
        m.entity(11.0, 4, 10.5, 0f, Map.of("id", "ygocraft:duelist", "Tags", List.of("ygocraft.places.resident"),
                "PersistenceRequired", (byte) 1));
        return m;
    }

    /** Une zone de carte (2 × 3 blocs) au sol du terrain : colonne 0..4, première rangée {@code z}. */
    static void card(Model m, int column, int z, String block) {
        int x = 4 + 3 * column;
        m.fill(x, 3, z, x + 1, 3, z + 2, block);
    }

    /**
     * Un bout de la zone : la tour-pupitre du duelliste (sommet à y = 7), {@code front} = rangée côté terrain,
     * {@code steps} = colonne de l'escalier qui monte du sol du camp au sommet.
     */
    static void camp(Model m, int front, int back, int steps, String color, String stripe, String facing) {
        int step = front < back ? 1 : -1;                    // du terrain vers l'extérieur
        for (int x = 8; x <= 13; x++) for (int z = front; z != back + step; z += step) m.fill(x, 4, z, x, 7, z, color);
        for (int x = 9; x <= 12; x++) m.fill(x, 6, front - step, x, 7, front - step, color);     // nez en surplomb
        for (int x : new int[] {9, 12}) {                    // bandes claires sur les deux faces
            m.fill(x, 4, back, x, 7, back, stripe);
            m.fill(x, 6, front - step, x, 7, front - step, stripe);
        }
        for (int x = 10; x <= 11; x++) m.set(x, 6, back, "black_concrete");
        // au sommet : garde-corps côté terrain, pupitre et poignées
        for (int x = 9; x <= 12; x++) m.set(x, 8, front - step, x == 9 || x == 12 ? stripe : color);
        for (int x = 10; x <= 11; x++) m.set(x, 8, front, "polished_blackstone_stairs", "facing", facing, "half", "top");
        for (int x : new int[] {8, 13}) m.fill(x, 8, front, x, 8, front + step, "iron_bars");
        for (int i = 0; i < 3; i++) {
            int z = back - i * step;
            if (i > 0) m.fill(steps, 4, z, steps, 3 + i, z, color);
            m.set(steps, 4 + i, z, "polished_andesite_stairs", "facing", facing);
        }
    }

    /** Matériau varié mais toujours le même d'une génération à l'autre. */
    static String mix(int x, int z, String... blocks) {
        return blocks[Math.floorMod(x * 31 + z * 17 + x * z * 7, blocks.length)];
    }

    static Model ruins() {
        Model m = new Model(13, 7, 13);
        m.fill(0, 1, 0, 12, 6, 12, "air");
        for (int x = 0; x <= 12; x++) for (int z = 0; z <= 12; z++) {
            int h = Math.floorMod(x * 31 + z * 17 + x * z * 7, 11);        // usure fixe, pas de hasard
            m.set(x, 0, z, h < 3 ? "mossy_cobblestone" : h < 5 ? "cracked_stone_bricks" : h < 8 ? "mossy_stone_bricks"
                    : h < 9 ? "moss_block" : "coarse_dirt");
        }
        int[][] wall = {
                // x, z, hauteur : pans de murs effondrés sur le pourtour
                {1, 1, 4}, {2, 1, 4}, {3, 1, 3}, {4, 1, 1}, {8, 1, 2}, {9, 1, 3}, {10, 1, 3}, {11, 1, 2},
                {1, 2, 3}, {1, 3, 2}, {1, 5, 1}, {1, 9, 2}, {1, 10, 3}, {1, 11, 2},
                {11, 2, 1}, {11, 6, 2}, {11, 7, 1}, {11, 11, 1}, {2, 11, 1}, {9, 11, 2}};
        for (int[] w : wall) for (int y = 1; y <= w[2]; y++)
            m.set(w[0], y, w[1], (w[0] + w[1] + y) % 3 == 0 ? "mossy_stone_bricks" : (y == w[2] ? "cracked_stone_bricks" : "stone_bricks"));
        // arche brisée et colonne couchée
        for (int x : new int[] {4, 8}) m.fill(x, 1, 3, x, 4, 3, "chiseled_stone_bricks");
        m.set(5, 4, 3, "stone_brick_stairs", "facing", "west", "half", "top");
        m.set(7, 4, 3, "stone_brick_stairs", "facing", "east", "half", "top");
        m.fill(3, 1, 8, 6, 1, 8, "quartz_pillar", "axis", "x");
        m.set(8, 1, 8, "quartz_pillar", "axis", "x");
        // la table de duel oubliée, le coffre sous l'arche
        m.set(6, 1, 6, "ygocraft:duel_table");
        m.chest(6, 1, 2, "south", "ruins");
        m.set(5, 1, 2, "stone_brick_slab");
        m.set(2, 1, 2, "cobweb");
        m.set(10, 1, 2, "cobweb");
        m.set(9, 1, 9, "soul_lantern");
        m.set(3, 1, 5, "moss_carpet");
        m.set(8, 1, 5, "moss_carpet");
        return m;
    }

    /** Un modèle : blocs par position (les cases non posées laissent le terrain en place) et entités. */
    static final class Model {
        final int sx, sy, sz;
        final Map<List<Integer>, Block> blocks = new LinkedHashMap<>();
        final List<Object> entities = new ArrayList<>();

        record Block(Map<String, Object> state, Map<String, Object> nbt) {}

        Model(int sx, int sy, int sz) { this.sx = sx; this.sy = sy; this.sz = sz; }

        static Map<String, Object> state(String name, String... props) {
            Map<String, Object> s = new LinkedHashMap<>();
            s.put("id", name.contains(":") ? name : "minecraft:" + name);
            if (props.length > 0) {
                Map<String, Object> p = new LinkedHashMap<>();
                for (int i = 0; i < props.length; i += 2) p.put(props[i], props[i + 1]);
                s.put("properties", p);
            }
            return s;
        }

        void set(int x, int y, int z, String name, String... props) { put(x, y, z, new Block(state(name, props), null)); }

        void chest(int x, int y, int z, String facing, String loot) {
            put(x, y, z, new Block(state("chest", "facing", facing),
                    Map.of("id", "minecraft:chest", "LootTable", "ygocraft:chests/places/" + loot)));
        }

        private void put(int x, int y, int z, Block b) {
            if (x < 0 || y < 0 || z < 0 || x >= sx || y >= sy || z >= sz) throw new IllegalArgumentException(x + " " + y + " " + z);
            blocks.put(List.of(x, y, z), b);
        }

        void fill(int x1, int y1, int z1, int x2, int y2, int z2, String name, String... props) {
            for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++) set(x, y, z, name, props);
        }

        void walls(int x1, int y1, int z1, int x2, int y2, int z2, String name, String... props) {
            for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++)
                if (x == x1 || x == x2 || z == z1 || z == z2) set(x, y, z, name, props);
        }

        void entity(double x, double y, double z, float yaw, Map<String, Object> nbt) {
            Map<String, Object> data = new LinkedHashMap<>(nbt);
            data.put("Rotation", List.of(yaw, 0f));
            entities.add(Map.of("pos", List.of(x, y, z), "blockPos", List.of((int) x, (int) y, (int) z), "nbt", data));
        }

        void write(Path file) throws IOException {
            List<Object> palette = new ArrayList<>(), list = new ArrayList<>();
            blocks.forEach((pos, b) -> {
                if (!palette.contains(b.state())) palette.add(b.state());
                Map<String, Object> e = new LinkedHashMap<>();
                e.put("pos", pos);
                e.put("state", palette.indexOf(b.state()));
                if (b.nbt() != null) e.put("nbt", b.nbt());
                list.add(e);
            });
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("DataVersion", DATA_VERSION);
            root.put("size", List.of(sx, sy, sz));
            root.put("palette", palette);
            root.put("blocks", list);
            root.put("entities", entities);
            try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(file)))) {
                out.writeByte(type(root));
                out.writeUTF("");
                nbt(out, root);
            }
            System.out.println(file + " : " + list.size() + " blocs, " + entities.size() + " entités");
        }

        static int type(Object o) {
            return switch (o) {
                case Byte b -> 1;
                case Integer i -> 3;
                case Float f -> 5;
                case Double d -> 6;
                case String s -> 8;
                case List<?> l -> 9;
                case Map<?, ?> map -> 10;
                default -> throw new IllegalArgumentException(o.toString());
            };
        }

        static void nbt(DataOutputStream out, Object o) throws IOException {
            switch (o) {
                case Byte b -> out.writeByte(b);
                case Integer i -> out.writeInt(i);
                case Float f -> out.writeFloat(f);
                case Double d -> out.writeDouble(d);
                case String s -> out.writeUTF(s);
                case List<?> l -> {
                    out.writeByte(l.isEmpty() ? 0 : type(l.getFirst()));
                    out.writeInt(l.size());
                    for (Object e : l) nbt(out, e);
                }
                case Map<?, ?> map -> {
                    for (var e : new java.util.TreeMap<Object, Object>(map).entrySet()) {   // ordre stable : mêmes octets à chaque fois
                        out.writeByte(type(e.getValue()));
                        out.writeUTF((String) e.getKey());
                        nbt(out, e.getValue());
                    }
                    out.writeByte(0);
                }
                default -> throw new IllegalArgumentException(o.toString());
            }
        }
    }
}
