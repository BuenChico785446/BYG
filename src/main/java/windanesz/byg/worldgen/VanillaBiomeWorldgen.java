package windanesz.byg.worldgen;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import windanesz.byg.Config;
import windanesz.byg.blocks.BlockIvy;
import windanesz.byg.registry.ModBlocks;

import javax.annotation.Nullable;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Function;

public final class VanillaBiomeWorldgen {
    private static final Group[] GROUPS = {
            new Group(settings -> settings.swamps, VanillaBiomeWorldgen::decorateSwamp),
            new Group(settings -> settings.rivers, area -> plantShore(area, 24)),
            new Group(settings -> settings.plains, VanillaBiomeWorldgen::decoratePlains),
            new Group(settings -> settings.flowerForest, VanillaBiomeWorldgen::decorateFlowerForest),
            new Group(settings -> settings.forests, VanillaBiomeWorldgen::decorateForest),
            new Group(settings -> settings.birchForests, VanillaBiomeWorldgen::decorateBirchForest),
            new Group(settings -> settings.roofedForests, VanillaBiomeWorldgen::decorateRoofedForest),
            new Group(settings -> settings.taigas, VanillaBiomeWorldgen::decorateTaiga),
            new Group(settings -> settings.snowy, VanillaBiomeWorldgen::decorateSnowy),
            new Group(settings -> settings.mountains, VanillaBiomeWorldgen::decorateMountains),
            new Group(settings -> settings.savannas, VanillaBiomeWorldgen::decorateSavanna),
            new Group(settings -> settings.mesas, VanillaBiomeWorldgen::decorateMesa),
            new Group(settings -> settings.deserts, VanillaBiomeWorldgen::decorateDesert),
            new Group(settings -> settings.jungles, VanillaBiomeWorldgen::decorateJungle)
    };

    // No biome list on these: the group's configured biomes decide where they go
    private static final TemplateWorldgenHelper.Config LILYPAD = template(250000, "lilypad", 0,
            TemplateWorldgenHelper.HeightScan.AIR_ONLY, Blocks.WATER);
    private static final TemplateWorldgenHelper.Config CATTAIL = template(150000, "cattail", 0,
            TemplateWorldgenHelper.HeightScan.REPLACEABLE, Blocks.GRASS);
    private static final TemplateWorldgenHelper.Config REEDS = template(150000, "reeds", 0,
            TemplateWorldgenHelper.HeightScan.REPLACEABLE, Blocks.GRASS);
    private static final TemplateWorldgenHelper.Config CLOVER = template(100000, "plant_clover", 0,
            TemplateWorldgenHelper.HeightScan.REPLACEABLE, Blocks.GRASS);
    private static final TemplateWorldgenHelper.Config LEAF_PILE = template(200000, "leaf", 0,
            TemplateWorldgenHelper.HeightScan.REPLACEABLE, Blocks.GRASS);
    private static final TemplateWorldgenHelper.Config DEAD_LEAF_PILE = template(150000, "deadleaf", 0,
            TemplateWorldgenHelper.HeightScan.REPLACEABLE, Blocks.GRASS);
    private static final TemplateWorldgenHelper.Config BOULDER = template(50000, "boulder1", 0,
            TemplateWorldgenHelper.HeightScan.REPLACEABLE, Blocks.GRASS);
    private static final TemplateWorldgenHelper.Config[] PETAL_PATCHES = new TemplateWorldgenHelper.Config[9];

    static {
        for (int i = 0; i < PETAL_PATCHES.length; i++) {
            PETAL_PATCHES[i] = template(30000, "flower" + (i + 1), 1, TemplateWorldgenHelper.HeightScan.REPLACEABLE, Blocks.GRASS);
        }
    }

    private VanillaBiomeWorldgen() {
    }

    public static void generate(Random random, int chunkX, int chunkZ, World world, int dimID) {
        if (world.isRemote || !Config.isFeatureDimension(dimID)) {
            return;
        }
        Config.VanillaBiomeSettings settings = Config.getVanillaBiomeSettings();
        if (!settings.enabled) {
            return;
        }
        ResourceLocation biomeId = Biome.REGISTRY.getNameForObject(world.getBiome(new BlockPos(chunkX, 128, chunkZ)));
        if (biomeId == null) {
            return;
        }
        for (Group group : GROUPS) {
            Config.VanillaFeatureGroup groupSettings = group.settings.apply(settings);
            if (groupSettings.enabled && groupSettings.density > 0.0D && BygWorldGenerator.biomeListMatches(biomeId, groupSettings.biomes)) {
                group.decorator.accept(new Area(random, world, chunkX, chunkZ, dimID, biomeId, groupSettings.density));
            }
        }
    }

