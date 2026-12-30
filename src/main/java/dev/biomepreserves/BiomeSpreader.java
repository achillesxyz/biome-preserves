package dev.biomepreserves;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.synth.PerlinSimplexNoise;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayList;
import java.util.List;

/** Changes the land around a jar, one ring at a time. */
public final class BiomeSpreader {
    private static final int CAVE_REACH = 16;
    private static final int UNDER_LAYERS = 3;
    private static final int MAX_CANOPY = 40;

    /** Decides where patches go. Fixed, so that patches line up between neighbouring jars. */
    private static final PerlinSimplexNoise PATCH_NOISE =
            new PerlinSimplexNoise(new WorldgenRandom(new LegacyRandomSource(7345L)), List.of(0));
    private static final double PATCH_SCALE = 0.14;
    private static final double PATCH_THRESHOLD = 0.3;

    private BiomeSpreader() {}

    public static Holder<Biome> storedBiome(ServerLevel level, BlockPos pos) {
        return level.getNoiseBiome(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(pos.getY()), QuartPos.fromBlock(pos.getZ()));
    }

    public static boolean isLoaded(ServerLevel level, BlockPos center, int radius) {
        return level.hasChunksAt(center.getX() - radius - 1, center.getZ() - radius - 1,
                center.getX() + radius + 1, center.getZ() + radius + 1);
    }

    public static void spreadRing(ServerLevel level, BlockPos center, Holder<Biome> biome, ResourceKey<Biome> replaced, int ring) {
        boolean fromCave = level.registryAccess().registryOrThrow(Registries.BIOME)
                .getHolder(replaced).map(h -> h.is(Tags.Biomes.IS_CAVE)).orElse(false);
        boolean cave = fromCave || biome.is(Tags.Biomes.IS_CAVE);
        int minY = center.getY() - (cave ? CAVE_REACH : JarConfig.BLOCKS_BELOW.get());
        int maxY = center.getY() + (cave ? CAVE_REACH : JarConfig.BLOCKS_ABOVE.get());

        changeBiome(level, center, biome, ring, minY, maxY, cave);
        if (!cave && JarConfig.CHANGE_GROUND.get()) {
            changeGround(level, center, biome, ring, minY, maxY);
        }
    }

