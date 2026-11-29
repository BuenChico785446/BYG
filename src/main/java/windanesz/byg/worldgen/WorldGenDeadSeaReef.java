package windanesz.byg.worldgen;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenerator;
import windanesz.byg.compat.OceanicExpanseCompat;
import windanesz.byg.registry.ModBlocks;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

// A patch of Oceanic Expanse's bleached coral on the seabed. Reaches at most 5 blocks from its centre.
public class WorldGenDeadSeaReef extends WorldGenerator {
    private static final ResourceLocation DEAD_SEA = new ResourceLocation("byg", "byg_dead_sea");

    @Override
    public boolean generate(World world, Random rand, BlockPos center) {
        if (findFloor(world, center) < 0) return false;
        int radius = 3 + rand.nextInt(2);
        // Coral stays two blocks under the surface so it never pokes out of the water
        int ceiling = world.getSeaLevel() - 2;
        List<BlockPos> stackTops = new ArrayList<>();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > radius + 0.5) continue;
                int floor = findFloor(world, center.add(dx, 0, dz));
                if (floor < 0) continue;

                // Denser and taller towards the middle of the patch
                float density = (float) (1 - distance / (radius + 1));
                float roll = rand.nextFloat();
                if (roll < 0.55f * density) {
                    int height = 1 + rand.nextInt(1 + Math.round(2 * density));
                    BlockPos top = null;
                    for (int y = floor; y < floor + height && y < ceiling; y++) {
                        BlockPos pos = new BlockPos(center.getX() + dx, y, center.getZ() + dz);
                        if (!place(world, pos, OceanicExpanseCompat.randomDeadCoralBlock(rand))) break;
                        top = pos;
                    }
                    if (top != null) stackTops.add(top);
                } else if (roll < 0.55f * density + 0.2f) {
                    place(world, new BlockPos(center.getX() + dx, floor, center.getZ() + dz),
                            OceanicExpanseCompat.randomDeadCoral(rand));
                }
            }
        }

        for (BlockPos top : stackTops) {
            if (top.getY() + 1 < ceiling) {
                if (rand.nextInt(3) == 0) {
                    place(world, top.up(), OceanicExpanseCompat.randomDeadCoral(rand));
                } else if (rand.nextBoolean()) {
                    place(world, top.up(), OceanicExpanseCompat.randomDeadCoralFan(rand, EnumFacing.UP));
                }
            }
            for (EnumFacing side : EnumFacing.Plane.HORIZONTAL) {
                if (rand.nextInt(5) == 0) {
                    place(world, top.offset(side), OceanicExpanseCompat.randomDeadCoralFan(rand, side));
                }
            }
        }
        return !stackTops.isEmpty();
    }

    // The y of the lowest water block in the column, or -1 if the column isn't Dead Sea water over natural ground
    private int findFloor(World world, BlockPos column) {
        BlockPos bed = new BlockPos(column.getX(), world.getSeaLevel(), column.getZ());
        if (!DEAD_SEA.equals(world.getBiome(bed).getRegistryName())) return -1;
        for (int i = 0; i < 3 && world.isAirBlock(bed); i++) bed = bed.down();
        if (world.getBlockState(bed).getBlock() != Blocks.WATER) return -1;
        while (bed.getY() > 1 && world.getBlockState(bed.down()).getBlock() == Blocks.WATER) bed = bed.down();
        Block ground = world.getBlockState(bed.down()).getBlock();
        return ground == ModBlocks.black_sand || ground == Blocks.SAND || ground == Blocks.GRAVEL
                || ground == Blocks.STONE || ground == ModBlocks.rocky_stone ? bed.getY() : -1;
    }

    private boolean place(World world, BlockPos pos, IBlockState state) {
        if (state == null || world.getBlockState(pos).getBlock() != Blocks.WATER) return false;
        world.setBlockState(pos, state, 2);
        return true;
    }
}
