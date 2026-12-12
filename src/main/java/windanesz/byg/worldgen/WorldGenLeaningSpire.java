package windanesz.byg.worldgen;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenerator;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public class WorldGenLeaningSpire extends WorldGenerator {
    private static final IBlockState STONE = Blocks.STONE.getDefaultState();
    private static final IBlockState COBBLE = Blocks.COBBLESTONE.getDefaultState();
    private static final IBlockState MOSSY = Blocks.MOSSY_COBBLESTONE.getDefaultState();
    // Layers this low are filled down to the ground so the foot never hangs over a dip.
    private static final int ANCHORED_LAYERS = 4;

    @Override
    public boolean generate(World world, Random rand, BlockPos position) {
        int height = 6 + rand.nextInt(5);
        double baseRadius = 1.8 + rand.nextDouble() * 0.9;
        double angle = rand.nextDouble() * Math.PI * 2;
        double dirX = Math.cos(angle);
        double dirZ = Math.sin(angle);
        double lean = height * (0.25 + rand.nextDouble() * 0.25);

        int footRadius = (int) Math.ceil(baseRadius);
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (int dx = -footRadius; dx <= footRadius; dx++) {
            for (int dz = -footRadius; dz <= footRadius; dz++) {
                if (dx * dx + dz * dz > baseRadius * baseRadius) continue;
                BlockPos ground = findSurface(world, position.getX() + dx, position.getZ() + dz);
                if (ground == null) return false;
                minY = Math.min(minY, ground.getY());
                maxY = Math.max(maxY, ground.getY());
            }
        }
        if (maxY - minY > 3) return false;

        int baseY = minY + 1;
        double originX = position.getX() + 0.5;
        double originZ = position.getZ() + 0.5;
        Map<BlockPos, Integer> rock = new LinkedHashMap<>();
        Set<BlockPos> previousLayer = new HashSet<>();
        int previousX = position.getX();
        int previousZ = position.getZ();
        for (int layer = 0; layer <= height; layer++) {
            double t = (double) layer / height;
            // Upright at the foot, bending over towards the tip.
            double offset = lean * Math.pow(t, 1.6);
            double centerX = originX + dirX * offset;
            double centerZ = originZ + dirZ * offset;
            double radius = baseRadius + (0.5 - baseRadius) * t + (rand.nextDouble() - 0.5) * 0.4;
            int y = baseY + layer;
            int coreX = (int) Math.floor(centerX);
            int coreZ = (int) Math.floor(centerZ);

            if (layer > 0 && (coreX != previousX || coreZ != previousZ)) {
                rock.put(new BlockPos(coreX, y - 1, coreZ), layer - 1);
                previousLayer.add(new BlockPos(coreX, y - 1, coreZ));
                if (coreX != previousX && coreZ != previousZ) {
                    rock.put(new BlockPos(coreX, y - 1, previousZ), layer - 1);
                    previousLayer.add(new BlockPos(coreX, y - 1, previousZ));
                }
            }

            List<Cell> cells = new ArrayList<>();
            int span = (int) Math.ceil(radius) + 1;
            for (int x = coreX - span; x <= coreX + span; x++) {
                for (int z = coreZ - span; z <= coreZ + span; z++) {
                    double distance = Math.hypot(x + 0.5 - centerX, z + 0.5 - centerZ);
                    if (distance <= radius || x == coreX && z == coreZ) cells.add(new Cell(x, z, distance));
                }
            }
            Collections.sort(cells);

            // Cells are placed inside-out and kept only when touching the layer's rock or resting on the one below.
            Set<BlockPos> layerCells = new HashSet<>();
            for (Cell cell : cells) {
                BlockPos pos = new BlockPos(cell.x, y, cell.z);
                boolean core = cell.x == coreX && cell.z == coreZ;
                if (!core && cell.distance > radius - 0.7 && rand.nextInt(4) == 0) continue;
                boolean touching = core || previousLayer.contains(pos.down())
                        || layerCells.contains(pos.north()) || layerCells.contains(pos.south())
                        || layerCells.contains(pos.east()) || layerCells.contains(pos.west());
                if (!touching) continue;
                layerCells.add(pos);
                rock.put(pos, layer);
            }
            if (layer == height && rand.nextBoolean()) rock.put(new BlockPos(coreX, y + 1, coreZ), layer);

            previousLayer = layerCells;
            previousX = coreX;
            previousZ = coreZ;
        }

        for (Map.Entry<BlockPos, Integer> entry : rock.entrySet()) {
            BlockPos pos = entry.getKey();
            int layer = entry.getValue();
            if (!canReplace(world, pos)) continue;
            world.setBlockState(pos, pickRock(rand, layer), 2);
            if (layer >= ANCHORED_LAYERS) continue;
            BlockPos below = pos.down();
            for (int depth = 0; depth < 6 && canReplace(world, below); depth++, below = below.down()) {
                world.setBlockState(below, pickRock(rand, 0), 2);
            }
        }

        int rubble = 2 + rand.nextInt(3);
        for (int i = 0; i < rubble; i++) {
            double rubbleAngle = rand.nextDouble() * Math.PI * 2;
            double distance = baseRadius + 1 + rand.nextDouble() * 1.5;
            BlockPos ground = findSurface(world, (int) Math.floor(originX + Math.cos(rubbleAngle) * distance),
                    (int) Math.floor(originZ + Math.sin(rubbleAngle) * distance));
            if (ground != null && canReplace(world, ground.up())) {
                world.setBlockState(ground.up(), rand.nextBoolean() ? MOSSY : COBBLE, 2);
            }
        }
        return true;
    }

    private static IBlockState pickRock(Random rand, int layer) {
        int roll = rand.nextInt(20);
        int mossy = layer < 3 ? 5 : 2;
        return roll < mossy ? MOSSY : roll < mossy + 4 ? COBBLE : STONE;
    }

    static boolean canReplace(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        Material material = state.getMaterial();
        if (material.isLiquid()) return false;
        return material == Material.AIR || material == Material.PLANTS || material == Material.VINE
                || state.getBlock().isReplaceable(world, pos);
    }

    @Nullable
    static BlockPos findSurface(World world, int x, int z) {
        BlockPos pos = world.getHeight(new BlockPos(x, 0, z));
        for (int depth = 0; depth < 16 && pos.getY() > 1; depth++) {
            pos = pos.down();
            IBlockState state = world.getBlockState(pos);
            Material material = state.getMaterial();
            if (material.isLiquid()) return null;
            if (material == Material.GRASS || material == Material.GROUND || material == Material.ROCK
                    || material == Material.SAND) return pos;
            if (!canReplace(world, pos) && !state.getBlock().isLeaves(state, world, pos)) return null;
        }
        return null;
    }

    private static final class Cell implements Comparable<Cell> {
        final int x;
        final int z;
        final double distance;

        Cell(int x, int z, double distance) {
            this.x = x;
            this.z = z;
            this.distance = distance;
        }

        @Override
        public int compareTo(Cell other) {
            return Double.compare(distance, other.distance);
        }
    }
}
