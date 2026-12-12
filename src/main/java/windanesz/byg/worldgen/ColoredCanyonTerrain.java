package windanesz.byg.worldgen;

import net.minecraft.block.BlockColored;
import net.minecraft.block.BlockSand;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.NoiseGeneratorSimplex;

import java.util.Random;

/**
 * Raises the Colored Canyons into a banded clay plateau cut by winding canyons. Everything is driven by world-space
 * noise during terrain generation, so walls run on across chunk borders, and the plateau sinks back to the floor
 * near the edge of the biome.
 */
public final class ColoredCanyonTerrain {

    /** Distance in blocks over which the plateau sinks to the floor at the biome edge. */
    private static final int EDGE_FADE = 24;
    private static final int EDGE_CELLS = EDGE_FADE / 4;
    private static final int LEDGE = 4;

    private static final IBlockState TOP = Blocks.SAND.getDefaultState().withProperty(BlockSand.VARIANT, BlockSand.EnumType.RED_SAND);
    private static final IBlockState TUFT = clay(EnumDyeColor.ORANGE);
    /** The strata of the original wall templates, from the canyon floor up. */
    private static final IBlockState[] BANDS = bands();

    private final Biome biome;

    private long seed;
    private boolean seeded;
    private NoiseGeneratorSimplex warpX;
    private NoiseGeneratorSimplex warpZ;
    private NoiseGeneratorSimplex mainCanyon;
    private NoiseGeneratorSimplex mainWidth;
    private NoiseGeneratorSimplex sideCanyon;
    private NoiseGeneratorSimplex sideMask;
    private NoiseGeneratorSimplex ragged;
    private NoiseGeneratorSimplex plateau;
    private NoiseGeneratorSimplex bandWobble;
    private NoiseGeneratorSimplex tufts;

    private int fadeDimension;
    private int fadeChunkX;
    private int fadeChunkZ;
    private boolean fadeCached;
    private final double[] fade = new double[256];
    private Biome[] cells;

    public ColoredCanyonTerrain(Biome biome) {
        this.biome = biome;
    }

    /** {@code x} and {@code z} are the arguments of {@link Biome#genTerrainBlocks}, which swaps the in-chunk offsets. */
    public void raise(World world, ChunkPrimer primer, int x, int z) {
        seed(world.getSeed());
        int worldX = (x & -16) + (z & 15);
        int worldZ = (z & -16) + (x & 15);
        int localX = worldX & 15;
        int localZ = worldZ & 15;

        int ground = 255;
        while (ground > 0 && isOpen(primer.getBlockState(localX, ground, localZ))) {
            ground--;
        }
        if (ground <= 0) {
            return;
        }

        double edge = edgeFade(world, worldX >> 4, worldZ >> 4)[localX + localZ * 16];
        int height = wallHeight(worldX, worldZ, edge);
        if (height <= 0) {
            return;
        }

        int seaLevel = world.getSeaLevel();
        int wobble = (int) Math.round(bandWobble.getValue(worldX / 70.0D, worldZ / 70.0D) * 1.4D);
        int top = Math.min(250, ground + height);
        for (int y = ground; y < top; y++) {
            primer.setBlockState(localX, y, localZ, band(y - seaLevel + wobble));
        }
        primer.setBlockState(localX, top, localZ, TOP);

        double tuft = tufts.getValue(worldX / 2.5D, worldZ / 2.5D);
        if (height >= LEDGE && tuft > 0.55D) {
            primer.setBlockState(localX, top + 1, localZ, TUFT);
            if (tuft > 0.8D) {
                primer.setBlockState(localX, top + 2, localZ, TUFT);
            }
        }
    }

    private int wallHeight(int worldX, int worldZ, double edge) {
        if (edge <= 0.0D) {
            return 0;
        }
        double x = worldX + 20.0D * warpX.getValue(worldX / 90.0D, worldZ / 90.0D);
        double z = worldZ + 20.0D * warpZ.getValue(worldX / 90.0D, worldZ / 90.0D);

        double width = 0.13D + 0.07D * (mainWidth.getValue(worldX / 220.0D, worldZ / 220.0D) + 1.0D) * 0.5D;
        double main = Math.abs(mainCanyon.getValue(x / 120.0D, z / 120.0D)) / width;
        // side canyons only branch off in some areas, elsewhere the mask pushes them out of reach
        double side = Math.abs(sideCanyon.getValue(x / 48.0D, z / 48.0D)) / 0.13D
                + Math.max(0.0D, sideMask.getValue(worldX / 170.0D, worldZ / 170.0D) + 0.1D) * 6.0D;
        // canyons widen towards the biome edge, so the plateau breaks up into buttes instead of ending in one wall
        double canyon = Math.min(main, side) * (0.35D + 0.65D * edge) + 0.25D * ragged.getValue(worldX / 4.5D, worldZ / 4.5D);

        double rise = smooth(clamp((canyon - 1.0D) / 0.8D));
        if (rise <= 0.0D) {
            return 0;
        }
        // flat tables at a few levels, with a cliff step where two levels meet
        double level = (22.0D + 7.0D * plateau.getValue(worldX / 150.0D, worldZ / 150.0D)) * (0.3D + 0.7D * smooth(edge))
                + 2.0D * ragged.getValue(worldX / 40.0D, worldZ / 40.0D);
        double full = Math.round(level / LEDGE) * LEDGE;
        // stepped ledges partway up, like the old templates, instead of an even ramp
        return (int) (Math.floor(full * rise / LEDGE) * LEDGE);
    }

