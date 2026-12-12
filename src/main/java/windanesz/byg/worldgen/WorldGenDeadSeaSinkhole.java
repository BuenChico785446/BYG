package windanesz.byg.worldgen;

import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenerator;
import windanesz.byg.registry.ModBlocks;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class WorldGenDeadSeaSinkhole extends WorldGenerator {
    private static final ResourceLocation DEAD_SEA = new ResourceLocation("byg", "byg_dead_sea");
    private static final ResourceLocation LOOT = new ResourceLocation("byg", "chests/dead_sea_shipwreck");
    // The caller centres the cluster 12-20 blocks into the chunk, so 11 blocks either way stays inside the four
    // chunks population may touch
    public static final int REACH = 11;
    private static final int NECK = 2;
    private static final IBlockState AIR = Blocks.AIR.getDefaultState();
    private static final IBlockState WATER = Blocks.WATER.getDefaultState();
    private static final IBlockState BONE = Blocks.BONE_BLOCK.getDefaultState();

    private enum Shape { BELL, TERRACED, FRESH, SMALL }

    @Override
    public boolean generate(World world, Random rand, BlockPos center) {
        if (!world.isAreaLoaded(center.add(-REACH, 0, -REACH), center.add(REACH, 0, REACH))) return false;
        int roll = rand.nextInt(10);
        Hole main = new Hole(roll < 5 ? Shape.BELL : roll < 8 ? Shape.TERRACED : Shape.FRESH, rand);
        if (!carve(world, rand, center, main)) return false;

        int satellites = rand.nextInt(4);
        for (int i = 0; i < satellites; i++) {
            Hole small = new Hole(Shape.SMALL, rand);
            double angle = rand.nextDouble() * Math.PI * 2;
            int distance = main.reach() + 2 + rand.nextInt(3);
            if (distance + small.reach() > REACH) continue;
            carve(world, rand, center.add((int) Math.round(Math.cos(angle) * distance), 0,
                    (int) Math.round(Math.sin(angle) * distance)), small);
        }

        int cracks = 3 + rand.nextInt(4);
        for (int i = 0; i < cracks; i++) {
            crack(world, rand, center, main.radius(0) + 1, main.reach() + 3);
        }
        return true;
    }

    private boolean carve(World world, Random rand, BlockPos center, Hole hole) {
        int surface = surfaceAt(world, center);
        if (surface < 0) return false;
        int floor = surface - hole.depth;
        if (floor < 8) return false;
        int reach = hole.reach();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (dx * dx + dz * dz > reach * reach) continue;
                int local = surfaceAt(world, center.add(dx, 0, dz));
                if (local < 0 || Math.abs(local - surface) > 2) return false;
            }
        }

        Set<BlockPos> carved = new HashSet<>();
        for (int y = floor; y <= surface + 2; y++) {
            double radius = hole.radius(surface - y);
            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    if (Math.sqrt(dx * dx + dz * dz) <= radius * hole.wobble(dx, dz)) {
                        carved.add(new BlockPos(center.getX() + dx, y, center.getZ() + dz));
                    }
                }
            }
        }
        int poolTop = floor + hole.pool - 1;
        for (BlockPos pos : carved) {
            if (!carvable(world, pos)) return false;
            for (EnumFacing facing : EnumFacing.VALUES) {
                BlockPos next = pos.offset(facing);
                if (carved.contains(next)) continue;
                IBlockState state = world.getBlockState(next);
                if (state.getMaterial().isLiquid()) return false;
                // A pool may not touch a cave beside or below it, or it would drain into it later
                if (pos.getY() <= poolTop && facing != EnumFacing.UP && world.isAirBlock(next)) return false;
            }
        }

        for (BlockPos pos : carved) {
            world.setBlockState(pos, pos.getY() <= poolTop ? WATER : AIR, 2);
        }
        lineWalls(world, rand, carved, surface);
        supportOverhangs(world, carved);

        List<BlockPos> bottom = new ArrayList<>();
        for (BlockPos pos : carved) {
            if (pos.getY() == floor) bottom.add(pos);
        }
        if (hole.shape == Shape.FRESH || hole.shape == Shape.SMALL && rand.nextBoolean()) {
            scatterRubble(world, rand, bottom, center, hole.radius(hole.depth));
        } else {
            scatterBones(world, rand, bottom, hole.shape == Shape.SMALL ? 1 : 1 + rand.nextInt(3));
        }
        if (hole.shape == Shape.BELL && rand.nextInt(3) == 0) {
            digAlcove(world, rand, new BlockPos(center.getX(), floor + hole.pool, center.getZ()), carved);
        }
        return true;
    }

    // A band of sandstone a few blocks down and speckled stone below it, so the walls show layers
    private void lineWalls(World world, Random rand, Set<BlockPos> carved, int surface) {
        int band = 2 + rand.nextInt(2);
        for (BlockPos pos : carved) {
            for (EnumFacing facing : EnumFacing.Plane.HORIZONTAL) {
                BlockPos wall = pos.offset(facing);
                if (carved.contains(wall)) continue;
                int depth = surface - wall.getY();
                Block block = world.getBlockState(wall).getBlock();
                if (depth >= band && depth <= band + 1 && (block == ModBlocks.black_sand || block == Blocks.STONE)) {
                    world.setBlockState(wall, ModBlocks.black_sandstone.getDefaultState(), 2);
                } else if (depth > band + 2 && block == Blocks.STONE && rand.nextInt(4) == 0) {
                    world.setBlockState(wall, ModBlocks.rocky_stone.getDefaultState(), 2);
                }
            }
        }
    }

    // Black sand falls, so any of it left hanging over the hole is hardened into sandstone
    private void supportOverhangs(World world, Set<BlockPos> carved) {
        for (BlockPos pos : carved) {
            BlockPos above = pos.up();
            if (!carved.contains(above) && world.getBlockState(above).getBlock() instanceof BlockFalling) {
                world.setBlockState(above, ModBlocks.black_sandstone.getDefaultState(), 2);
            }
        }
    }

    private void scatterRubble(World world, Random rand, List<BlockPos> bottom, BlockPos center, double radius) {
        for (BlockPos pos : bottom) {
            if (rand.nextInt(5) < 3) {
                world.setBlockState(pos, pickRubble(rand), 2);
                double dx = pos.getX() - center.getX();
                double dz = pos.getZ() - center.getZ();
                if (Math.sqrt(dx * dx + dz * dz) < radius * 0.5 && rand.nextBoolean()) {
                    world.setBlockState(pos.up(), pickRubble(rand), 2);
                }
            }
        }
    }

    private IBlockState pickRubble(Random rand) {
        int roll = rand.nextInt(10);
        return roll < 5 ? ModBlocks.black_sandstone.getDefaultState()
                : roll < 8 ? ModBlocks.rocky_stone.getDefaultState() : Blocks.COBBLESTONE.getDefaultState();
    }

    private void scatterBones(World world, Random rand, List<BlockPos> bottom, int count) {
        if (bottom.isEmpty()) return;
        for (int i = 0; i < count; i++) {
            BlockPos pos = bottom.get(rand.nextInt(bottom.size()));
            EnumFacing.Axis axis = rand.nextInt(3) == 0 ? EnumFacing.Axis.Y
                    : rand.nextBoolean() ? EnumFacing.Axis.X : EnumFacing.Axis.Z;
            world.setBlockState(pos, BONE.withProperty(BlockRotatedPillar.AXIS, axis), 2);
        }
    }

    // A small dry chamber just above the pool with a chest at its back
    private void digAlcove(World world, Random rand, BlockPos base, Set<BlockPos> carved) {
        EnumFacing facing = EnumFacing.Plane.HORIZONTAL.random(rand);
        int edge = 0;
        while (edge < REACH && carved.contains(base.offset(facing, edge))) edge++;
        if (edge == 0 || edge + 2 > REACH) return;

        Set<BlockPos> alcove = new HashSet<>();
        EnumFacing side = facing.rotateY();
        for (int along = edge; along <= edge + 1; along++) {
            for (int across = -1; across <= 1; across++) {
                for (int dy = 0; dy <= 1; dy++) {
                    BlockPos pos = base.offset(facing, along).offset(side, across).up(dy);
                    if (!carvable(world, pos) || world.getBlockState(pos.down()).getMaterial().isLiquid()) return;
                    alcove.add(pos);
                }
            }
        }
        for (BlockPos pos : alcove) {
            if (!carved.contains(pos)) world.setBlockState(pos, AIR, 2);
        }
        supportOverhangs(world, alcove);
        BlockPos chest = base.offset(facing, edge + 1);
        world.setBlockState(chest, Blocks.CHEST.getDefaultState().withProperty(BlockChest.FACING, facing.getOpposite()), 2);
        TileEntity tile = world.getTileEntity(chest);
        if (tile instanceof TileEntityChest) ((TileEntityChest) tile).setLootTable(LOOT, rand.nextLong());
    }

    // A shallow one-block-deep fissure running outward from the rim
    private void crack(World world, Random rand, BlockPos center, double start, int end) {
        double angle = rand.nextDouble() * Math.PI * 2;
        double distance = start;
        double limit = Math.min(end, REACH - 1);
        while (distance <= limit) {
            angle += (rand.nextDouble() - 0.5) * 0.6;
            BlockPos column = center.add((int) Math.round(Math.cos(angle) * distance), 0,
                    (int) Math.round(Math.sin(angle) * distance));
            int surface = surfaceAt(world, column);
            if (surface < 0) return;
            BlockPos top = new BlockPos(column.getX(), surface, column.getZ());
            if (world.getBlockState(top.down()).getMaterial().isSolid()) world.setBlockState(top, AIR, 2);
            distance += 1;
            if (rand.nextInt(5) == 0) return;
        }
    }

    private boolean carvable(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        return !state.getMaterial().isLiquid() && !state.getBlock().hasTileEntity(state)
                && state.getBlock() != Blocks.BEDROCK;
    }

    private int surfaceAt(World world, BlockPos column) {
        if (!DEAD_SEA.equals(world.getBiome(column).getRegistryName())) return -1;
        int y = world.getHeight(column.getX(), column.getZ()) - 1;
        if (y < world.getSeaLevel()) return -1;
        return world.getBlockState(new BlockPos(column.getX(), y, column.getZ())).getBlock() == ModBlocks.black_sand ? y : -1;
    }

    private static final class Hole {
        final Shape shape;
        final int depth;
        final int pool;
        final double top;
        final double widest;
        final double wobble;
        final double phase;

        Hole(Shape shape, Random rand) {
            this.shape = shape;
            this.phase = rand.nextDouble() * Math.PI * 2;
            switch (shape) {
                case BELL:
                    // Narrow mouth, wide flooded chamber below it
                    top = 1.5 + rand.nextDouble();
                    widest = top + 2.0 + rand.nextDouble() * 0.5;
                    depth = 10 + rand.nextInt(5);
                    pool = 2 + rand.nextInt(2);
                    wobble = 0.12;
                    break;
                case TERRACED:
                    // An older hole whose sides have slumped into steps you can climb
                    top = 3.5 + rand.nextDouble();
                    widest = top;
                    depth = 7 + rand.nextInt(4);
                    pool = depth / 2;
                    wobble = 0.1;
                    break;
                case FRESH:
                    // A recent collapse: straight walls and its own roof lying at the bottom
                    top = 2.0 + rand.nextDouble();
                    widest = top + 0.5;
                    depth = 8 + rand.nextInt(5);
                    pool = 0;
                    wobble = 0.18;
                    break;
                default:
                    top = 1.0 + rand.nextDouble() * 0.5;
                    widest = top;
                    depth = 3 + rand.nextInt(4);
                    pool = rand.nextInt(3) == 0 ? 1 : 0;
                    wobble = 0;
                    break;
            }
        }

        double radius(int depthBelowSurface) {
            int t = Math.max(0, depthBelowSurface);
            switch (shape) {
                case BELL:
                    if (t <= NECK) return top;
                    double progress = (double) (t - NECK) / (depth - NECK);
                    return top + (widest - top) * Math.sin(progress * Math.PI * 0.75);
                case TERRACED:
                    return Math.max(1.5, top - t / 2);
                case FRESH:
                    return t >= depth - 1 ? widest : top;
                default:
                    return top;
            }
        }

        double wobble(int dx, int dz) {
            return 1 + wobble * Math.sin(3 * Math.atan2(dz, dx) + phase);
        }

        int reach() {
            return (int) Math.ceil(Math.max(top, widest) * (1 + wobble));
        }
    }
}