    private static void decorateSwamp(Area area) {
        area.flower(ModBlocks.peach_leather_flower, 1);
        area.flower(ModBlocks.violet_leather_flower, 1);
        area.flower(ModBlocks.pink_orchid, 2);
        area.flower(ModBlocks.purple_orchid, 2);
        area.flower(ModBlocks.red_orchid, 3);
        plantShore(area, 80);
        area.template(LILYPAD);
        area.template(CATTAIL);
        area.template(REEDS);
        floatBlanketWeed(area, 0.25D);
    }

    private static void decoratePlains(Area area) {
        area.flower(ModBlocks.angelica, 2);
        area.flower(ModBlocks.delphinium, 2);
        area.flower(ModBlocks.orange_daisy, 2);
        area.flower(ModBlocks.red_corn_flower, 2);
        area.flower(ModBlocks.rose, 2);
        area.flower(ModBlocks.white_sage, 2);
        area.template(CLOVER);
    }

    private static void decorateFlowerForest(Area area) {
        Block[] flowers = {ModBlocks.rose, ModBlocks.azalea, ModBlocks.delphinium, ModBlocks.angelica, ModBlocks.orange_daisy,
                ModBlocks.pink_allium, ModBlocks.white_anemone, ModBlocks.pink_anemone, ModBlocks.lollipop_flower,
                ModBlocks.bluesage, ModBlocks.iris, ModBlocks.pink_daffodil};
        for (Block flower : flowers) {
            area.flower(flower, 1);
        }
        for (TemplateWorldgenHelper.Config patch : PETAL_PATCHES) {
            area.template(patch);
        }
    }

    private static void decorateForest(Area area) {
        area.flower(ModBlocks.azalea, 1);
        area.flower(ModBlocks.rose, 2);
        area.flower(ModBlocks.salal_bush, 2);
        area.flower(ModBlocks.wild_strawberry, 1);
        area.template(LEAF_PILE);
    }

    private static void decorateBirchForest(Area area) {
        area.flower(ModBlocks.pink_anemone, 2);
        area.flower(ModBlocks.purple_sage, 2);
        BygWorldGenerator.placeBirchShelfFungi(area.random, area.x, area.z, area.world, area.clusterCount(4));
        BygWorldGenerator.placeFallenBirchLogs(area.random, area.x, area.z, area.world, area.clusterCount(0.5D));
    }

    private static void decorateRoofedForest(Area area) {
        plantPatches(area, ModBlocks.black_rose, 0.5D, false);
        plantPatches(area, ModBlocks.weeping_milk_cap, 2, true);
        plantPatches(area, ModBlocks.black_puff, 2, true);
    }

    private static void decorateTaiga(Area area) {
        area.flower(ModBlocks.blueberry_bush, 2);
        area.flower(ModBlocks.crocus, 2);
        area.flower(ModBlocks.iris, 2);
        area.flower(ModBlocks.purple_sage, 2);
        area.template(DEAD_LEAF_PILE);
    }

    private static void decorateSnowy(Area area) {
        plantPatches(area, ModBlocks.cyan_rose, 0.3D, false);
        plantPatches(area, ModBlocks.snowdrops, 0.3D, false);
        plantPatches(area, ModBlocks.winter_scilla, 0.3D, false);
        plantPatches(area, ModBlocks.winter_cyclamen, 0.3D, false);
        plantPatches(area, ModBlocks.winter_succulent, 0.3D, false);
    }

    private static void decorateMountains(Area area) {
        if (Config.isWorldgenFeatureEnabled("stone_pebbles")) {
            BygWorldGenerator.placeGroundBlocks(area.random, area.x, area.z, area.world, ModBlocks.stone_pebbles, area.clusterCount(4), true);
        }
        if (Config.isWorldgenFeatureEnabled("stone_spike")) {
            BygWorldGenerator.placeGroundBlocks(area.random, area.x, area.z, area.world, ModBlocks.stone_spike, area.clusterCount(1.0D / 3.0D), false);
        }
        area.template(BOULDER);
        area.flower(ModBlocks.alpine_bellflower, 2);
        area.flower(ModBlocks.crocus, 2);
    }

