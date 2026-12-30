package com.ygocraft.mod.shadow;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.ygocraft.mod.block.ShadowBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/** Éléments naturels du Royaume des ombres ({@code worldgen/feature/shadow_*.json}, champ {@code kind}). */
public record ShadowFeature(String kind) implements Feature {
    public static final MapCodec<ShadowFeature> CODEC = Codec.STRING.fieldOf("kind").xmap(ShadowFeature::new, ShadowFeature::kind);

    @Override public MapCodec<ShadowFeature> codec() { return CODEC; }

    /** {@code pos} = première case libre au-dessus du sol. */
    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource r, BlockPos pos) {
        if (kind.equals("blood_water")) return bloodWater(level, pos);
        if (nearBuilding(level, pos)) return false;
        BlockState ground = level.getBlockState(pos.below());
        if (!ground.isFaceSturdy(level, pos.below(), Direction.UP)) return false;
        switch (kind) {
            case "dead_tree" -> deadTree(level, r, pos);
            case "great_tree" -> greatTree(level, r, pos);
            case "pale_tree" -> paleTree(level, r, pos);
            case "rock" -> rock(level, r, pos);
            case "spire" -> spire(level, r, pos);
            case "ribcage" -> ribcage(level, r, pos);
            case "bone_spikes" -> boneSpikes(level, r, pos);
            case "skull_pile" -> skullPile(level, r, pos);
            case "soul_crystals" -> crystals(level, r, pos);
            case "tufts" -> tufts(level, r, pos);
            default -> { return false; }
        }
        return true;
    }

    /** Distance laissée libre autour des constructions (les plus longues branches font 7 blocs). */
    private static final int BUILDING_MARGIN = 8;

    /** Aucune décoration dans une construction du royaume ni à son bord (elle serait coupée ou l'encombrerait). */
    private static boolean nearBuilding(WorldGenLevel level, BlockPos pos) {
        if (!(level instanceof net.minecraft.server.level.WorldGenRegion region)) return false;
        var structures = region.getLevel().structureManager().forWorldGenRegion(region);
        for (int dx : new int[]{-BUILDING_MARGIN, BUILDING_MARGIN})
            for (int dz : new int[]{-BUILDING_MARGIN, BUILDING_MARGIN}) {
                for (var start : structures.startsForStructure((pos.getX() + dx) >> 4, (pos.getZ() + dz) >> 4,
                        s -> s instanceof ShadowRuin))
                    for (var piece : start.getPieces()) {
                        var b = piece.getBoundingBox();
                        if (pos.getX() >= b.minX() - BUILDING_MARGIN && pos.getX() <= b.maxX() + BUILDING_MARGIN
                                && pos.getZ() >= b.minZ() - BUILDING_MARGIN && pos.getZ() <= b.maxZ() + BUILDING_MARGIN) return true;
                    }
            }
        return false;
    }

    /** Ne remplace que l'air et les petites plantes. */
    private void put(WorldGenLevel level, BlockPos pos, BlockState state) {
        if (level.getBlockState(pos).canBeReplaced()) setBlock(level, pos, state);
    }

    private static BlockState along(net.minecraft.world.level.block.Block block, Direction.Axis axis) {
        return block.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    /** Tronc tordu et 2 à 4 branches qui montent en biais. */
    private void deadTree(WorldGenLevel level, RandomSource r, BlockPos pos) {
        int height = 4 + r.nextInt(5);
        BlockPos.MutableBlockPos p = pos.mutable();
        BlockState log = along(ShadowBlocks.DEAD_LOG, Direction.Axis.Y);
        put(level, pos.below(), log);
        for (int y = 0; y < height; y++) {
            put(level, p, log);
            if (y == height / 2 && r.nextBoolean()) {                  // le tronc dévie d'un bloc
                p.move(Direction.Plane.HORIZONTAL.getRandomDirection(r));
                put(level, p, log);
            }
            p.move(Direction.UP);
        }
        put(level, p, ShadowBlocks.DEAD_BRANCH.defaultBlockState());
        boolean leafy = r.nextInt(5) == 0;                              // la plupart sont nus : un monde mort
        if (leafy) leaves(level, r, p.immutable(), 2);
        int branches = 2 + r.nextInt(3);
        Direction dir = Direction.Plane.HORIZONTAL.getRandomDirection(r);
        for (int b = 0; b < branches; b++, dir = dir.getClockWise()) {
            BlockPos.MutableBlockPos q = p.mutable().move(Direction.DOWN, 1 + r.nextInt(Math.max(1, height - 2)));
            int length = 1 + r.nextInt(3);
            for (int i = 0; i < length; i++) {
                q.move(dir);
                put(level, q, along(ShadowBlocks.DEAD_BRANCH, dir.getAxis()));
                if (i > 0) { q.move(Direction.UP); put(level, q, ShadowBlocks.DEAD_BRANCH.defaultBlockState()); }
            }
            put(level, q.above(), ShadowBlocks.DEAD_BRANCH.defaultBlockState());
            if (leafy && r.nextBoolean()) leaves(level, r, q.above(), 1);
        }
    }

    /** Géant mort : tronc de 2×2, racines et longues branches nues qui montent. */
    private void greatTree(WorldGenLevel level, RandomSource r, BlockPos pos) {
        int height = 10 + r.nextInt(7);
        BlockState log = along(ShadowBlocks.DEAD_LOG, Direction.Axis.Y);
        for (int x = 0; x <= 1; x++)
            for (int z = 0; z <= 1; z++)
                for (int y = -2; y < height - r.nextInt(3); y++) put(level, pos.offset(x, y, z), log);
        for (Direction d : Direction.Plane.HORIZONTAL) {                // racines
            BlockPos root = surface(level, pos.relative(d, d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 2 : 1));
            put(level, root, along(ShadowBlocks.DEAD_LOG, d.getAxis()));
            if (r.nextBoolean()) limb(level, r, pos.above(height / 2 + r.nextInt(height / 2)).relative(d), d, 2 + r.nextInt(4), log);
        }
        for (int i = 0; i < 3; i++)
            limb(level, r, pos.above(height - 2), Direction.Plane.HORIZONTAL.getRandomDirection(r), 2 + r.nextInt(3), log);
    }

    /** Arbre blafard (désert pâle) : fût fin et haut qui fourche en pointes, sans une feuille. */
    private void paleTree(WorldGenLevel level, RandomSource r, BlockPos pos) {
        int height = 7 + r.nextInt(8);
        BlockState log = along(ShadowBlocks.PALE_LOG, Direction.Axis.Y);
        for (int y = -1; y < height; y++) put(level, pos.above(y), log);
        Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(r);
        for (int i = 0; i < 4; i++, d = d.getClockWise())
            if (r.nextInt(4) != 0) limb(level, r, pos.above(height / 3 + r.nextInt(height * 2 / 3)).relative(d), d, 1 + r.nextInt(3), log);
    }

    /** Branche épaisse : un pas de côté, un pas vers le haut. */
    private void limb(WorldGenLevel level, RandomSource r, BlockPos from, Direction dir, int length, BlockState log) {
        BlockPos.MutableBlockPos p = from.mutable();
        for (int i = 0; i < length; i++) {
            put(level, p, log.setValue(RotatedPillarBlock.AXIS, dir.getAxis()));
            p.move(dir);
            put(level, p, log.setValue(RotatedPillarBlock.AXIS, dir.getAxis()));
            p.move(Direction.UP);
            put(level, p, log);
        }
        for (int y = 1; y <= 1 + r.nextInt(3); y++) put(level, p.above(y), log);
    }

    /** Touffe de feuilles de cendre, clairsemée. */
    private void leaves(WorldGenLevel level, RandomSource r, BlockPos c, int radius) {
        for (int x = -radius; x <= radius; x++)
            for (int y = 0; y <= radius; y++)
                for (int z = -radius; z <= radius; z++)
                    if (Math.abs(x) + y + Math.abs(z) <= radius + 1 && r.nextInt(4) != 0)
                        put(level, c.offset(x, y, z), ShadowBlocks.DEAD_LEAVES.defaultBlockState());
    }

    /** Rocher de pierre d'ombre : boule écrasée irrégulière, un peu enterrée. */
    private void rock(WorldGenLevel level, RandomSource r, BlockPos pos) {
        int rx = 1 + r.nextInt(3), ry = 1 + r.nextInt(2), rz = 1 + r.nextInt(3);
        for (int x = -rx; x <= rx; x++)
            for (int y = -1; y <= ry; y++)
                for (int z = -rz; z <= rz; z++) {
                    double d = (double) x * x / (rx * rx + 0.5) + (double) y * y / (ry * ry + 0.5) + (double) z * z / (rz * rz + 0.5);
                    if (d + r.nextDouble() * 0.45 <= 1.1) setBlock(level, pos.offset(x, y, z), ShadowBlocks.GLOOM_STONE.defaultBlockState());
                }
    }

    /** Aiguille de pierre : base large, pointe d'un bloc, parfois penchée. */
    private void spire(WorldGenLevel level, RandomSource r, BlockPos pos) {
        int height = 5 + r.nextInt(8);
        Direction lean = Direction.Plane.HORIZONTAL.getRandomDirection(r);
        for (int y = -2; y < height; y++) {
            int radius = y < height / 4 ? 2 : y < height * 3 / 5 ? 1 : 0;
            BlockPos c = pos.above(y).relative(lean, Math.max(0, y) / 6);
            for (int x = -radius; x <= radius; x++)
                for (int z = -radius; z <= radius; z++)
                    if (Math.abs(x) + Math.abs(z) <= radius + (radius > 1 ? 1 : 0))
                        setBlock(level, c.offset(x, 0, z), ShadowBlocks.GLOOM_STONE.defaultBlockState());
        }
    }

    /** Cage thoracique d'une bête géante : colonne vertébrale au sol, côtes en arceaux, crâne au bout. */
    private void ribcage(WorldGenLevel level, RandomSource r, BlockPos pos) {
        Direction dir = Direction.Plane.HORIZONTAL.getRandomDirection(r), side = dir.getClockWise();
        int ribs = 3 + r.nextInt(3), half = 3;
        for (int i = 0; i < ribs * 2; i++) put(level, pos.relative(dir, i), along(ShadowBlocks.ANCIENT_BONE, dir.getAxis()));
        for (int n = 0; n < ribs; n++) {
            int height = 3 + (n > 0 && n < ribs - 1 ? 2 : 0);
            for (int s : new int[]{-1, 1}) {
                BlockPos foot = pos.relative(dir, n * 2).relative(side, s * half);
                for (int y = -1; y < height; y++) put(level, foot.above(y), along(ShadowBlocks.ANCIENT_BONE, Direction.Axis.Y));
                // la côte se referme vers le haut ; certaines sont brisées
                if (r.nextInt(4) != 0)
                    for (int k = 1; k < half; k++)
                        put(level, foot.above(height).relative(side, -s * (k - 1)), along(ShadowBlocks.ANCIENT_BONE, side.getAxis()));
            }
        }
        BlockPos head = pos.relative(dir, ribs * 2 + 1);
        for (int x = -1; x <= 1; x++)
            for (int y = 0; y <= 1; y++) put(level, head.relative(side, x).above(y), ShadowBlocks.ANCIENT_BONE.defaultBlockState());
        put(level, head.above(2), ShadowBlocks.ANCIENT_SKULL.defaultBlockState());
    }

    /** Os qui sortent du sol, en biais. */
    private void boneSpikes(WorldGenLevel level, RandomSource r, BlockPos pos) {
        int count = 2 + r.nextInt(4);
        for (int i = 0; i < count; i++) {
            BlockPos base = surface(level, pos.offset(r.nextInt(7) - 3, 0, r.nextInt(7) - 3));
            Direction lean = Direction.Plane.HORIZONTAL.getRandomDirection(r);
            int height = 1 + r.nextInt(4);
            for (int y = -1; y < height; y++) put(level, base.above(y), along(ShadowBlocks.ANCIENT_BONE, Direction.Axis.Y));
            if (height > 2) put(level, base.above(height - 1).relative(lean), along(ShadowBlocks.ANCIENT_BONE, lean.getAxis()));
        }
    }

    private void skullPile(WorldGenLevel level, RandomSource r, BlockPos pos) {
        for (int i = 0; i < 6 + r.nextInt(6); i++) {
            BlockPos p = surface(level, pos.offset(r.nextInt(5) - 2, 0, r.nextInt(5) - 2));
            put(level, p, (r.nextInt(3) == 0 ? ShadowBlocks.BONE_LITTER : ShadowBlocks.ANCIENT_SKULL).defaultBlockState());
        }
    }

    /** Cristaux d'âme : les points de lumière du royaume. */
    private void crystals(WorldGenLevel level, RandomSource r, BlockPos pos) {
        put(level, pos.below(), ShadowBlocks.GLOOM_STONE.defaultBlockState());
        for (int y = 0; y < 2 + r.nextInt(3); y++) put(level, pos.above(y), ShadowBlocks.SOUL_CRYSTAL.defaultBlockState());
        for (Direction d : Direction.Plane.HORIZONTAL)
            if (r.nextBoolean()) {
                BlockPos p = surface(level, pos.relative(d));
                put(level, p, (r.nextBoolean() ? ShadowBlocks.SOUL_CRYSTAL : ShadowBlocks.GLOOM_STONE).defaultBlockState());
            }
    }

    private void tufts(WorldGenLevel level, RandomSource r, BlockPos pos) {
        for (int i = 0; i < 14; i++) {
            BlockPos p = surface(level, pos.offset(r.nextInt(13) - 6, 0, r.nextInt(13) - 6));
            BlockState state = (r.nextInt(4) == 0 ? ShadowBlocks.BONE_LITTER : ShadowBlocks.ASH_TUFT).defaultBlockState();
            if (level.getBlockState(p).isAir() && state.canSurvive(level, p)) setBlock(level, p, state);
        }
    }

    /** Rivières et lacs de l'ossuaire : l'eau noire de ce tronçon y devient du sang. */
    private boolean bloodWater(WorldGenLevel level, BlockPos chunk) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean changed = false;
        for (int x = chunk.getX(); x < chunk.getX() + 16; x++)
            for (int z = chunk.getZ(); z < chunk.getZ() + 16; z++) {
                if (!level.getBiome(p.set(x, WATER_Y, z)).unwrapKey().map(k -> k.identifier().getPath().equals("ossuary"))
                        .orElse(false)) continue;
                for (int y = WATER_Y; level.getBlockState(p.set(x, y, z)).is(ShadowFluids.BLACK_WATER.block); y--) {
                    level.setBlock(p, ShadowFluids.BLOOD.block.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
                    changed = true;
                }
            }
        return changed;
    }

    /** Dernière case d'eau des rivières et des lacs ({@code sea_level - 1} de noise_settings). */
    static final int WATER_Y = 62;

    /** Première case libre au-dessus du sol dans cette colonne (à quelques blocs près). */
    private static BlockPos surface(WorldGenLevel level, BlockPos pos) {
        BlockPos p = pos.above(3);
        for (int i = 0; i < 7 && level.getBlockState(p.below()).canBeReplaced(); i++) p = p.below();
        return p;
    }
}
