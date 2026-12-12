package windanesz.byg.worldgen;

import net.minecraft.block.BlockDirt;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockStone;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import windanesz.byg.Config;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

final class StoneBrushlandsWorldgen {
    private static final String BIOME = "byg:byg_stone_brushlands";
    private static final IBlockState STONE = Blocks.STONE.getDefaultState();
    private static final IBlockState ANDESITE = Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, BlockStone.EnumType.ANDESITE);
    private static final IBlockState COBBLE = Blocks.COBBLESTONE.getDefaultState();
    private static final IBlockState MOSSY = Blocks.MOSSY_COBBLESTONE.getDefaultState();
    private static final IBlockState SHRUB_LOG = Blocks.LOG.getDefaultState();
    private static final IBlockState SHRUB_LEAVES = Blocks.LEAVES.getDefaultState().withProperty(BlockLeaves.CHECK_DECAY, false);
    private static final IBlockState FERN = Blocks.TALLGRASS.getDefaultState().withProperty(BlockTallGrass.TYPE, BlockTallGrass.EnumType.FERN);
    private static final IBlockState GRASS_PLANT = Blocks.TALLGRASS.getDefaultState().withProperty(BlockTallGrass.TYPE, BlockTallGrass.EnumType.GRASS);
    private static final IBlockState COARSE_DIRT = Blocks.DIRT.getDefaultState().withProperty(BlockDirt.VARIANT, BlockDirt.DirtType.COARSE_DIRT);

    private StoneBrushlandsWorldgen() {
    }

    static void generate(Random random, int chunkX, int chunkZ, World world, int dimID) {
        if (!Config.isFeatureDimension(dimID) || !BygWorldGenerator.matchesBiome(world, chunkX + 8, chunkZ + 8, BIOME)) return;
        if (random.nextInt(4) == 0) {
            for (int attempt = 0; attempt < 3; attempt++) {
                if (placePavement(random, chunkX + 4 + random.nextInt(8), chunkZ + 4 + random.nextInt(8), world)) break;
            }
        }
        if (random.nextInt(4) == 0) {
            for (int attempt = 0; attempt < 6; attempt++) {
                if (placeTors(random, chunkX + 4 + random.nextInt(8), chunkZ + 4 + random.nextInt(8), world)) break;
            }
        }
        for (int i = 0; i < 6; i++) {
            BlockPos ground = surface(world, chunkX + random.nextInt(16), chunkZ + random.nextInt(16));
            if (ground == null || world.getBlockState(ground).getBlock() != Blocks.GRASS) continue;
            if (!isSheltered(world, ground) && random.nextInt(6) != 0) continue;
            placeShrub(random, world, ground);
        }
    }

    private static boolean placePavement(Random random, int x, int z, World world) {
        BlockPos center = surface(world, x, z);
        if (center == null || world.getBlockState(center).getBlock() != Blocks.GRASS) return false;
        int radius = 4 + random.nextInt(4);
        double[][] lobes = new double[3][];
        lobes[0] = new double[]{0, 0, radius};
        for (int i = 1; i < lobes.length; i++) {
            lobes[i] = new double[]{(random.nextDouble() - 0.5) * radius, (random.nextDouble() - 0.5) * radius,
                    radius * (0.5 + random.nextDouble() * 0.3)};
        }
        // Grikes: long cracks one way, short staggered cross cracks between them, like rows of bricks.
        boolean alongX = random.nextBoolean();
        int period = 3 + random.nextInt(2);
        int offset = random.nextInt(period);
        int[] stagger = new int[8];
        for (int i = 0; i < stagger.length; i++) stagger[i] = random.nextInt(period + 1);

        List<BlockPos> clints = new ArrayList<>();
        List<BlockPos> grikes = new ArrayList<>();
        int reach = radius * 13 / 10 + 1;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double depth = -1;
                for (double[] lobe : lobes) {
                    depth = Math.max(depth, lobe[2] - Math.hypot(dx - lobe[0], dz - lobe[1]));
                }
                if (depth < 0 || depth < 1 && random.nextBoolean()) continue;
                BlockPos ground = surface(world, x + dx, z + dz);
                if (ground == null || Math.abs(ground.getY() - center.getY()) > 1
                        || world.getBlockState(ground).getBlock() != Blocks.GRASS) continue;
                int major = (alongX ? dz : dx) + offset;
                int minor = alongX ? dx : dz;
                int row = Math.floorDiv(major, period);
                boolean grike = Math.floorMod(major, period) == 0
                        || Math.floorMod(minor + stagger[Math.floorMod(row, stagger.length)], period + 1) == 0;
                (grike ? grikes : clints).add(ground);
            }
        }
        if (clints.size() < 12) return false;

        for (BlockPos ground : clints) {
            int roll = random.nextInt(20);
            world.setBlockState(ground, roll < 15 ? STONE : roll < 19 ? ANDESITE : MOSSY, 2);
            BlockPos above = ground.up();
            if (world.isAirBlock(above) || !WorldGenLeaningSpire.canReplace(world, above)) continue;
            if (world.getBlockState(above.up()).getBlock() == Blocks.DOUBLE_PLANT) {
                world.setBlockState(above.up(), Blocks.AIR.getDefaultState(), 2);
            }
            world.setBlockState(above, Blocks.AIR.getDefaultState(), 2);
        }
        for (BlockPos ground : grikes) {
            BlockPos above = ground.up();
            if (!world.isAirBlock(above)) continue;
            int roll = random.nextInt(10);
            if (roll < 3) world.setBlockState(above, FERN, 2);
            else if (roll < 6) world.setBlockState(above, GRASS_PLANT, 2);
            else if (roll == 6) world.setBlockState(above, random.nextBoolean()
                    ? Blocks.YELLOW_FLOWER.getDefaultState() : Blocks.RED_FLOWER.getDefaultState(), 2);
        }
        return true;
    }

    private static boolean placeTors(Random random, int x, int z, World world) {
        BlockPos top = surface(world, x, z);
        if (top == null) return false;
        // Only on hilltops: nothing around the spot may rise above it.
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            BlockPos sample = WorldGenLeaningSpire.findSurface(world, x + (int) Math.round(Math.cos(angle) * 6),
                    z + (int) Math.round(Math.sin(angle) * 6));
            if (sample != null && sample.getY() > top.getY()) return false;
        }
        if (!buildTor(random, world, x, z, 4 + random.nextInt(3))) return false;
        int companions = random.nextInt(3) == 0 ? 1 + random.nextInt(2) : 0;
        for (int i = 0; i < companions; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = 3 + random.nextDouble() * 2;
            buildTor(random, world, x + (int) Math.round(Math.cos(angle) * distance),
                    z + (int) Math.round(Math.sin(angle) * distance), 2 + random.nextInt(3));
        }
        return true;
    }

    private static boolean buildTor(Random random, World world, int x, int z, int height) {
        int halfX = 1 + random.nextInt(2);
        int halfZ = 1 + random.nextInt(2);
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (int dx = -halfX; dx <= halfX; dx++) {
            for (int dz = -halfZ; dz <= halfZ; dz++) {
                BlockPos ground = surface(world, x + dx, z + dz);
                if (ground == null) return false;
                minY = Math.min(minY, ground.getY());
                maxY = Math.max(maxY, ground.getY());
            }
        }
        if (maxY - minY > 2) return false;

        Map<BlockPos, IBlockState> rock = new LinkedHashMap<>();
        Set<BlockPos> anchored = new HashSet<>();
        Set<BlockPos> below = null;
        int centerX = x;
        int centerZ = z;
        int layer = 0;
        while (layer < height) {
            // Each slab is one rock type so the stack shows bedding lines.
            IBlockState slabRock = random.nextInt(3) == 0 ? ANDESITE : STONE;
            int thickness = layer == 0 || random.nextInt(3) != 0 ? 1 : 2;
            for (int t = 0; t < thickness && layer < height; t++, layer++) {
                int y = minY + 1 + layer;
                Set<BlockPos> supported = new HashSet<>();
                List<BlockPos> ledge = new ArrayList<>();
                for (int dx = -halfX; dx <= halfX; dx++) {
                    for (int dz = -halfZ; dz <= halfZ; dz++) {
                        boolean corner = Math.abs(dx) == halfX && Math.abs(dz) == halfZ && halfX > 0 && halfZ > 0;
                        if (corner && random.nextInt(4) != 0) continue;
                        BlockPos pos = new BlockPos(centerX + dx, y, centerZ + dz);
                        if (below == null || below.contains(pos.down())) supported.add(pos);
                        else ledge.add(pos);
                    }
                }
                if (supported.isEmpty()) {
                    layer = height;
                    break;
                }
                Set<BlockPos> placed = new HashSet<>(supported);
                // A block may jut out one step past the slab beneath, never more.
                for (BlockPos pos : ledge) {
                    for (EnumFacing facing : EnumFacing.Plane.HORIZONTAL) {
                        if (supported.contains(pos.offset(facing))) {
                            placed.add(pos);
                            break;
                        }
                    }
                }
                for (BlockPos pos : placed) {
                    rock.put(pos, pickTorRock(random, slabRock, layer));
                    if (layer < 2) anchored.add(pos);
                }
                below = placed;
            }
            if (halfX == 0 && halfZ == 0) break;
            if (random.nextBoolean() && halfX > 0) halfX--;
            else if (halfZ > 0) halfZ--;
            if (random.nextInt(3) == 0) centerX += random.nextBoolean() ? 1 : -1;
            else if (random.nextInt(3) == 0) centerZ += random.nextBoolean() ? 1 : -1;
        }
        if (rock.size() < 6) return false;

        for (Map.Entry<BlockPos, IBlockState> entry : rock.entrySet()) {
            BlockPos pos = entry.getKey();
            if (!WorldGenLeaningSpire.canReplace(world, pos)) continue;
            world.setBlockState(pos, entry.getValue(), 2);
            if (!anchored.contains(pos)) continue;
            BlockPos fill = pos.down();
            for (int depth = 0; depth < 6 && WorldGenLeaningSpire.canReplace(world, fill); depth++, fill = fill.down()) {
                world.setBlockState(fill, entry.getValue(), 2);
            }
        }
        return true;
    }

    private static IBlockState pickTorRock(Random random, IBlockState slabRock, int layer) {
        int roll = random.nextInt(20);
        if (roll < (layer == 0 ? 4 : 1)) return MOSSY;
        if (roll < 3) return COBBLE;
        return slabRock;
    }

    private static boolean isSheltered(World world, BlockPos ground) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = 1; dy <= 2; dy++) {
                    if (world.getBlockState(ground.add(dx, dy, dz)).getMaterial() == Material.ROCK) return true;
                }
            }
        }
        int higher = 0;
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            BlockPos sample = WorldGenLeaningSpire.findSurface(world, ground.getX() + (int) Math.round(Math.cos(angle) * 3),
                    ground.getZ() + (int) Math.round(Math.sin(angle) * 3));
            if (sample != null && sample.getY() > ground.getY()) higher++;
        }
        return higher >= 5;
    }

    private static void placeShrub(Random random, World world, BlockPos ground) {
        BlockPos base = ground.up();
        if (!WorldGenLeaningSpire.canReplace(world, base)) return;
        if (random.nextInt(5) == 0) {
            // Dead bushes need dirt, not grass.
            world.setBlockState(ground, COARSE_DIRT, 2);
            world.setBlockState(base, Blocks.DEADBUSH.getDefaultState(), 2);
            return;
        }
        boolean tall = random.nextInt(3) == 0;
        world.setBlockState(base, SHRUB_LOG, 2);
        if (tall && WorldGenLeaningSpire.canReplace(world, base.up())) world.setBlockState(base.up(), SHRUB_LOG, 2);
        int layers = tall ? 3 : 2;
        for (int dy = 0; dy < layers; dy++) {
            boolean wide = tall ? dy == 1 : dy == 0;
            boolean crown = dy == layers - 1;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos pos = base.add(dx, dy, dz);
                    boolean center = dx == 0 && dz == 0;
                    boolean corner = dx != 0 && dz != 0;
                    if (center && !crown) continue;
                    if (corner && (!wide || random.nextInt(2) == 0)) continue;
                    if (!center && crown && random.nextInt(3) != 0) continue;
                    if (!WorldGenLeaningSpire.canReplace(world, pos)) continue;
                    // Bottom leaves must rest on the ground, not hang over a step.
                    if (dy == 0 && WorldGenLeaningSpire.canReplace(world, pos.down())) continue;
                    world.setBlockState(pos, SHRUB_LEAVES, 2);
                }
            }
        }
        for (int i = 0; i < 2; i++) {
            BlockPos spot = WorldGenLeaningSpire.findSurface(world, ground.getX() + random.nextInt(5) - 2, ground.getZ() + random.nextInt(5) - 2);
            if (spot != null && world.getBlockState(spot).getBlock() == Blocks.GRASS && world.isAirBlock(spot.up())) {
                world.setBlockState(spot.up(), FERN, 2);
            }
        }
    }

    @Nullable
    private static BlockPos surface(World world, int x, int z) {
        if (!BygWorldGenerator.matchesBiome(world, x, z, BIOME)) return null;
        return WorldGenLeaningSpire.findSurface(world, x, z);
    }
}