    private static void decorateSavanna(Area area) {
        area.flower(ModBlocks.horseweed, 2);
        area.flower(ModBlocks.california_poppy, 2);
        area.flower(ModBlocks.prairie_grass, 4);
    }

    private static void decorateMesa(Area area) {
        if (Config.isWorldgenFeatureEnabled("dead_grass")) {
            plantPatches(area, ModBlocks.dead_grass, 1, false);
        }
        if (Config.isWorldgenFeatureEnabled("short_dead_grass")) {
            plantPatches(area, ModBlocks.short_dead_grass, 1, false);
        }
        if (Config.isWorldgenFeatureEnabled("mini_cactus")) {
            plantPatches(area, ModBlocks.mini_cactus, 0.5D, false);
        }
        if (Config.isWorldgenFeatureEnabled("prickly_pear")) {
            plantPatches(area, ModBlocks.prickly_pear, 0.5D, false);
        }
    }

    private static void decorateDesert(Area area) {
        if (Config.isWorldgenFeatureEnabled("golden_spined_cactus")) {
            plantPatches(area, ModBlocks.golden_spined_cactus, 0.2D, false);
        }
        if (Config.isWorldgenFeatureEnabled("mini_cactus")) {
            plantPatches(area, ModBlocks.mini_cactus, 0.2D, false);
        }
        if (Config.isWorldgenFeatureEnabled("prickly_pear")) {
            plantPatches(area, ModBlocks.prickly_pear, 0.2D, false);
        }
    }

    private static void decorateJungle(Area area) {
        area.flower(ModBlocks.begonia, 2);
        area.flower(ModBlocks.bistort, 1);
        area.flower(ModBlocks.guzmania, 2);
        area.flower(ModBlocks.incan_lily, 2);
        area.flower(ModBlocks.lazarus_bell_flower, 2);
        area.flower(ModBlocks.protea_flower, 1);
        area.flower(ModBlocks.richea, 1);
        area.flower(ModBlocks.torch_ginger, 2);
        climbIvy(area, 16);
    }

    private static void plantPatches(Area area, @Nullable Block block, double patches, boolean deepShadeOnly) {
        if (block == null) {
            return;
        }
        Random random = area.random;
        World world = area.world;
        int count = area.clusterCount(patches);
        for (int patch = 0; patch < count; patch++) {
            int centreX = area.x + random.nextInt(16);
            int centreZ = area.z + random.nextInt(16);
            int tries = 3 + random.nextInt(4);
            for (int i = 0; i < tries; i++) {
                BlockPos pos = findFloor(world, centreX + random.nextInt(4) - random.nextInt(4), centreZ + random.nextInt(4) - random.nextInt(4));
                if (pos == null) {
                    continue;
                }
                // A single snow layer is replaced, so plants can poke through in snowy biomes
                boolean free = world.isAirBlock(pos) || world.getBlockState(pos).getBlock() == Blocks.SNOW_LAYER;
                if (free && block.canPlaceBlockAt(world, pos) && (!deepShadeOnly || isDeepShade(world, pos))) {
                    world.setBlockState(pos, block.getDefaultState(), 2);
                }
            }
        }
    }

    // The open spot on the ground, dropping through canopies and the air beneath them. Null over water, trunks and huge mushrooms.
    @Nullable
    private static BlockPos findFloor(World world, int x, int z) {
        BlockPos cursor = world.getHeight(new BlockPos(x, 0, z));
        while (cursor.getY() > 1) {
            BlockPos below = cursor.down();
            IBlockState state = world.getBlockState(below);
            if (state.getMaterial().isLiquid()
                    || !world.isAirBlock(below) && !state.getBlock().isLeaves(state, world, below) && !state.getBlock().isReplaceable(world, below)) {
                break;
            }
            cursor = below;
        }
        Material ground = world.getBlockState(cursor.down()).getMaterial();
        return ground.isLiquid() || ground == Material.WOOD ? null : cursor;
    }