    private static void changeBiome(ServerLevel level, BlockPos center, Holder<Biome> biome, int radius, int minY, int maxY, boolean replaceCaves) {
        List<ChunkAccess> changed = new ArrayList<>();
        for (int cx = SectionPos.blockToSectionCoord(center.getX() - radius); cx <= SectionPos.blockToSectionCoord(center.getX() + radius); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(center.getZ() - radius); cz <= SectionPos.blockToSectionCoord(center.getZ() + radius); cz++) {
                LevelChunk chunk = level.getChunk(cx, cz);
                boolean[] dirty = {false};
                chunk.fillBiomesFromNoise((qx, qy, qz, sampler) -> {
                    Holder<Biome> current = chunk.getNoiseBiome(qx, qy, qz);
                    if (qy < QuartPos.fromBlock(minY) || qy > QuartPos.fromBlock(maxY) || !cellInside(center, qx, qz, radius)
                            || current.is(biome) || current.is(BiomePreserves.PROTECTED)
                            || !replaceCaves && current.is(Tags.Biomes.IS_CAVE)) {
                        return current;
                    }
                    dirty[0] = true;
                    return biome;
                }, level.getChunkSource().randomState().sampler());
                if (dirty[0]) {
                    chunk.setUnsaved(true);
                    changed.add(chunk);
                }
            }
        }
        if (!changed.isEmpty()) {
            level.getChunkSource().chunkMap.resendBiomesForChunks(changed);
        }
    }

    /** The jar's own cell always counts, so that the jar never sits outside its biome. */
    private static boolean cellInside(BlockPos center, int qx, int qz, int radius) {
        if (qx == QuartPos.fromBlock(center.getX()) && qz == QuartPos.fromBlock(center.getZ())) {
            return true;
        }
        int dx = QuartPos.toBlock(qx) + 2 - center.getX();
        int dz = QuartPos.toBlock(qz) + 2 - center.getZ();
        return dx * dx + dz * dz <= radius * radius;
    }

    private static void changeGround(ServerLevel level, BlockPos center, Holder<Biome> biome, int ring, int minY, int maxY) {
        BiomeSurface surface = biome.getData(BiomePreserves.SURFACES);
        for (int dx = -ring; dx <= ring; dx++) {
            for (int dz = -ring; dz <= ring; dz++) {
                int distance = dx * dx + dz * dz;
                if (distance > ring * ring || ring > 0 && distance <= (ring - 1) * (ring - 1)) {
                    continue;
                }
                BlockPos ground = findGround(level, center, center.getX() + dx, center.getZ() + dz, minY, maxY);
                if (ground != null) {
                    if (surface != null) {
                        replaceGround(level, ground, surface);
                    }
                    BlockPos above = ground.above();
                    updateSnow(level, above, biome.value());
                    if (surface != null && level.random.nextFloat() < JarConfig.PLANT_CHANCE.get()) {
                        growPlant(level, above, surface, level.random);
                    }
                }
            }
        }
    }

    /** Finds natural ground in a column, looking through plants and trees but not through anything built. */
    private static BlockPos findGround(ServerLevel level, BlockPos center, int x, int z, int minY, int maxY) {
        boolean roofed = level.dimensionType().hasCeiling();
        int y = roofed ? center.getY() + 8
                : Math.min(maxY, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y, z);
        for (int i = 0; i < MAX_CANOPY && pos.getY() >= Math.max(minY, level.getMinBuildHeight()); i++) {
            BlockState state = level.getBlockState(pos);
            if (state.is(BiomePreserves.CONVERTIBLE)) {
                BlockState above = level.getBlockState(pos.above());
                // In a roofed dimension the scan may start inside solid rock.
                return above.isCollisionShapeFullBlock(level, pos.above()) && !above.is(BlockTags.LOGS) ? null : pos.immutable();
            }
            boolean plant = state.getFluidState().isEmpty() && (state.isAir() || state.canBeReplaced()
                    || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || state.is(Blocks.SNOW)
                    || state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS) || state.is(Blocks.CACTUS)
                    || state.getBlock() instanceof PreserveJarBlock);
            if (!plant && !roofed) {
                return null;
            }
            pos.move(0, -1, 0);
        }
        return null;
    }

    private static void replaceGround(ServerLevel level, BlockPos ground, BiomeSurface surface) {
        Block top = surface.patch()
                .filter(patch -> PATCH_NOISE.getValue(ground.getX() * PATCH_SCALE, ground.getZ() * PATCH_SCALE, false) > PATCH_THRESHOLD)
                .orElse(surface.top());
        // Work upwards so that sand always has something to rest on.
        for (int depth = UNDER_LAYERS; depth >= 0; depth--) {
            BlockPos pos = ground.below(depth);
            Block block = depth == 0 ? top : surface.under();
            BlockState old = level.getBlockState(pos);
            if (old.is(block) || !old.is(BiomePreserves.CONVERTIBLE)
                    || block instanceof FallingBlock && FallingBlock.isFree(level.getBlockState(pos.below()))) {
                continue;
            }
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        BlockPos above = ground.above();
        BlockState plant = level.getBlockState(above);
        if (!plant.isAir() && !plant.canSurvive(level, above)) {
            // Tufts of grass just vanish. Anything a player may have planted drops.
            level.destroyBlock(above, !plant.canBeReplaced());
        }
    }

    private static void updateSnow(ServerLevel level, BlockPos pos, Biome biome) {
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.SNOW)) {
            if (biome.warmEnoughToRain(pos)) {
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
        } else if (biome.hasPrecipitation() && biome.shouldSnow(level, pos)) {
            level.setBlockAndUpdate(pos, Blocks.SNOW.defaultBlockState());
        }
    }

    private static void growPlant(ServerLevel level, BlockPos pos, BiomeSurface surface, RandomSource random) {
        if (surface.plants().isEmpty() || !level.isEmptyBlock(pos)) {
            return;
        }
        Block plant = surface.plants().get(Mth.nextInt(random, 0, surface.plants().size() - 1));
        BlockState state = plant.defaultBlockState();
        if (!state.canSurvive(level, pos)) {
            return;
        }
        if (plant instanceof DoublePlantBlock) {
            if (level.isEmptyBlock(pos.above())) {
                DoublePlantBlock.placeAt(level, state, pos, Block.UPDATE_ALL);
            }
        } else {
            level.setBlockAndUpdate(pos, state);
        }
    }
}
