package windanesz.byg.worldgen;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenerator;
import windanesz.byg.Config;
import windanesz.byg.registry.ModBlocks;

import javax.annotation.Nullable;
import java.util.Random;

// A small bed of Mineral Sand, partly buried under the black sand, either on the deep seabed or in the dry sand of the
// shore. Seabed beds may also hold Rich Mineral Sand: one block on the surface at their middle and one or two more a
// layer down. Places blocks at most 1 block from its centre; a shore bed reads 4 blocks out to find the water.
public class WorldGenDeadSeaMineralDeposit extends WorldGenerator {
    private static final ResourceLocation DEAD_SEA = new ResourceLocation("byg", "byg_dead_sea");
    private static final int MIN_DEPTH = 8;
    private static final int SHORE_REACH = 4;

    private final boolean shore;

    public WorldGenDeadSeaMineralDeposit(boolean shore) {
        this.shore = shore;
    }

    @Override
    public boolean generate(World world, Random rand, BlockPos center) {
        BlockPos middle = shore ? shoreGround(world, center) : seabedGround(world, center);
        if (middle == null) return false;
        if (shore ? !nearWater(world, middle) : world.getSeaLevel() - 1 - middle.getY() < MIN_DEPTH) return false;

        IBlockState mineral = ModBlocks.mineral_sand.getDefaultState();
        boolean placed = false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                // A plus shape, with some corners filled in on the seabed
                if (dx != 0 && dz != 0 && (shore || rand.nextBoolean())) continue;
                BlockPos ground = groundNear(world, center.add(dx, 0, dz), middle.getY());
                if (ground == null) continue;
                // Much of the surface stays black sand, so a bed shows only as specks and the rest is dug up
                if (rand.nextInt(shore ? 3 : 2) == 0) placed |= replace(world, ground, mineral, false);
                if (rand.nextBoolean()) placed |= replace(world, ground.down(), mineral, false);
            }
        }

        if (!shore && placed && rand.nextInt(100) < Config.deadSeaRichMineralPercent()) {
            IBlockState rich = ModBlocks.rich_mineral_sand.getDefaultState();
            // One block shows at the surface to mark the bed; the rest stay a layer down
            replace(world, middle, rich, true);
            int count = 1 + rand.nextInt(2);
            for (int i = 0; i < count; i++) {
                BlockPos ground = groundNear(world, center.add(rand.nextInt(3) - 1, 0, rand.nextInt(3) - 1), middle.getY());
                if (ground != null) replace(world, ground.down(), rich, true);
            }
        }
        return placed;
    }

    @Nullable
    private BlockPos groundNear(World world, BlockPos column, int y) {
        BlockPos ground = shore ? shoreGround(world, column) : seabedGround(world, column);
        return ground == null || Math.abs(ground.getY() - y) > 2 ? null : ground;
    }

    private boolean replace(World world, BlockPos pos, IBlockState state, boolean overMineral) {
        Block block = world.getBlockState(pos).getBlock();
        if (block == ModBlocks.black_sand || overMineral && block == ModBlocks.mineral_sand) {
            world.setBlockState(pos, state, 2);
            return true;
        }
        return false;
    }

    // The top sand block under Dead Sea water, or null
    @Nullable
    private BlockPos seabedGround(World world, BlockPos column) {
        BlockPos bed = new BlockPos(column.getX(), world.getSeaLevel(), column.getZ());
        if (!isDeadSea(world, bed)) return null;
        for (int i = 0; i < 3 && world.isAirBlock(bed); i++) bed = bed.down();
        if (world.getBlockState(bed).getBlock() != Blocks.WATER) return null;
        while (bed.getY() > 1 && world.getBlockState(bed.down()).getBlock() == Blocks.WATER) bed = bed.down();
        return isSand(world, bed.down()) ? bed.down() : null;
    }

    // The top sand block of a dry Dead Sea column at most a few blocks above the water, or null
    @Nullable
    private BlockPos shoreGround(World world, BlockPos column) {
        BlockPos top = world.getHeight(column).down();
        int seaLevel = world.getSeaLevel();
        if (top.getY() < seaLevel - 1 || top.getY() > seaLevel + 3 || !isDeadSea(world, top)) return null;
        return isSand(world, top) && world.isAirBlock(top.up()) ? top : null;
    }

    private boolean nearWater(World world, BlockPos ground) {
        int waterY = world.getSeaLevel() - 1;
        for (int dx = -SHORE_REACH; dx <= SHORE_REACH; dx += 2) {
            for (int dz = -SHORE_REACH; dz <= SHORE_REACH; dz += 2) {
                if (world.getBlockState(new BlockPos(ground.getX() + dx, waterY, ground.getZ() + dz)).getBlock() == Blocks.WATER) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isDeadSea(World world, BlockPos pos) {
        return DEAD_SEA.equals(world.getBiome(pos).getRegistryName());
    }

    private boolean isSand(World world, BlockPos pos) {
        Block block = world.getBlockState(pos).getBlock();
        return block == ModBlocks.black_sand || block == ModBlocks.mineral_sand;
    }
}