    private double[] edgeFade(World world, int chunkX, int chunkZ) {
        int dimension = world.provider.getDimension();
        if (fadeCached && fadeDimension == dimension && fadeChunkX == chunkX && fadeChunkZ == chunkZ) {
            return fade;
        }
        int size = 4 + EDGE_CELLS * 2;
        int cellX0 = chunkX * 4 - EDGE_CELLS;
        int cellZ0 = chunkZ * 4 - EDGE_CELLS;
        cells = world.getBiomeProvider().getBiomesForGeneration(cells, cellX0, cellZ0, size, size);
        for (int localZ = 0; localZ < 16; localZ++) {
            for (int localX = 0; localX < 16; localX++) {
                double blockX = chunkX * 16 + localX + 0.5D;
                double blockZ = chunkZ * 16 + localZ + 0.5D;
                double nearest = EDGE_FADE * EDGE_FADE;
                for (int cz = 0; cz < size; cz++) {
                    for (int cx = 0; cx < size; cx++) {
                        if (cells[cx + cz * size] == biome) {
                            continue;
                        }
                        double dx = (cellX0 + cx) * 4 + 2 - blockX;
                        double dz = (cellZ0 + cz) * 4 + 2 - blockZ;
                        nearest = Math.min(nearest, dx * dx + dz * dz);
                    }
                }
                // a cell centre is up to ~3 blocks inside its biome, so start the rise a little way in
                fade[localX + localZ * 16] = clamp((Math.sqrt(nearest) - 4.0D) / (EDGE_FADE - 4.0D));
            }
        }
        fadeDimension = dimension;
        fadeChunkX = chunkX;
        fadeChunkZ = chunkZ;
        fadeCached = true;
        return fade;
    }

    private void seed(long worldSeed) {
        if (seeded && seed == worldSeed) {
            return;
        }
        Random random = new Random(worldSeed ^ 0x6A11C0L);
        warpX = new NoiseGeneratorSimplex(random);
        warpZ = new NoiseGeneratorSimplex(random);
        mainCanyon = new NoiseGeneratorSimplex(random);
        mainWidth = new NoiseGeneratorSimplex(random);
        sideCanyon = new NoiseGeneratorSimplex(random);
        sideMask = new NoiseGeneratorSimplex(random);
        ragged = new NoiseGeneratorSimplex(random);
        plateau = new NoiseGeneratorSimplex(random);
        bandWobble = new NoiseGeneratorSimplex(random);
        tufts = new NoiseGeneratorSimplex(random);
        seed = worldSeed;
        seeded = true;
        fadeCached = false;
    }

    private static boolean isOpen(IBlockState state) {
        Material material = state.getMaterial();
        return material == Material.AIR || material == Material.WATER;
    }

    private static IBlockState band(int layer) {
        if (layer < 0) {
            return Blocks.HARDENED_CLAY.getDefaultState();
        }
        return BANDS[layer % BANDS.length];
    }

    private static IBlockState[] bands() {
        IBlockState[] bands = new IBlockState[20];
        int i = 0;
        bands[i++] = Blocks.HARDENED_CLAY.getDefaultState();
        i = fill(bands, i, 3, clay(EnumDyeColor.ORANGE));
        i = fill(bands, i, 7, clay(EnumDyeColor.YELLOW));
        i = fill(bands, i, 4, clay(EnumDyeColor.BROWN));
        i = fill(bands, i, 3, clay(EnumDyeColor.RED));
        fill(bands, i, 2, clay(EnumDyeColor.WHITE));
        return bands;
    }

    private static int fill(IBlockState[] bands, int from, int count, IBlockState state) {
        for (int i = 0; i < count; i++) {
            bands[from + i] = state;
        }
        return from + count;
    }

    private static IBlockState clay(EnumDyeColor color) {
        return Blocks.STAINED_HARDENED_CLAY.getDefaultState().withProperty(BlockColored.COLOR, color);
    }

    private static double clamp(double value) {
        return value < 0.0D ? 0.0D : value > 1.0D ? 1.0D : value;
    }

    private static double smooth(double t) {
        return t * t * (3.0D - 2.0D * t);
    }
}
