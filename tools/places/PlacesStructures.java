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
 * Dessine les trois « lieux » (boutique de cartes, arène de duel, ruines) et écrit leurs modèles de structure dans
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
    }

    static Model shop() {
        Model m = new Model(11, 8, 10);
        m.fill(1, 0, 1, 9, 0, 7, "spruce_planks");
        m.fill(0, 0, 8, 10, 0, 9, "stone_bricks");              // parvis
        m.fill(0, 1, 0, 10, 7, 9, "air");
        // murs : soubassement de pierre, murs de terre cuite, ossature d'épicéa
        m.walls(1, 1, 1, 9, 1, 7, "stone_bricks");
        m.walls(1, 2, 1, 9, 3, 7, "white_terracotta");
        m.walls(1, 4, 1, 9, 4, 7, "stripped_spruce_log", "axis", "x");
        for (int x : new int[] {1, 9}) for (int z : new int[] {1, 7}) m.fill(x, 1, z, x, 4, z, "spruce_log");
        m.fill(5, 1, 7, 5, 2, 7, "air");                        // porte ouverte
        for (int x : new int[] {2, 3, 7, 8}) m.set(x, 2, 7, "glass");
        for (int z : new int[] {3, 4, 5}) { m.set(1, 2, z, "glass"); m.set(9, 2, z, "glass"); }
        // toit à deux pans (faîte est-ouest)
        for (int i = 0; i < 4; i++) {
            m.fill(0, 4 + i, 8 - i, 10, 4 + i, 8 - i, "dark_oak_stairs", "facing", "north");
            m.fill(0, 4 + i, i, 10, 4 + i, i, "dark_oak_stairs", "facing", "south");
            if (i > 0) for (int x : new int[] {1, 9}) m.fill(x, 4 + i, i + 1, x, 4 + i, 7 - i, "spruce_planks");
        }
        m.fill(0, 7, 4, 10, 7, 4, "dark_oak_slab");
        // auvent rayé au-dessus de l'entrée
        for (int x = 2; x <= 8; x++) m.set(x, 3, 8, x % 2 == 0 ? "red_wool" : "white_wool");
        // comptoir, étagères, réserve
        m.fill(3, 1, 3, 7, 1, 3, "barrel", "facing", "up");
        m.fill(2, 1, 2, 2, 3, 2, "bookshelf");
        m.fill(8, 1, 2, 8, 3, 2, "bookshelf");
        m.set(3, 2, 3, "amethyst_cluster", "facing", "up");
        m.set(7, 2, 3, "flower_pot");
        m.chest(8, 1, 3, "west", "shop");
        m.fill(3, 1, 5, 7, 1, 6, "red_carpet");
        m.set(5, 3, 4, "lantern", "hanging", "true");
        m.set(5, 4, 4, "spruce_fence");
        m.set(5, 5, 4, "spruce_fence");
        m.set(5, 6, 4, "spruce_planks");
        m.set(1, 1, 9, "lantern");
        m.set(9, 1, 9, "lantern");
        m.entity(5.5, 1, 2.5, 0f, Map.of("id", "ygocraft:merchant", "NoAI", (byte) 1, "Silent", (byte) 1,
                "PersistenceRequired", (byte) 1, "CustomName", Map.of("translate", "entity.ygocraft.merchant"),
                "CustomNameVisible", (byte) 1));
        return m;
    }

    static Model arena() {
        Model m = new Model(19, 8, 19);
        m.fill(0, 1, 0, 18, 7, 18, "air");
        for (int x = 0; x <= 18; x++) for (int z = 0; z <= 18; z++) {
            int d = (x - 9) * (x - 9) + (z - 9) * (z - 9);
            m.set(x, 0, z, d <= 9 ? "purpur_block" : d <= 16 ? "gold_block" : d <= 49 ? "polished_blackstone"
                    : d <= 64 ? "chiseled_polished_blackstone" : "stone_bricks");
        }
        // gradins est et ouest (deux rangs)
        for (int z = 4; z <= 14; z++) {
            m.set(2, 1, z, "stone_brick_stairs", "facing", "west");
            m.set(1, 1, z, "stone_bricks");
            m.set(1, 2, z, "stone_brick_stairs", "facing", "west");
            m.set(16, 1, z, "stone_brick_stairs", "facing", "east");
            m.set(17, 1, z, "stone_bricks");
            m.set(17, 2, z, "stone_brick_stairs", "facing", "east");
        }
        // colonnes d'angle avec lanternes
        for (int x : new int[] {2, 16}) for (int z : new int[] {2, 16}) {
            m.fill(x, 1, z, x, 4, z, "quartz_pillar");
            m.set(x, 5, z, "chiseled_quartz_block");
            m.set(x, 6, z, "lantern");
        }
        // estrade du champion, au nord, sous un fronton ; le repère « champion » est posé dessus
        m.fill(6, 1, 1, 12, 1, 3, "polished_blackstone_bricks");
        m.fill(7, 1, 4, 11, 1, 4, "polished_blackstone_brick_stairs", "facing", "north");
        for (int x : new int[] {6, 12}) m.fill(x, 2, 1, x, 4, 1, "quartz_pillar");
        m.fill(6, 5, 1, 12, 5, 1, "quartz_block");
        m.fill(8, 6, 1, 10, 6, 1, "quartz_slab");
        m.set(9, 5, 1, "gold_block");
        m.fill(8, 2, 1, 10, 4, 1, "purple_wool");
        m.chest(11, 2, 2, "south", "arena");
        m.entity(9.5, 2, 2.5, 0f, Map.of("id", "minecraft:marker", "Tags", List.of("ygocraft.places.champion")));
        // la table de duel au centre et le duelliste de l'arène
        m.set(9, 1, 9, "ygocraft:duel_table");
        m.entity(9.5, 1, 6.5, 0f, Map.of("id", "ygocraft:duelist", "Tags", List.of("ygocraft.places.resident"),
                "PersistenceRequired", (byte) 1));
        // portail d'entrée au sud
        for (int x : new int[] {6, 12}) { m.fill(x, 1, 17, x, 3, 17, "stone_brick_wall"); m.set(x, 4, 17, "lantern"); }
        return m;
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
                    for (var e : map.entrySet()) {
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
