package com.ygocraft.mod.shadow;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.ygocraft.mod.YgoCraftMod;
import com.ygocraft.mod.block.ShadowBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.Optional;

/** Les ruines du royaume : une structure ({@code worldgen/structure/*.json}, champ {@code kind}), bâties par le code. */
public final class ShadowRuin extends Structure {
    public static final MapCodec<ShadowRuin> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i), Codec.STRING.fieldOf("kind").forGetter(s -> s.kind)).apply(i, ShadowRuin::new));

    /** Hauteur de la boîte d'une construction. */
    static int height(String kind) {
        return switch (kind) {
            case "cathedral" -> 58;
            case "black_pyramid" -> 32;
            case "sanctuary" -> 48;
            default -> 22;
        };
    }

    /** Qui gagne quand deux constructions se chevauchent : le sanctuaire, puis les grands monuments. */
    static int rank(String kind) { return kind.equals("sanctuary") ? 2 : half(kind) > 10 ? 1 : 0; }

    /** Demi-largeur de la boîte : les grands monuments débordent sur plusieurs tronçons. */
    static int half(String kind) {
        return switch (kind) {
            case "colosseum" -> 24;
            case "cathedral" -> 32;
            case "black_pyramid" -> 30;
            default -> 10;
        };
    }

    private static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, "chests/shadow_ruin"));

    private static final ResourceKey<LootTable> SMALL_LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(YgoCraftMod.MOD_ID, "chests/shadow_small"));

    private final String kind;

    private ShadowRuin(StructureSettings settings, String kind) {
        super(settings);
        this.kind = kind;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        int x = ctx.chunkPos().getMiddleBlockX(), z = ctx.chunkPos().getMiddleBlockZ(), y = dry(ctx, x, z), half = half(kind);
        if (y <= ShadowFeature.WATER_Y) return Optional.empty();
        for (int dx : new int[]{-half, half})                                  // pas les pieds dans une rivière
            for (int dz : new int[]{-half, half})
                if (dry(ctx, x + dx, z + dz) <= ShadowFeature.WATER_Y) return Optional.empty();
        return onTopOfChunkCenter(ctx, Heightmap.Types.WORLD_SURFACE_WG, builder ->
                builder.addPiece(new Piece(kind, new BoundingBox(x - half, y - 1, z - half, x + half, y + height(kind), z + half))));
    }

    private static int dry(GenerationContext ctx, int x, int z) {
        return ctx.chunkGenerator().getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, ctx.heightAccessor(), ctx.randomState());
    }

    @Override public StructureType<?> type() { return ShadowRealm.RUIN_TYPE; }

    /**
     * La ruine entière, en coordonnées relatives au centre (y = 0 : le sol où l'on marche). Appelée une fois par
     * tronçon touché : tout le hasard vient de la position, jamais du {@code random} reçu.
     */
    public static final class Piece extends StructurePiece {
        private final String kind;
        private WorldGenLevel level;
        private BoundingBox clip;
        private java.util.List<BoundingBox> reserved = java.util.List.of();

        Piece(String kind, BoundingBox box) {
            super(ShadowRealm.RUIN_PIECE, 0, box);
            this.kind = kind;
        }

        Piece(CompoundTag tag) {
            super(ShadowRealm.RUIN_PIECE, tag);
            this.kind = tag.getStringOr("kind", "broken_tower");
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) { tag.putString("kind", kind); }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                                BoundingBox clip, ChunkPos chunk, BlockPos pivot) {
            this.level = level;
            this.clip = clip;
            reserved = structures.startsForStructure(chunk.x(), chunk.z(), s -> s instanceof ShadowRuin).stream()
                    .flatMap(start -> start.getPieces().stream())
                    .filter(p -> p instanceof Piece o && rank(o.kind) > rank(kind)).map(StructurePiece::getBoundingBox).toList();
            switch (kind) {
                case "sanctuary" -> sanctuary();
                case "broken_tower" -> tower();
                case "fallen_temple" -> temple();
                case "necropolis" -> necropolis();
                case "colosseum" -> colosseum();
                case "black_pyramid" -> pyramid();
                case "cathedral" -> cathedral();
                case "dry_well" -> well();
                case "giant_sword" -> sword();
                case "dead_camp" -> camp();
                case "sand_wreck" -> wreck();
                case "stone_hand" -> hand();
                case "ritual_circle" -> circle();
                case "hanging_cage" -> cage();
                case "giant_skull" -> skull();
                case "bone_altar" -> boneAltar();
                case "colossus_head" -> colossusHead();
                case "pale_spiral" -> spiral();
                default -> arches();
            }
        }

        private BlockPos at(int x, int y, int z) {
            int half = half(kind);
            return new BlockPos(boundingBox.minX() + half + x, boundingBox.minY() + 1 + y, boundingBox.minZ() + half + z);
        }

        /** Hasard stable d'une case (0 à {@code bound - 1}). */
        private int noise(int x, int y, int z, int bound) {
            BlockPos p = at(x, y, z);
            long h = p.getX() * 3129871L ^ p.getZ() * 116129781L ^ p.getY() * 42317861L;
            h = h * h * 42317861L + h * 11L;
            return (int) Math.floorMod(h >> 16, (long) bound);
        }

        private void set(int x, int y, int z, BlockState state) {
            BlockPos p = at(x, y, z);
            if (clip.isInside(p) && !taken(p)) level.setBlock(p, state, Block.UPDATE_CLIENTS);
        }

        /** Case dans l'emprise d'une construction prioritaire : on n'y touche pas. */
        private boolean taken(BlockPos p) {
            for (BoundingBox b : reserved)
                if (p.getX() >= b.minX() && p.getX() <= b.maxX() && p.getZ() >= b.minZ() && p.getZ() <= b.maxZ()) return true;
            return false;
        }

        private void set(int x, int y, int z, Block block) { set(x, y, z, block.defaultBlockState()); }

        /** Maçonnerie usée : briques d'ombre mêlées de pierres noires et d'ardoise sombres du jeu. */
        private void brick(int x, int y, int z) {
            set(x, y, z, switch (noise(x, y, z, 10)) {
                case 0, 1 -> ShadowBlocks.CRACKED_GLOOM_BRICKS;
                case 2 -> Blocks.POLISHED_BLACKSTONE_BRICKS;
                case 3 -> Blocks.CRACKED_DEEPSLATE_TILES;
                default -> ShadowBlocks.GLOOM_BRICKS;
            });
        }

        /** Sol dallé (dalles manquantes au bord), fondations jusqu'à la terre et air au-dessus. */
        private void floor(int rx, int rz) {
            for (int x = -rx; x <= rx; x++)
                for (int z = -rz; z <= rz; z++) {
                    boolean edge = Math.abs(x) == rx || Math.abs(z) == rz;
                    clear(x, z, rx, rz);
                    if (edge && noise(x, -1, z, 3) == 0) continue;
                    brick(x, -1, z);
                    for (int y = -2; y >= -6; y--) {
                        BlockPos p = at(x, y, z);
                        if (!clip.isInside(p) || !level.getBlockState(p).canBeReplaced()) break;
                        set(x, y, z, ShadowBlocks.GLOOM_STONE);
                    }
                }
        }

        /**
         * Dégage la colonne au-dessus du sol (arbres, rochers, bosse du terrain) : en arrondi et en pente douce, pour
         * ne pas tailler un carré à bords droits dans les collines.
         */
        private void clear(int x, int z, int rx, int rz) {
            double d = (double) x * x / (rx * rx) + (double) z * z / (rz * rz);
            int from = d <= 0.8 ? 0 : (int) Math.ceil((d - 0.8) * 4) + noise(x, 0, z, 2);
            for (int y = from; y < height(kind); y++) set(x, y, z, Blocks.AIR);
        }

        /** Colonne de {@code height} blocs, couronnée d'une pierre runique si elle est entière. */
        private void pillar(int x, int z, int height, boolean whole) {
            for (int y = 0; y < height; y++) brick(x, y, z);
            if (whole) {
                set(x, height, z, ShadowBlocks.RUNE_STONE);
                set(x, height + 1, z, Blocks.SOUL_LANTERN);
            }
        }

        private void chest(int x, int y, int z) { chest(x, y, z, LOOT); }

        /** Toute construction a au moins celui-ci : des broutilles (plus les boosters et sacs de pièces de tout coffre). */
        private void smallChest(int x, int y, int z) { chest(x, y, z, SMALL_LOOT); }

        private void chest(int x, int y, int z, ResourceKey<LootTable> loot) {
            BlockPos p = at(x, y, z);
            if (clip.isInside(p) && !taken(p))
                createChest(level, clip, RandomSource.create(p.asLong()), p.getX(), p.getY(), p.getZ(), loot);
        }

        /** Générateur de monstres (muet si {@code shadow_realm.monsters} est coupé, voir {@code ShadowSpawnerMixin}). */
        private void spawner(int x, int y, int z, EntityType<?> type) {
            set(x, y, z, Blocks.SPAWNER);
            BlockPos p = at(x, y, z);
            if (clip.isInside(p) && !taken(p) && level.getBlockEntity(p) instanceof SpawnerBlockEntity spawner)
                spawner.setEntityId(type, RandomSource.create(p.asLong()));
        }

        /** Sanctuaire du Gardien : esplanade, portail de pierre à voile de cristal et quatre obélisques. */
        private void sanctuary() {
            floor(8, 8);
            for (int x = -2; x <= 2; x++)
                for (int z = -2; z <= 2; z++) if (Math.abs(x) == 2 || Math.abs(z) == 2) set(x, -1, z, ShadowBlocks.RUNE_STONE);
            for (int y = 0; y <= 8; y++)
                for (int s : new int[]{-4, -3, 3, 4}) brick(s, y, -6);
            for (int x = -4; x <= 4; x++) { brick(x, 8, -6); brick(x, 9, -6); }
            for (int x = -2; x <= 2; x++) set(x, 10, -6, ShadowBlocks.RUNE_STONE);
            for (int x = -2; x <= 2; x++)
                for (int y = 0; y <= 7; y++)
                    if (noise(x, y, -6, 3) != 0) set(x, y, -6, ShadowBlocks.SOUL_CRYSTAL);
            smallChest(6, 0, -5);
            for (int y = 11; y < height(kind); y++) set(0, y, -6, Blocks.END_ROD);        // colonne pâle, vue de loin
            for (int sx : new int[]{-7, 7})
                for (int sz : new int[]{-7, 7}) {
                    pillar(sx, sz, 7, false);
                    set(sx, 7, sz, ShadowBlocks.SOUL_CRYSTAL);
                    set(sx, 8, sz, ShadowBlocks.SOUL_CRYSTAL);
                }
        }

        /** Tour brisée : mur rond éventré, plus haut d'un côté, coffre au fond. */
        private void tower() {
            floor(5, 5);
            for (int x = -5; x <= 5; x++)
                for (int z = -5; z <= 5; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d < 4.2 || d > 5.3) continue;
                    int height = Math.max(1, 7 - z + noise(x, 0, z, 4));
                    for (int y = 0; y < height; y++) {
                        if (z > 3 && Math.abs(x) <= 1 && y < 3) continue;          // entrée
                        if (y % 5 == 3 && (x == 0 || z == 0)) continue;            // meurtrières
                        brick(x, y, z);
                    }
                }
            for (int i = 0; i < 14; i++) set(noise(i, 1, 0, 13) - 6, 0, 5 + noise(i, 2, 0, 4), ShadowBlocks.CRACKED_GLOOM_BRICKS);
            set(-2, 0, -2, ShadowBlocks.SOUL_CRYSTAL);
            set(2, 0, -3, Blocks.SOUL_LANTERN);
            chest(0, 0, -3);
        }

        /** Temple effondré : colonnade inégale, poutres tombées, autel et coffre. */
        private void temple() {
            floor(6, 9);
            for (int z = -8; z <= 8; z += 4)
                for (int x : new int[]{-5, 5}) {
                    boolean whole = noise(x, 0, z, 2) == 0;
                    pillar(x, z, whole ? 6 : 1 + noise(x, 1, z, 4), whole);
                }
            for (int x = -5; x <= 5; x++) if (noise(x, 7, -8, 4) != 0) brick(x, 7, -8);
            pillar(-5, -8, 7, false);
            pillar(5, -8, 7, false);
            for (int z = -2; z <= 3; z++) set(2, 0, z, ShadowBlocks.GLOOM_BRICKS);             // colonne couchée
            set(2, 0, 4, ShadowBlocks.CRACKED_GLOOM_BRICKS);
            for (int x = -1; x <= 1; x++) set(x, 0, -6, ShadowBlocks.RUNE_STONE);
            set(0, 1, -6, ShadowBlocks.SOUL_CRYSTAL);
            chest(0, 0, -7);
        }

        /** Nécropole : rangées de stèles, ossements et un petit caveau. */
        private void necropolis() {
            for (int x = -8; x <= 8; x++)
                for (int z = -8; z <= 8; z++) {
                    clear(x, z, 8, 8);
                    set(x, -1, z, noise(x, -1, z, 5) == 0 ? ShadowBlocks.GLOOM_STONE : ShadowBlocks.ASH_BLOCK);
                    set(x, -2, z, ShadowBlocks.GLOOM_STONE);
                    boolean border = Math.abs(x) == 8 || Math.abs(z) == 8;
                    if (border && !(Math.abs(x) <= 1 && z == 8) && noise(x, 0, z, 4) != 0) brick(x, 0, z);
                }
            for (int x = -6; x <= 6; x += 3)
                for (int z = -2; z <= 6; z += 4) {
                    brick(x, 0, z);
                    if (noise(x, 1, z, 3) != 0) brick(x, 1, z);
                    if (noise(x, 2, z, 4) == 0) set(x, 2, z, ShadowBlocks.RUNE_STONE);
                    set(x, -1, z + 1, ShadowBlocks.ANCIENT_BONE);
                    if (noise(x, 0, z, 3) == 0) set(x, 0, z + 1, ShadowBlocks.ANCIENT_SKULL);
                }
            for (int x = -3; x <= 3; x++)                                      // caveau
                for (int z = -7; z <= -4; z++) {
                    if (Math.abs(x) == 3 || z == -7) for (int y = 0; y < 3; y++) brick(x, y, z);
                    brick(x, 3, z);
                }
            set(-2, 0, -6, ShadowBlocks.SOUL_CRYSTAL);
            set(2, 0, -6, Blocks.SOUL_LANTERN);
            chest(0, 0, -6);
        }

        /** Arches brisées : les restes d'un aqueduc, avec ses gravats. */
        private void arches() {
            for (int i = 0; i < 4; i++) {
                int x = -9 + i * 6;
                int height = 5 + noise(i, 0, 0, 3);
                for (int y = -4; y < height; y++)
                    for (int dz = -1; dz <= 0; dz++) { brick(x, y, dz); brick(x + 1, y, dz); }
                if (i == 3 || noise(i, 1, 0, 4) == 0) continue;               // travée effondrée
                for (int k = 2; k < 6; k++)
                    for (int dz = -1; dz <= 0; dz++) {
                        brick(x + k, 5, dz);
                        if (k == 2 || k == 5) brick(x + k, 4, dz);
                    }
            }
            for (int i = 0; i < 24; i++) {
                int x = noise(i, 0, 1, 19) - 9, z = 1 + noise(i, 0, 2, 4);
                set(x, 0, z, noise(i, 0, 3, 3) == 0 ? ShadowBlocks.GLOOM_STONE.defaultBlockState()
                        : ShadowBlocks.DEAD_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            }
            for (int y = 0; y < 2; y++) set(-9, y, -2, ShadowBlocks.RUNE_STONE);
            chest(-7, 0, 1);
        }

        // ------------------------------------------------------------ outils communs

        private void box(int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
            for (int x = x1; x <= x2; x++)
                for (int y = y1; y <= y2; y++)
                    for (int z = z1; z <= z2; z++) set(x, y, z, block);
        }

        /** Dégage en arrondi l'emprise d'une petite trouvaille, sans dallage. */
        private void glade(int r) {
            for (int x = -r; x <= r; x++)
                for (int z = -r; z <= r; z++) clear(x, z, r, r);
        }

        private static BlockState lying(Block block, Direction.Axis axis) {
            return block.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
        }

        // ------------------------------------------------------------ grands monuments

        /** Colisée en ruine : arène de sable, gradins, façade à arcades écroulée d'un côté. */
        private void colosseum() {
            for (int x = -23; x <= 23; x++)
                for (int z = -19; z <= 19; z++) {
                    double d = Math.sqrt(x * x / (23.0 * 23.0) + z * z / (19.0 * 19.0));
                    if (d > 1) continue;
                    for (int y = 0; y < height(kind); y++) set(x, y, z, Blocks.AIR);
                    for (int y = -4; y < -1; y++) set(x, y, z, ShadowBlocks.GLOOM_STONE);
                    if (d < 0.52) {                                            // l'arène
                        set(x, -1, z, noise(x, 0, z, 9) == 0 ? ShadowBlocks.ASH_GRAVEL : ShadowBlocks.SHADOW_SAND);
                        continue;
                    }
                    brick(x, -1, z);
                    boolean gate = Math.abs(x) <= 2 || Math.abs(z) <= 2;      // les quatre entrées
                    double ruin = Math.max(0, 1 - Math.hypot(x - 15, z + 13) / 16);   // la brèche au nord-est
                    if (d < 0.84) {                                            // gradins
                        int tier = 1 + (int) ((d - 0.52) / 0.064);
                        int height = (int) Math.round(tier * (1 - ruin)) - (noise(x, 1, z, 11) == 0 ? 1 : 0);
                        if (!gate) for (int y = 0; y < height; y++) brick(x, y, z);
                    } else if (d > 0.9) {                                      // façade : deux étages d'arcades
                        int height = (int) Math.round(13 * (1 - ruin)) - noise(x, 2, z, 3);
                        boolean bay = Math.floorMod((int) Math.round(Math.atan2(z, x) * 21), 4) >= 2;
                        for (int y = 0; y < height; y++) {
                            boolean opening = bay && (y < 4 || y >= 6 && y < 9) || gate && y < 5;
                            if (!opening) brick(x, y, z);
                        }
                        if (height > 9 && !bay && noise(x, 3, z, 4) == 0) set(x, height, z, ShadowBlocks.SOUL_CRYSTAL);
                        if (!bay && height > 6) set(x, 5, z, ShadowBlocks.RUNE_STONE);       // frise entre les étages
                    }
                    if (ruin > 0.45 && noise(x, 4, z, 7) == 0) set(x, d < 0.84 ? 1 : 0, z, ShadowBlocks.CRACKED_GLOOM_BRICKS);
                }
            box(-1, -1, -1, 1, -1, 1, ShadowBlocks.RUNE_STONE);
            set(0, 0, 0, ShadowBlocks.SOUL_CRYSTAL);
            for (int x : new int[]{-11, 11})                                  // brasiers autour de l'arène
                for (int z : new int[]{-8, 8}) { brick(x, 0, z); set(x, 1, z, ShadowBlocks.SOUL_CRYSTAL); }
            chest(0, 0, -9);
        }

        /** Pyramide noire : grande pyramide à degrés, quatre petites fondues dans ses angles, couloir au sud, chambre. */
        private void pyramid() {
            floor(29, 29);
            steps(0, 0, 21);
            for (int sx : new int[]{-14, 14})                                 // quatre pointes fondues dans les angles
                for (int sz : new int[]{-14, 14}) steps(sx, sz, 12);
            box(-2, 0, 5, 2, 3, 21, Blocks.AIR);                              // couloir
            for (int z = 8; z <= 20; z += 4)
                for (int x : new int[]{-2, 2}) { box(x, 0, z, x, 2, z, ShadowBlocks.RUNE_STONE); set(x, 3, z, ShadowBlocks.SOUL_CRYSTAL); }
            box(-6, 0, -6, 6, 6, 6, Blocks.AIR);                              // chambre
            for (int sx : new int[]{-4, 4})
                for (int sz : new int[]{-4, 4}) {
                    box(sx, 0, sz, sx, 6, sz, ShadowBlocks.GLOOM_BRICKS);
                    set(sx, 3, sz, ShadowBlocks.RUNE_STONE);
                }
            box(-2, 0, -5, 2, 0, -4, ShadowBlocks.RUNE_STONE);
            set(0, 1, -5, ShadowBlocks.SOUL_CRYSTAL);
            set(0, 6, 0, Blocks.SOUL_LANTERN);
            chest(-1, 1, -4);
            chest(1, 1, -4);
            spawner(-5, 0, 0, com.ygocraft.mod.entity.YgoEntities.WRAITH);
            spawner(5, 0, 0, com.ygocraft.mod.entity.YgoEntities.WRAITH);
            for (int sx : new int[]{-5, 5}) pillar(sx, 24, 6, true);          // obélisques de l'entrée
        }

        /** Degrés de pierre noire centrés en ({@code cx}, {@code cz}) : arêtes de cristal, frises de runes. */
        private void steps(int cx, int cz, int radius) {
            for (int step = 0; step <= radius; step++) {
                int r = radius - step;
                for (int x = -r; x <= r; x++)
                    for (int z = -r; z <= r; z++) {
                        boolean skin = Math.abs(x) == r || Math.abs(z) == r;
                        if (skin && step > 3 && noise(cx + x, step, cz + z, 18) == 0) continue;      // blocs tombés
                        BlockState state = (skin && noise(cx + x, step, cz + z, 5) != 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS
                                : ShadowBlocks.GLOOM_BRICKS).defaultBlockState();
                        if (skin && step % 5 == 2 && (x + z & 1) == 0) state = ShadowBlocks.RUNE_STONE.defaultBlockState();
                        set(cx + x, step, cz + z, state);
                    }
                if (step % 4 == 1)
                    for (int sx : new int[]{-r, r}) for (int sz : new int[]{-r, r}) set(cx + sx, step + 1, cz + sz, ShadowBlocks.SOUL_CRYSTAL);
            }
            set(cx, radius + 1, cz, ShadowBlocks.RUNE_STONE);
            set(cx, radius + 2, cz, ShadowBlocks.SOUL_CRYSTAL);
        }

        /**
         * Cathédrale blafarde, d'un seul bloc : de longs murs à arcades vont de tour en tour (les quatre grandes aux
         * angles, les chapelles au milieu des côtés), des ailes couvertes rejoignent la nef centrale sous son grand
         * bulbe, et des arcs-boutants lient les tours d'angle au centre.
         */
        private void cathedral() {
            floor(31, 31);
            for (int x = -28; x <= 28; x++)
                for (int z = -28; z <= 28; z++) {
                    set(x, 0, z, ShadowBlocks.PALE_BRICKS);
                    set(x, 1, z, (x + z & 3) == 0 ? Blocks.POLISHED_BLACKSTONE : ShadowBlocks.PALE_BRICKS);
                }
            for (int x = -5; x <= 5; x++) {                                   // perron
                set(x, 1, 29, Blocks.AIR); set(x, 0, 29, ShadowBlocks.PALE_BRICKS); set(x, 0, 30, ShadowBlocks.PALE_BRICKS);
            }
            // les longs murs, d'une tour à l'autre : les tours, bâties ensuite, s'y fondent
            for (int along = -22; along <= 22; along++) {
                wall(along, -22, along, 0, -1, 16);
                wall(along, 22, along, 0, 1, 16);
                wall(-22, along, along, -1, 0, 16);
                wall(22, along, along, 1, 0, 16);
            }
            // les ailes, de la nef aux chapelles, sous un toit à deux pentes
            for (int along = 8; along <= 18; along++) {
                for (int side : new int[]{-5, 5}) {
                    int out = Integer.signum(side);
                    wall(side, along, along, out, 0, 14);
                    wall(side, -along, along, out, 0, 14);
                    wall(along, side, along, 0, out, 14);
                    wall(-along, side, along, 0, out, 14);
                }
                for (int w = -5; w <= 5; w++) {
                    int y = 14 + 5 - Math.abs(w);
                    Block roof = Math.floorMod(along + Math.abs(w), 4) == 0 ? ShadowBlocks.PALE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS;
                    set(w, y, along, roof); set(w, y, -along, roof); set(along, y, w, roof); set(-along, y, w, roof);
                }
            }
            // arcs-boutants en diagonale
            for (int k = 7; k <= 19; k++) {
                int top = 21 - (k - 7) / 2;
                for (int sx : new int[]{-1, 1})
                    for (int sz : new int[]{-1, 1})
                        for (int w = 0; w <= 1; w++) {
                            int x = sx * (k + w), z = sz * k;
                            box(x, top - 1, z, x, top, z, ShadowBlocks.PALE_BRICKS);
                            set(x, top + 1, z, ShadowBlocks.GLOOM_BRICKS);
                            if (k == 13 && w == 0) box(x, 2, z, x, top, z, ShadowBlocks.PALE_LOG);
                        }
            }
            // tour centrale : nef, tambour, bulbe, flèche
            tower(0, 0, 10, 2, 20);
            tower(0, 0, 7, 22, 9);
            onion(0, 0, 9, 31, 1);
            // chapelles au milieu des quatre murs
            int[][] chapels = {{0, -22}, {0, 22}, {-22, 0}, {22, 0}};
            for (int i = 0; i < 4; i++) {
                int cx = chapels[i][0], cz = chapels[i][1];
                tower(cx, cz, 6, 2, 18);
                tower(cx, cz, 4, 20, 5);
                onion(cx, cz, 6, 25, i < 2 ? 0 : 2);
            }
            // grandes tours d'angle
            for (int sx : new int[]{-22, 22})
                for (int sz : new int[]{-22, 22}) {
                    int height = sz < 0 ? 28 : 23;
                    tower(sx, sz, 5, 2, height);
                    onion(sx, sz, 6, 2 + height, sx < 0 ? 1 : 0);
                }
            box(-3, 2, 9, 3, 9, 29, Blocks.AIR);                              // la porte et l'allée jusqu'à la nef
            box(-3, 2, -19, 3, 9, -9, Blocks.AIR);
            box(9, 2, -3, 19, 9, 3, Blocks.AIR);
            box(-19, 2, -3, -9, 9, 3, Blocks.AIR);
            for (int x : new int[]{-4, 4}) { box(x, 2, 29, x, 11, 29, ShadowBlocks.RUNE_STONE); set(x, 12, 29, ShadowBlocks.SOUL_CRYSTAL); }
            // intérieur : colonnes, lustre, autel
            for (int sx : new int[]{-6, 6})
                for (int sz : new int[]{-6, 6}) { box(sx, 2, sz, sx, 20, sz, ShadowBlocks.PALE_LOG); set(sx, 7, sz, ShadowBlocks.SOUL_CRYSTAL); }
            box(0, 15, 0, 0, 20, 0, Blocks.IRON_CHAIN);
            set(0, 14, 0, ShadowBlocks.SOUL_CRYSTAL);
            for (Direction d : Direction.Plane.HORIZONTAL) set(d.getStepX(), 14, d.getStepZ(), ShadowBlocks.SOUL_CRYSTAL);
            box(-2, 2, -7, 2, 2, -6, ShadowBlocks.RUNE_STONE);
            set(0, 3, -7, ShadowBlocks.SOUL_CRYSTAL);
            chest(-1, 3, -6);
            chest(1, 3, -6);
            spawner(-22, 2, 0, com.ygocraft.mod.entity.YgoEntities.WRAITH);
            spawner(22, 2, 0, com.ygocraft.mod.entity.YgoEntities.WRAITH);
            spawner(0, 2, -14, com.ygocraft.mod.entity.YgoEntities.WRAITH);
            spawner(-14, 2, -14, com.ygocraft.mod.entity.YgoEntities.WRAITH);
            spawner(14, 2, 14, com.ygocraft.mod.entity.YgoEntities.WRAITH);
        }

        /**
         * Une tranche de mur à la position ({@code x}, {@code z}), {@code along} le long du mur, ({@code ox}, {@code oz})
         * vers l'extérieur : soubassement sombre, arcades aveugles, fenêtres, frise, corniche en saillie et créneaux.
         */
        private void wall(int x, int z, int along, int ox, int oz, int height) {
            int k = Math.floorMod(along, 6);                                  // 0 = contrefort, 3 = axe de l'arcade
            for (int y = 0; y < height; y++) {
                boolean arch = y >= 2 && y < height - 3 && k >= 1 && k <= 5 && !(y == height - 4 && (k == 1 || k == 5));
                Block block = y < 2 ? (noise(x, y, z, 3) == 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS : ShadowBlocks.GLOOM_BRICKS)
                        : y == height - 2 ? ((along & 1) == 0 ? ShadowBlocks.RUNE_STONE : ShadowBlocks.GLOOM_BRICKS)
                        : noise(x, y, z, 9) == 0 ? Blocks.CALCITE : ShadowBlocks.PALE_BRICKS;
                if (!arch) set(x, y, z, block);
                else {                                                        // niche : le fond est en retrait
                    set(x, y, z, Blocks.AIR);
                    set(x - ox, y, z - oz, k == 3 && y >= 3 && y <= height - 5 ? Blocks.IRON_BARS : Blocks.POLISHED_BLACKSTONE_BRICKS);
                }
            }
            set(x + ox, height - 1, z + oz, ShadowBlocks.GLOOM_BRICKS);      // corniche
            if (k == 0) {
                for (int y = 0; y < height - 2; y++) set(x + ox, y, z + oz, ShadowBlocks.PALE_LOG);
                set(x + ox, 0, z + oz, ShadowBlocks.GLOOM_BRICKS);
                set(x, height + 1, z, ShadowBlocks.PALE_BRICKS);
                if (Math.floorMod(along, 12) == 0) set(x, height + 2, z, ShadowBlocks.SOUL_CRYSTAL);
            }
            if ((along & 1) == 0) set(x, height, z, ShadowBlocks.PALE_BRICKS);        // créneaux
        }

        /** Tour octogonale creuse : hautes fenêtres en arc, contreforts aux angles, corniche. */
        private void tower(int cx, int cz, int r, int y0, int height) {
            for (int x = -r - 1; x <= r + 1; x++)
                for (int z = -r - 1; z <= r + 1; z++) {
                    int ax = Math.abs(x), az = Math.abs(z), edge = Math.max(Math.max(ax, az), (int) Math.ceil((ax + az) / 1.42));
                    if (edge > r + 1) continue;
                    for (int y = y0; y < y0 + height; y++) {
                        boolean cornice = y == y0 + height - 1;
                        if (edge == r + 1) {
                            if (cornice) set(cx + x, y, cz + z, ShadowBlocks.GLOOM_BRICKS);
                            else if ((ax == az || ax == 0 && az == 0) && y < y0 + height - 3) set(cx + x, y, cz + z, ShadowBlocks.PALE_BRICKS);
                            continue;
                        }
                        if (edge < r) { set(cx + x, y, cz + z, Blocks.AIR); continue; }
                        int across = Math.min(ax, az), level = (y - y0) % 8;
                        boolean window = height > 5 && !cornice && across <= 1 && level >= 2 && level <= 6 && !(level == 6 && across == 1);
                        boolean frame = height > 5 && !cornice && across <= 2 && level == 7;
                        set(cx + x, y, cz + z, window ? (y0 > 2 || level > 3 ? Blocks.IRON_BARS : Blocks.AIR)
                                : frame ? ShadowBlocks.RUNE_STONE : cornice ? ShadowBlocks.GLOOM_BRICKS : ShadowBlocks.PALE_BRICKS);
                    }
                    if (edge < r) set(cx + x, y0 + height - 1, cz + z, ShadowBlocks.GLOOM_BRICKS);    // plafond
                }
        }

        /** Bulbe à l'orientale posé en {@code y0}, puis sa flèche. Motif : 0 côtes, 1 spirale, 2 bandes. */
        private void onion(int cx, int cz, int r, int y0, int pattern) {
            double[] profile = {0.72, 0.92, 1.05, 1.1, 1.05, 0.93, 0.77, 0.6, 0.45, 0.32, 0.22, 0.13};
            int height = Math.max(6, (int) Math.round(r * 1.7));
            for (int h = 0; h < height; h++) {
                double at = (double) h * (profile.length - 1) / (height - 1);
                int i = Math.min((int) at, profile.length - 2);
                double radius = r * (profile[i] + (profile[i + 1] - profile[i]) * (at - i));
                for (int x = -r - 1; x <= r + 1; x++)
                    for (int z = -r - 1; z <= r + 1; z++) {
                        double d = Math.hypot(x, z);
                        if (d > radius + 0.3 || d < radius - 1.4) continue;
                        double turn = (Math.atan2(z, x) / (2 * Math.PI) + 1) * 8;
                        boolean dark = switch (pattern) {
                            case 0 -> Math.floorMod((int) Math.floor(turn * 2), 2) == 0;
                            case 1 -> Math.floorMod((int) Math.floor(turn + h * 0.6), 2) == 0;
                            default -> h % 4 >= 2;
                        };
                        set(cx + x, y0 + h, cz + z, dark ? Blocks.POLISHED_BLACKSTONE_BRICKS : ShadowBlocks.PALE_BRICKS);
                    }
            }
            int top = y0 + height, spire = r / 2 + 1;
            box(cx, top - 1, cz, cx, top + spire, cz, ShadowBlocks.PALE_LOG);
            set(cx, top + spire + 1, cz, ShadowBlocks.SOUL_CRYSTAL);
        }

        // ------------------------------------------------------------ petites trouvailles

        /** Puits : la margelle, un fond d'eau noire, une potence cassée. */
        private void well() {
            glade(4);
            for (int x = -2; x <= 2; x++)
                for (int z = -2; z <= 2; z++) {
                    brick(x, -2, z);
                    if (Math.abs(x) == 2 || Math.abs(z) == 2) {
                        brick(x, -1, z);
                        if (noise(x, 0, z, 6) != 0) brick(x, 0, z);
                    } else set(x, -1, z, ShadowFluids.BLACK_WATER.block);
                }
            box(-2, 0, 0, -2, 3, 0, ShadowBlocks.DEAD_LOG);
            for (int x = -1; x <= 0; x++) set(x, 3, 0, lying(ShadowBlocks.DEAD_BRANCH, Direction.Axis.X));
            set(0, 2, 0, Blocks.IRON_CHAIN);
            smallChest(3, 0, 1);
        }

        /** Épée géante plantée de biais dans le sol, vestige d'un duel oublié. */
        private void sword() {
            glade(5);
            for (int y = -2; y <= 9; y++) {
                set(y / 4, y, 0, Blocks.POLISHED_DEEPSLATE);
                set(y / 4 + 1, y, 0, ShadowBlocks.GLOOM_BRICKS);
            }
            box(0, 10, 0, 5, 10, 0, Blocks.POLISHED_BLACKSTONE);             // la garde
            box(2, 11, 0, 3, 13, 0, ShadowBlocks.DEAD_LOG);                   // la poignée
            set(2, 14, 0, ShadowBlocks.SOUL_CRYSTAL);
            smallChest(-2, 0, 0);
            for (int i = 0; i < 10; i++) set(noise(i, 0, 0, 7) - 3, 0, 1 + noise(i, 1, 0, 4), ShadowBlocks.BONE_LITTER);
        }

        /** Campement abandonné : foyer froid, bancs, charrette renversée, coffre. */
        private void camp() {
            glade(5);
            for (Direction d : Direction.Plane.HORIZONTAL) set(d.getStepX(), 0, d.getStepZ(), ShadowBlocks.GLOOM_STONE);
            set(0, -1, 0, ShadowBlocks.ASH_BLOCK);
            for (int i = -1; i <= 1; i++) {
                set(i, 0, 3, lying(ShadowBlocks.DEAD_LOG, Direction.Axis.X));
                set(-3, 0, i, lying(ShadowBlocks.DEAD_LOG, Direction.Axis.Z));
            }
            box(2, 1, -3, 4, 1, -2, ShadowBlocks.DEAD_PLANKS);                // charrette
            set(2, 0, -3, ShadowBlocks.DEAD_LOG);
            set(4, 0, -2, ShadowBlocks.DEAD_PLANKS);
            set(4, 2, -3, ShadowBlocks.DEAD_BRANCH);
            chest(3, 0, -2);
        }

        /** Épave échouée dans les sables : coque éventrée, membrures, mât. */
        private void wreck() {
            glade(9);
            for (int z = -8; z <= 8; z++) {
                int w = z > 5 ? 8 - z : z < -5 ? 8 + z : 3;
                set(0, -1, z, lying(ShadowBlocks.DEAD_LOG, Direction.Axis.Z));
                for (int x = 1 - w; x < w; x++) set(x, 0, z, ShadowBlocks.DEAD_PLANKS);
                for (int side : new int[]{-w, w}) {
                    for (int y = 1; y <= 3; y++)
                        if (noise(side, y, z, 5) != 0 && !(side > 0 && z > 0 && y > 1)) set(side, y, z, ShadowBlocks.DEAD_PLANKS);
                    if (Math.floorMod(z, 3) == 0) box(side, 1, z, side, 4, z, ShadowBlocks.DEAD_LOG);
                }
            }
            box(0, 1, 1, 0, 9, 1, ShadowBlocks.DEAD_LOG);
            for (int x = -3; x <= 3; x++) if (x != 0) set(x, 7, 1, lying(ShadowBlocks.DEAD_BRANCH, Direction.Axis.X));
            chest(0, 1, -5);
        }

        /** Main de pierre géante qui sort du sable. */
        private void hand() {
            glade(7);
            box(-3, -2, -1, 2, 3, 1, ShadowBlocks.GLOOM_STONE);              // poignet et paume
            int[] heights = {6, 8, 9, 7};
            for (int f = 0; f < 4; f++) {
                int x = -3 + f * 2 - (f == 3 ? 1 : 0);
                box(x, 4, 0, x, heights[f], 0, ShadowBlocks.GLOOM_STONE);
                set(x, heights[f], 1, ShadowBlocks.GLOOM_STONE);             // doigts repliés
            }
            for (int i = 0; i < 4; i++) box(3 + i / 2, 1 + i, 0, 3 + i / 2, 2 + i, 0, ShadowBlocks.GLOOM_STONE);   // pouce
            set(0, 4, 0, ShadowBlocks.SOUL_CRYSTAL);
            smallChest(-5, 0, 2);
        }

        /** Cercle rituel : huit pierres levées autour d'un autel de cristal. */
        private void circle() {
            glade(9);
            for (int x = -7; x <= 7; x++)
                for (int z = -7; z <= 7; z++) {
                    double d = Math.hypot(x, z);
                    if (d < 7.4 && d > 6.4) set(x, -1, z, ShadowBlocks.CRACKED_GLOOM_BRICKS);
                    if (d < 2.3) set(x, -1, z, ShadowBlocks.RUNE_STONE);
                }
            for (int[] p : new int[][]{{7, 0}, {-7, 0}, {0, 7}, {0, -7}, {5, 5}, {-5, 5}, {5, -5}, {-5, -5}}) {
                int height = 2 + noise(p[0], 0, p[1], 4);
                box(p[0], 0, p[1], p[0], height, p[1], ShadowBlocks.GLOOM_STONE);
                if (height > 3) set(p[0], height + 1, p[1], ShadowBlocks.RUNE_STONE);
            }
            set(0, 0, 0, ShadowBlocks.GLOOM_BRICKS);
            set(0, 1, 0, ShadowBlocks.SOUL_CRYSTAL);
            smallChest(0, 0, -2);
        }

        /** Potence de bois mort et sa cage de fer (vide, un crâne au fond). */
        private void cage() {
            glade(5);
            box(-3, -1, 0, -3, 9, 0, ShadowBlocks.DEAD_LOG);
            for (int x = -2; x <= 1; x++) set(x, 9, 0, lying(ShadowBlocks.DEAD_LOG, Direction.Axis.X));
            box(1, 7, 0, 1, 8, 0, Blocks.IRON_CHAIN);
            box(0, 6, -1, 2, 6, 1, ShadowBlocks.DEAD_PLANKS);
            box(0, 2, -1, 2, 2, 1, ShadowBlocks.DEAD_PLANKS);
            for (int x = 0; x <= 2; x++)
                for (int z = -1; z <= 1; z++)
                    if (x != 1 || z != 0) box(x, 3, z, x, 5, z, Blocks.IRON_BARS);
            set(1, 3, 0, ShadowBlocks.ANCIENT_SKULL);
            smallChest(-2, 0, 1);
            for (int i = 0; i < 8; i++) set(noise(i, 0, 0, 5) - 1, 0, noise(i, 1, 0, 5) - 2, ShadowBlocks.BONE_LITTER);
        }

        /** Crâne géant à demi enterré : on entre par la gueule. */
        private void skull() {
            glade(9);
            for (int x = -5; x <= 5; x++)
                for (int y = -1; y <= 8; y++)
                    for (int z = -6; z <= 6; z++) {
                        double d = x * x / 27.0 + (y - 2) * (y - 2) / 30.0 + z * z / 34.0;
                        if (d <= 1 && d > 0.6) set(x, y, z, ShadowBlocks.ANCIENT_BONE);
                    }
            for (int side : new int[]{-3, 2}) box(side, 3, 3, side + 1, 4, 6, Blocks.AIR);     // orbites
            box(-1, 0, 3, 1, 1, 6, Blocks.AIR);                                                 // la gueule
            for (int x = -3; x <= 3; x += 2) box(x, 0, 6, x, 0, 7, ShadowBlocks.ANCIENT_BONE);  // dents
            set(0, 0, -2, ShadowBlocks.SOUL_CRYSTAL);
            chest(0, 0, -3);
        }

        /** Autel d'ossements : allée de côtes, dalle et crânes. */
        private void boneAltar() {
            glade(9);
            for (int z = -5; z <= 7; z += 4)
                for (int side : new int[]{-4, 4}) {
                    box(side, 0, z, side, 4, z, ShadowBlocks.ANCIENT_BONE);
                    for (int k = 1; k <= 2; k++)
                        set(side - Integer.signum(side) * k, 4 + k, z, lying(ShadowBlocks.ANCIENT_BONE, Direction.Axis.X));
                }
            box(-2, -1, -7, 2, -1, -4, ShadowBlocks.GLOOM_BRICKS);
            box(-1, 0, -6, 1, 0, -6, ShadowBlocks.ANCIENT_BONE);
            for (int x = -1; x <= 1; x++) set(x, 1, -6, ShadowBlocks.ANCIENT_SKULL);
            for (int i = 0; i < 26; i++) set(noise(i, 0, 0, 7) - 3, 0, noise(i, 1, 0, 11) - 3,
                    noise(i, 2, 0, 3) == 0 ? ShadowBlocks.ANCIENT_SKULL : ShadowBlocks.BONE_LITTER);
            chest(0, 0, -4);
        }

        /** Tête de colosse tombée, à demi ensevelie, près de son piédestal brisé. */
        private void colossusHead() {
            glade(9);
            box(-6, -2, -2, 0, 5, 4, ShadowBlocks.GLOOM_STONE);
            box(-7, 6, -3, 1, 7, 5, ShadowBlocks.GLOOM_BRICKS);               // coiffe
            for (int x : new int[]{-5, -2}) box(x, 3, 4, x + 1, 3, 4, Blocks.AIR);
            box(-5, 3, 3, -4, 3, 3, ShadowBlocks.SOUL_CRYSTAL);               // un seul œil luit encore
            box(-4, 1, 5, -3, 3, 5, ShadowBlocks.GLOOM_STONE);                // nez
            box(-5, 0, 4, -2, 0, 4, ShadowBlocks.CRACKED_GLOOM_BRICKS);       // bouche
            box(4, 0, -6, 7, 1, -3, ShadowBlocks.GLOOM_BRICKS);               // piédestal
            box(5, 2, -5, 5, 4, -5, ShadowBlocks.GLOOM_STONE);
            smallChest(3, 0, 2);
        }

        /** Spirale d'aiguilles blanches qui montent autour d'un cœur de cristal. */
        private void spiral() {
            glade(9);
            for (int i = 0; i < 14; i++) {
                double a = i * 0.75, r = 8.5 - i * 0.45;
                int x = (int) Math.round(Math.cos(a) * r), z = (int) Math.round(Math.sin(a) * r);
                box(x, 0, z, x, 1 + i / 2, z, ShadowBlocks.PALE_LOG);
                set(x, -1, z, ShadowBlocks.PALE_BRICKS);
            }
            box(-1, -1, -1, 1, -1, 1, ShadowBlocks.PALE_BRICKS);
            box(0, 0, 0, 0, 2, 0, ShadowBlocks.SOUL_CRYSTAL);
            smallChest(1, 0, 0);
        }
    }
}