    // Weeping milk caps and black puffs drop at light 13 or more. Sky light reaches a spot through the
    // blocks above it and also sideways from nearby columns, losing one level per block either way.
    private static boolean isDeepShade(World world, BlockPos pos) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int needed = 3 - Math.abs(dx) - Math.abs(dz);
                if (needed > 0 && opacityAbove(world, pos.add(dx, 0, dz), needed) < needed) {
                    return false;
                }
            }
        }
        return true;
    }

    private static int opacityAbove(World world, BlockPos pos, int needed) {
        int top = world.getHeight(pos.getX(), pos.getZ());
        int total = 0;
        for (BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(pos.up());
             cursor.getY() < top && total < needed; cursor.move(EnumFacing.UP)) {
            total += world.getBlockState(cursor).getLightOpacity(world, cursor);
        }
        return total;
    }

    private static void plantShore(Area area, double attempts) {
        Block reed = ModBlocks.reed;
        Block cattails = ModBlocks.cattails;
        if (reed == null && cattails == null) {
            return;
        }
        Random random = area.random;
        World world = area.world;
        int count = area.clusterCount(attempts);
        for (int i = 0; i < count; i++) {
            BlockPos pos = world.getHeight(new BlockPos(area.x + random.nextInt(16), 0, area.z + random.nextInt(16)));
            if (!world.isAirBlock(pos)) {
                continue;
            }
            BlockPos groundPos = pos.down();
            Block ground = world.getBlockState(groundPos).getBlock();
            if ((ground != Blocks.GRASS && ground != Blocks.DIRT && ground != Blocks.SAND) || !isNearStillWater(world, groundPos)
                    || isInDryCountry(world::getBiome, pos)) {
                continue;
            }
            Block plant = cattails != null && (reed == null || random.nextInt(3) == 0) ? cattails : reed;
            world.setBlockState(pos, plant.getDefaultState(), 2);
        }
    }

    // Reeds and cattails break on their next tick unless still water lies within three blocks
    private static boolean isNearStillWater(World world, BlockPos groundPos) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (world.getBlockState(groundPos.add(dx, 0, dz)).getBlock() == Blocks.WATER) {
                    return true;
                }
            }
        }
        return false;
    }

    // Rivers are minecraft:river whatever land they cross, so look at the biomes beside the bank
    static boolean isInDryCountry(Function<BlockPos, Biome> biomeAt, BlockPos pos) {
        for (int dx = -8; dx <= 8; dx += 4) {
            for (int dz = -8; dz <= 8; dz += 4) {
                if (isDryLand(biomeAt.apply(pos.add(dx, 0, dz)))) {
                    return true;
                }
            }
        }
        return false;
    }

    static boolean isDryLand(Biome biome) {
        return BiomeDictionary.hasType(biome, BiomeDictionary.Type.SANDY)
                || BiomeDictionary.hasType(biome, BiomeDictionary.Type.HOT) && BiomeDictionary.hasType(biome, BiomeDictionary.Type.DRY);
    }

    private static void floatBlanketWeed(Area area, double patches) {
        Block weed = ModBlocks.blanket_weed;
        if (weed == null) {
            return;
        }
        Random random = area.random;
        World world = area.world;
        int count = area.clusterCount(patches);
        for (int patch = 0; patch < count; patch++) {
            int centreX = area.x + random.nextInt(16);
            int centreZ = area.z + random.nextInt(16);
            int size = 3 + random.nextInt(6);
            for (int i = 0; i < size * 2; i++) {
                BlockPos pos = findStillWaterSurface(world, centreX + random.nextInt(3) - random.nextInt(3),
                        centreZ + random.nextInt(3) - random.nextInt(3));
                if (pos != null) {
                    world.setBlockState(pos, weed.getDefaultState()
                            .withProperty(BlockHorizontal.FACING, EnumFacing.HORIZONTALS[random.nextInt(EnumFacing.HORIZONTALS.length)]), 2);
                }
            }
        }
    }

    @Nullable
    private static BlockPos findStillWaterSurface(World world, int x, int z) {
        BlockPos cursor = world.getHeight(new BlockPos(x, 0, z)).down();
        while (cursor.getY() > 1) {
            IBlockState state = world.getBlockState(cursor);
            if (!world.isAirBlock(cursor) && !state.getBlock().isLeaves(state, world, cursor) && state.getMaterial() != Material.VINE) {
                break;
            }
            cursor = cursor.down();
        }
        IBlockState surface = world.getBlockState(cursor);
        if (surface.getBlock() != Blocks.WATER || surface.getValue(BlockLiquid.LEVEL) != 0 || !world.isAirBlock(cursor.up())) {
            return null;
        }
        return cursor.up();
    }

    private static void climbIvy(Area area, double attempts) {
        if (!(ModBlocks.ivy instanceof BlockIvy)) {
            return;
        }
        Random random = area.random;
        World world = area.world;
        int count = area.clusterCount(attempts);
        for (int i = 0; i < count; i++) {
            BlockPos ground = findFloor(world, area.x + random.nextInt(16), area.z + random.nextInt(16));
            if (ground == null) {
                continue;
            }
            // The ivy model lies flat against the south face of its block when facing east, and the west face when facing up
            boolean southFace = random.nextBoolean();
            EnumFacing trunkSide = southFace ? EnumFacing.SOUTH : EnumFacing.WEST;
            BlockPos start = findSpotBesideJungleTrunk(world, ground.up(random.nextInt(3)), trunkSide);
            if (start == null) {
                continue;
            }
            IBlockState ivy = ModBlocks.ivy.getDefaultState().withProperty(BlockIvy.FACING, southFace ? EnumFacing.EAST : EnumFacing.UP);
            int height = 3 + random.nextInt(6);
            BlockPos pos = start;
            for (int step = 0; step < height && world.isAirBlock(pos) && isJungleLog(world.getBlockState(pos.offset(trunkSide))); step++) {
                world.setBlockState(pos, ivy, 2);
                pos = pos.up();
            }
        }
    }

    @Nullable
    private static BlockPos findSpotBesideJungleTrunk(World world, BlockPos centre, EnumFacing trunkSide) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos pos = centre.add(dx, 0, dz);
                if (world.isAirBlock(pos) && isJungleLog(world.getBlockState(pos.offset(trunkSide)))) {
                    return pos;
                }
            }
        }
        return null;
    }

    private static boolean isJungleLog(IBlockState state) {
        return state.getBlock() == Blocks.LOG && state.getValue(BlockOldLog.VARIANT) == BlockPlanks.EnumType.JUNGLE;
    }

    private static TemplateWorldgenHelper.Config template(int chancePerMillion, String path, int spawnYOffset,
                                                          TemplateWorldgenHelper.HeightScan heightScan, Block ground) {
        return TemplateWorldgenHelper.config(chancePerMillion, path, spawnYOffset, heightScan, new String[0],
                TemplateWorldgenHelper.block(ground.getDefaultState()));
    }

    private static int roll(Random random, double amount) {
        int whole = (int) amount;
        return whole + (random.nextDouble() < amount - whole ? 1 : 0);
    }

    private static final class Group {
        private final Function<Config.VanillaBiomeSettings, Config.VanillaFeatureGroup> settings;
        private final Consumer<Area> decorator;

        private Group(Function<Config.VanillaBiomeSettings, Config.VanillaFeatureGroup> settings, Consumer<Area> decorator) {
            this.settings = settings;
            this.decorator = decorator;
        }
    }

    private static final class Area {
        private final Random random;
        private final World world;
        // The +8 decoration-window origin, as in BygWorldGenerator
        private final int x;
        private final int z;
        private final int dimID;
        private final ResourceLocation biomeId;
        private final double density;

        private Area(Random random, World world, int x, int z, int dimID, ResourceLocation biomeId, double density) {
            this.random = random;
            this.world = world;
            this.x = x;
            this.z = z;
            this.dimID = dimID;
            this.biomeId = biomeId;
            this.density = density;
        }

        private int clusterCount(double base) {
            return Config.scaleClusterPlantAttempts(roll(random, base * density));
        }

        private void flower(@Nullable Block flower, double attempts) {
            FlowerWorldgenRegistry.scatter(random, x, z, world, flower, Config.scaleFlowerAttempts(roll(random, attempts * density)));
        }

        private void template(TemplateWorldgenHelper.Config template) {
            int calls = roll(random, density);
            for (int i = 0; i < calls; i++) {
                TemplateWorldgenHelper.generate(random, x, z, world, dimID, biomeId, template);
            }
        }
    }
}
