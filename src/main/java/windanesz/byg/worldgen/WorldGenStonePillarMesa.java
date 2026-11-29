package windanesz.byg.worldgen;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenAbstractTree;
import net.minecraft.world.gen.feature.WorldGenSavannaTree;
import net.minecraft.world.gen.feature.WorldGenerator;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class WorldGenStonePillarMesa extends WorldGenerator {

    private static final IBlockState HARDENED_CLAY = Blocks.HARDENED_CLAY.getDefaultState();
    private static final IBlockState RED_CLAY = Blocks.STAINED_HARDENED_CLAY.getStateFromMeta(14);
    private static final IBlockState ORANGE_CLAY = Blocks.STAINED_HARDENED_CLAY.getStateFromMeta(1);
    private static final IBlockState YELLOW_CLAY = Blocks.STAINED_HARDENED_CLAY.getStateFromMeta(4);
    private static final IBlockState BROWN_CLAY = Blocks.STAINED_HARDENED_CLAY.getStateFromMeta(12);
    private static final IBlockState WHITE_CLAY = Blocks.STAINED_HARDENED_CLAY.getStateFromMeta(0);
    private static final IBlockState[] SPOT_COLOURS = {RED_CLAY, RED_CLAY, BROWN_CLAY, ORANGE_CLAY};
    private static final IBlockState[] BAND_COLOURS = {RED_CLAY, RED_CLAY, ORANGE_CLAY, ORANGE_CLAY, BROWN_CLAY, YELLOW_CLAY, WHITE_CLAY};
    private static final IBlockState DIRT = Blocks.DIRT.getDefaultState();
    private static final IBlockState COARSE_DIRT = Blocks.DIRT.getStateFromMeta(1);
    private static final IBlockState GRASS = Blocks.GRASS.getDefaultState();
    private static final IBlockState AIR = Blocks.AIR.getDefaultState();

    /** The ground checks of {@link #generate}. They read only the origin column, so population can run them safely. */
    public boolean canStartAt(World world, BlockPos position) {
        BlockPos surface = findSurface(world, position);
        return surface != null && surface.getY() >= 62 && canAnchorTo(world.getBlockState(surface).getBlock());
    }

    @Override
    public boolean generate(World world, Random rand, BlockPos position) {
        BlockPos surface = findSurface(world, position);
        if (surface == null || surface.getY() < 62) {
            return false;
        }

        int sizeTierRoll = rand.nextInt(5);
        int sizeTier = sizeTierRoll == 0 ? 2 : (sizeTierRoll <= 2 ? 1 : 0);
        boolean large = sizeTier > 0;
        boolean huge = sizeTier == 2;
        boolean spire = !large && rand.nextInt(3) == 0;
        boolean grandDisc = huge && rand.nextInt(3) == 0;
        boolean grandPillar = huge && !grandDisc && rand.nextInt(3) == 0;
        boolean plateByThree = !grandDisc && !grandPillar && large && rand.nextInt(huge ? 3 : 4) == 0;
        int shaftRadius;
        int capRadiusX;
        int capRadiusZ;
        int height;
        int flareHeight;
        int capThickness;
        if (spire) {
            shaftRadius = 3 + rand.nextInt(2);
            capRadiusX = shaftRadius + 3 + rand.nextInt(3);
            capRadiusZ = shaftRadius + 3 + rand.nextInt(3);
            height = 28 + rand.nextInt(9);
            flareHeight = 4 + rand.nextInt(3);
            capThickness = 2 + rand.nextInt(2);
        } else {
            shaftRadius = grandPillar ? 9 + rand.nextInt(3) : (huge ? 7 + rand.nextInt(2) : (large ? 5 + rand.nextInt(2) : 4 + rand.nextInt(2)));
            capRadiusX = shaftRadius + (grandPillar ? 15 + rand.nextInt(6) : (huge ? 11 + rand.nextInt(5) : (large ? 8 + rand.nextInt(4) : 6 + rand.nextInt(3)))) + (plateByThree ? 3 : 0) + (grandDisc ? 4 : 0);
            capRadiusZ = shaftRadius + (grandPillar ? 14 + rand.nextInt(6) : (huge ? 10 + rand.nextInt(5) : (large ? 7 + rand.nextInt(4) : 5 + rand.nextInt(3)))) + (plateByThree ? 3 : 0) + (grandDisc ? 4 : 0);
            height = grandPillar ? 31 + rand.nextInt(8) : (huge ? 26 + rand.nextInt(8) : 21 + rand.nextInt(8));
            flareHeight = grandPillar ? 16 + rand.nextInt(5) : (huge ? 12 + rand.nextInt(4) : (large ? 9 + rand.nextInt(4) : 7 + rand.nextInt(3)));
            capThickness = (grandPillar ? 4 + rand.nextInt(2) : (huge ? 3 + rand.nextInt(2) : 2 + rand.nextInt(2))) + (grandDisc ? 1 : 0);
        }
        int embedDepth = 2 + rand.nextInt(2);
        int baseY = Math.max(5, surface.getY() - embedDepth);
        int topY = baseY + height;
        Style style = new Style(rand, spire, huge, baseY, height);
        int maxCapRadius = Math.max(capRadiusX, capRadiusZ);
        // Huge pillars never lean, which keeps every pillar inside the area DeferredStructureManager waits for.
        int clearanceRadius = maxCapRadius + 8 + Math.max(Math.abs(style.leanX), Math.abs(style.leanZ));
        BlockPos min = new BlockPos(surface.getX() - clearanceRadius, baseY - 12, surface.getZ() - clearanceRadius);
        BlockPos max = new BlockPos(surface.getX() + clearanceRadius, topY + capThickness + 12, surface.getZ() + clearanceRadius);

        if (!world.isAreaLoaded(min, max)) {
            return false;
        }
        if (!canAnchorTo(world.getBlockState(surface).getBlock())) {
            return false;
        }

        FastBlockWriter out = new FastBlockWriter(world);
        long shapeSeed = world.getSeed() ^ rand.nextLong();
        int flareStartY = topY - flareHeight;
        int stemX = surface.getX() + rand.nextInt(3) - 1;
        int stemZ = surface.getZ() + rand.nextInt(3) - 1;
        int capCenterX = stemX + style.leanX;
        int capCenterZ = stemZ + style.leanZ;
        List<SupportColumn> supports;
        if (spire) {
            supports = new ArrayList<>();
            supports.add(new SupportColumn(surface.getX(), surface.getZ(), shaftRadius, shaftRadius, 0));
        } else {
            supports = createSupportColumns(rand, large, huge, plateByThree, grandDisc, grandPillar, surface.getX(), surface.getZ(), capRadiusX, capRadiusZ, shaftRadius);
        }

        int lobeShiftX = (rand.nextBoolean() ? 1 : -1) * (capRadiusX / 4 + rand.nextInt(3));
        int lobeShiftZ = (rand.nextBoolean() ? 1 : -1) * (capRadiusZ / 4 + rand.nextInt(3));
        int lobeRadiusX = Math.max(5, capRadiusX - 2 - rand.nextInt(2));
        int lobeRadiusZ = Math.max(5, capRadiusZ - 2 - rand.nextInt(2));
        boolean domedTop = rand.nextBoolean();

        MesaLayer[] shoulderLayers = createShoulderLayers(flareStartY, topY, stemX, stemZ, shaftRadius, capRadiusX, capRadiusZ,
                lobeShiftX, lobeShiftZ, lobeRadiusX, lobeRadiusZ, grandPillar, huge, style, shapeSeed);

        // Highest layers first: the chunk relights a column's heightmap once instead of once per layer.
        for (int layer = capThickness - 1; layer >= 0; layer--) {
            float layerInset = layer == 0 ? 1.0f : 0.0f;
            fillMesaLayer(out, new MesaLayer(capCenterX, topY + layer, capCenterZ, capRadiusX - layerInset, capRadiusZ - layerInset,
                    capCenterX + lobeShiftX, capCenterZ + lobeShiftZ, lobeRadiusX - layerInset, lobeRadiusZ - layerInset, 0.18f,
                    shapeSeed + 1000L + layer * 43L), style);
        }
        for (int i = shoulderLayers.length - 1; i >= 0; i--) {
            fillMesaLayer(out, shoulderLayers[i], style);
        }
        buildSupportColumns(out, supports, baseY, topY, flareStartY, capCenterX, capCenterZ, shaftRadius, style, shapeSeed, shoulderLayers);
        sealCapUnderside(out, capCenterX, topY, capCenterZ, capRadiusX - 1.0f, capRadiusZ - 1.0f,
                capCenterX + lobeShiftX, capCenterZ + lobeShiftZ, lobeRadiusX - 1.0f, lobeRadiusZ - 1.0f, style, shapeSeed + 1400L);

        for (SupportColumn support : supports) {
            smoothBaseToGround(out, support.x, baseY + 2, support.z, support.baseRadius + 2, style, shapeSeed + support.x * 17L + support.z * 29L);
        }
        List<BlockPos> topPositions = buildTopSurface(out, capCenterX, topY + capThickness, capCenterZ, capRadiusX, capRadiusZ,
                capCenterX + lobeShiftX, capCenterZ + lobeShiftZ, lobeRadiusX, lobeRadiusZ, domedTop, shapeSeed);
        placeTrees(world, rand, topPositions, large, huge);
        return true;
    }

    private static MesaLayer[] createShoulderLayers(int startY, int topY, int stemX, int stemZ, int shaftRadius,
                                                    int capRadiusX, int capRadiusZ, int lobeShiftX, int lobeShiftZ,
                                                    int lobeRadiusX, int lobeRadiusZ, boolean grandPillar, boolean huge, Style style, long shapeSeed) {
        int height = Math.max(1, topY - startY);
        float startScale = grandPillar ? 0.62f : (huge ? 0.5f : 0.42f);
        float startLobeScale = grandPillar ? 0.72f : (huge ? 0.58f : 0.46f);
        float startRadiusX = Math.max(shaftRadius + 2.0f, capRadiusX * startScale);
        float startRadiusZ = Math.max(shaftRadius + 2.0f, capRadiusZ * startScale);
        float startLobeRadiusX = Math.max(startRadiusX - 1.0f, lobeRadiusX * startLobeScale);
        float startLobeRadiusZ = Math.max(startRadiusZ - 1.0f, lobeRadiusZ * startLobeScale);

        MesaLayer[] layers = new MesaLayer[Math.max(0, topY - startY)];
        for (int y = startY; y < topY; y++) {
            float progress = (float) (y - startY) / (float) height;
            float eased = style.profile.flare(progress);
            int capCenterX = stemX + style.leanOffset(style.leanX, y);
            int capCenterZ = stemZ + style.leanOffset(style.leanZ, y);
            float radiusX = lerpFloat(startRadiusX, capRadiusX - 1.0f, eased);
            float radiusZ = lerpFloat(startRadiusZ, capRadiusZ - 1.0f, eased);
            int lobeCenterX = capCenterX + Math.round(lobeShiftX * eased);
            int lobeCenterZ = capCenterZ + Math.round(lobeShiftZ * eased);
            float layerLobeRadiusX = lerpFloat(startLobeRadiusX, lobeRadiusX - 1.0f, eased);
            float layerLobeRadiusZ = lerpFloat(startLobeRadiusZ, lobeRadiusZ - 1.0f, eased);
            float edgeNoiseScale = y >= topY - 3 ? 0.14f : 0.08f;
            layers[y - startY] = new MesaLayer(capCenterX, y, capCenterZ, radiusX, radiusZ,
                    lobeCenterX, lobeCenterZ, layerLobeRadiusX, layerLobeRadiusZ, edgeNoiseScale,
                    shapeSeed + 820L + y * 29L);
        }
        return layers;
    }

    private void buildSupportColumns(FastBlockWriter out, List<SupportColumn> supports, int baseY, int topY, int flareStartY, int capCenterX, int capCenterZ,
                                     int shaftRadius, Style style, long shapeSeed, MesaLayer[] shoulderLayers) {
        for (int y = topY - 1; y >= baseY; y--) {
            for (SupportColumn support : supports) {
                if (y < topY - support.topYOffset) {
                    buildSupportLayer(out, y, baseY, topY, flareStartY, support, capCenterX, capCenterZ, shaftRadius, style, shapeSeed, shoulderLayers);
                }
            }
        }
    }

    private void buildSupportLayer(FastBlockWriter out, int y, int baseY, int topY, int flareStartY, SupportColumn support, int capCenterX, int capCenterZ,
                                   int shaftRadius, Style style, long shapeSeed, MesaLayer[] shoulderLayers) {
        int supportTopY = topY - support.topYOffset;
        int supportFlareStartY = support.topRadius > support.baseRadius
                ? Math.max(baseY + 3, Math.min(baseY + (supportTopY - baseY) / 3, supportTopY - 8))
                : Math.min(flareStartY, supportTopY - 3);
        boolean isFlareLayer = y >= supportFlareStartY;
        int centerX = support.x + style.leanOffset(style.leanX, y);
        int centerZ = support.z + style.leanOffset(style.leanZ, y);
        if (isFlareLayer) {
            float flareShiftProgress = (float) (y - supportFlareStartY) / (float) Math.max(1, supportTopY - supportFlareStartY);
            centerX += Math.round((capCenterX - centerX) * flareShiftProgress * 0.55f);
            centerZ += Math.round((capCenterZ - centerZ) * flareShiftProgress * 0.55f);
        }

        float heightProgress = (float) (y - baseY) / (float) Math.max(1, supportTopY - baseY - 1);
        float widenProgress = support.topRadius > support.baseRadius ? Math.max(0.0f, (heightProgress - 0.05f) / 0.95f) : 0.0f;
        float easedWiden = widenProgress * widenProgress * (3.0f - 2.0f * widenProgress);
        int radius = support.baseRadius + Math.round((support.topRadius - support.baseRadius) * easedWiden);
        if (y <= baseY + 2) {
            radius += 1;
        }
        if (isFlareLayer) {
            float flareProgress = (float) (y - supportFlareStartY) / (float) Math.max(1, supportTopY - supportFlareStartY);
            radius = Math.max(radius, support.baseRadius + Math.round((support.topRadius - support.baseRadius) * (0.2f + flareProgress * flareProgress * 0.8f)));
            radius += Math.round((shaftRadius - support.baseRadius + 2) * flareProgress * flareProgress * 0.35f);
            radius += Math.round(noiseValue(centerX, y, centerZ, shapeSeed + support.x * 13L + support.z * 19L) * 0.35f);
        }
        radius = Math.max(support.baseRadius, radius);
        if (!isFlareLayer && y > baseY + 2) {
            radius = Math.max(2, radius + style.waist(y));
        }

        int shoulderIndex = y - flareStartY;
        MesaLayer shoulder = shoulderIndex >= 0 && shoulderIndex < shoulderLayers.length ? shoulderLayers[shoulderIndex] : null;
        long discSeed = shapeSeed + y * 31L + support.x * 13L + support.z * 19L;
        if (isFlareLayer) {
            fillNoisyDisc(out, centerX, y, centerZ, radius, 0.32f, style, discSeed, shoulder);
        } else {
            fillDisc(out, centerX, y, centerZ, radius, style, discSeed, shoulder);
        }
    }

    private List<BlockPos> buildTopSurface(FastBlockWriter out, int centerX, int surfaceY, int centerZ,
                                           int capRadiusX, int capRadiusZ, int lobeCenterX, int lobeCenterZ,
                                           int lobeRadiusX, int lobeRadiusZ, boolean domedTop, long shapeSeed) {
        List<BlockPos> topPositions = new ArrayList<>();
        int maxRadiusX = Math.max(capRadiusX, lobeRadiusX);
        int maxRadiusZ = Math.max(capRadiusZ, lobeRadiusZ);

        for (int dx = -maxRadiusX - 2; dx <= maxRadiusX + 2; dx++) {
            for (int dz = -maxRadiusZ - 2; dz <= maxRadiusZ + 2; dz++) {
                int worldX = centerX + dx;
                int worldZ = centerZ + dz;
                if (!isInsideMesaTop(worldX, worldZ, centerX, centerZ, capRadiusX, capRadiusZ, lobeCenterX, lobeCenterZ, lobeRadiusX, lobeRadiusZ, surfaceY, shapeSeed)) {
                    continue;
                }

                float mainDistance = ellipseDistanceSq(worldX, worldZ, centerX, centerZ, Math.max(1.0f, capRadiusX - 4.0f), Math.max(1.0f, capRadiusZ - 4.0f));
                float lobeDistance = ellipseDistanceSq(worldX, worldZ, lobeCenterX, lobeCenterZ, Math.max(1.0f, lobeRadiusX - 3.0f), Math.max(1.0f, lobeRadiusZ - 3.0f));
                boolean fertileCore = mainDistance <= 1.0f || lobeDistance <= 1.0f;

                float topNoise = noiseValue(worldX, surfaceY + 7, worldZ, shapeSeed + 3000L);
                int rise = domedTop ? getTopRise(worldX, surfaceY, worldZ, Math.min(mainDistance, lobeDistance), shapeSeed) : 0;
                BlockPos basePos = new BlockPos(worldX, surfaceY - 1 + rise, worldZ);
                BlockPos topPos = basePos.up();

                clearAbove(out, topPos, 7);

                if (topNoise > 0.0f || (fertileCore && topNoise > -0.30f)) {
                    out.set(topPos, GRASS);
                    out.set(basePos, DIRT);
                    fillTopColumn(out, worldX, surfaceY - 1, worldZ, basePos.getY(), DIRT);
                    if (fertileCore) {
                        topPositions.add(topPos);
                    }
                } else {
                    out.set(topPos, topNoise > -0.15f ? DIRT : COARSE_DIRT);
                    out.set(basePos, COARSE_DIRT);
                    fillTopColumn(out, worldX, surfaceY - 1, worldZ, basePos.getY(), COARSE_DIRT);
                }
            }
        }

        if (topPositions.isEmpty()) {
            BlockPos fallback = new BlockPos(centerX, surfaceY, centerZ);
            out.set(fallback, GRASS);
            out.set(fallback.down(), DIRT);
            topPositions.add(fallback);
        }
        return topPositions;
    }

    private static int getTopRise(int x, int surfaceY, int z, float mesaDistance, long shapeSeed) {
        float centerWeight = Math.max(0.0f, 1.0f - mesaDistance);
        if (centerWeight <= 0.08f) {
            return 0;
        }

        float moundNoise = 0.8f + noiseValue(x, surfaceY + 11, z, shapeSeed + 5000L) * 0.4f;
        float riseStrength = centerWeight * centerWeight * (2.4f + moundNoise);
        int rise = Math.round(riseStrength);
        return Math.min(3, Math.max(0, rise));
    }

    private static void fillTopColumn(FastBlockWriter out, int x, int startY, int z, int endY, IBlockState fillState) {
        for (int y = startY; y < endY; y++) {
            out.set(x, y, z, fillState);
        }
    }

    private void smoothBaseToGround(FastBlockWriter out, int centerX, int startY, int centerZ, int radius, Style style, long shapeSeed) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                float effectiveRadius = radius + noiseValue(centerX + dx, startY, centerZ + dz, shapeSeed + 4000L);
                if (dx * dx + dz * dz > effectiveRadius * effectiveRadius) {
                    continue;
                }

                int supportStartY = startY + Math.max(0, Math.round((1.0f - ((float) (dx * dx + dz * dz) / (float) Math.max(1, radius * radius))) * 3.0f));
                fillDownToGround(out, centerX + dx, supportStartY, centerZ + dz, style, shapeSeed);
            }
        }
    }

    private static void fillDownToGround(FastBlockWriter out, int x, int startY, int z, Style style, long shapeSeed) {
        World world = out.world();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, startY, z);
        while (cursor.getY() > 1) {
            IBlockState state = world.getBlockState(cursor);
            Material material = state.getMaterial();
            if (!material.isReplaceable() && !material.isLiquid() && !state.getBlock().isLeaves(state, world, cursor)) {
                break;
            }
            out.set(cursor.getX(), cursor.getY(), cursor.getZ(), style.clay(cursor.getX(), cursor.getY(), cursor.getZ(), shapeSeed));
            cursor.move(EnumFacing.DOWN);
        }
    }

    private static void fillDisc(FastBlockWriter out, int centerX, int y, int centerZ, int radius, Style style, long shapeSeed, MesaLayer shoulder) {
        int radiusSq = radius * radius;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int worldX = centerX + dx;
                int worldZ = centerZ + dz;
                if (dx * dx + dz * dz <= radiusSq && !isCovered(shoulder, worldX, worldZ)) {
                    out.set(worldX, y, worldZ, style.clay(worldX, y, worldZ, shapeSeed));
                }
            }
        }
    }

    private static void fillNoisyDisc(FastBlockWriter out, int centerX, int y, int centerZ, int radius, float edgeNoiseScale, Style style, long shapeSeed, MesaLayer shoulder) {
        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                int worldX = centerX + dx;
                int worldZ = centerZ + dz;
                float effectiveRadius = radius + noiseValue(worldX, y, worldZ, shapeSeed) * edgeNoiseScale;
                if (dx * dx + dz * dz <= effectiveRadius * effectiveRadius && !isCovered(shoulder, worldX, worldZ)) {
                    out.set(worldX, y, worldZ, style.clay(worldX, y, worldZ, shapeSeed));
                }
            }
        }
    }

    private static boolean isCovered(MesaLayer shoulder, int x, int z) {
        return shoulder != null && shoulder.covers(x, z);
    }

    private static void fillMesaLayer(FastBlockWriter out, MesaLayer layer, Style style) {
        for (int dx = -layer.extentX; dx <= layer.extentX; dx++) {
            for (int dz = -layer.extentZ; dz <= layer.extentZ; dz++) {
                int worldX = layer.centerX + dx;
                int worldZ = layer.centerZ + dz;
                if (layer.isInside(worldX, worldZ)) {
                    out.set(worldX, layer.y, worldZ, style.clay(worldX, layer.y, worldZ, layer.shapeSeed));
                }
            }
        }
    }

    private static void sealCapUnderside(FastBlockWriter out, int centerX, int y, int centerZ, float radiusX, float radiusZ,
                                         int lobeCenterX, int lobeCenterZ, float lobeRadiusX, float lobeRadiusZ, Style style, long shapeSeed) {
        int maxRadiusX = Math.max(Math.round(radiusX), Math.round(lobeRadiusX));
        int maxRadiusZ = Math.max(Math.round(radiusZ), Math.round(lobeRadiusZ));
        for (int dx = -maxRadiusX - 1; dx <= maxRadiusX + 1; dx++) {
            for (int dz = -maxRadiusZ - 1; dz <= maxRadiusZ + 1; dz++) {
                int worldX = centerX + dx;
                int worldZ = centerZ + dz;
                if (!isInsideMesaTop(worldX, worldZ, centerX, centerZ, radiusX, radiusZ, lobeCenterX, lobeCenterZ, lobeRadiusX, lobeRadiusZ, y, shapeSeed, 0.08f)) {
                    continue;
                }

                World world = out.world();
                BlockPos capPos = new BlockPos(worldX, y, worldZ);
                if (world.isAirBlock(capPos)) {
                    continue;
                }

                int gapDepth = 0;
                BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(worldX, y - 1, worldZ);
                while (cursor.getY() > 1 && gapDepth < 6 && world.isAirBlock(cursor)) {
                    gapDepth++;
                    cursor.move(EnumFacing.DOWN);
                }

                if (gapDepth > 0 && !world.isAirBlock(cursor)) {
                    for (int fillY = y - 1; fillY > y - 1 - gapDepth; fillY--) {
                        out.set(worldX, fillY, worldZ, style.clay(worldX, fillY, worldZ, shapeSeed + fillY * 23L));
                    }
                }
            }
        }
    }

    private static boolean isInsideMesaTop(int x, int z, int centerX, int centerZ, float radiusX, float radiusZ,
                                           int lobeCenterX, int lobeCenterZ, float lobeRadiusX, float lobeRadiusZ,
                                           int y, long shapeSeed) {
        return isInsideMesaTop(x, z, centerX, centerZ, radiusX, radiusZ, lobeCenterX, lobeCenterZ, lobeRadiusX, lobeRadiusZ, y, shapeSeed, 0.12f);
    }

    private static boolean isInsideMesaTop(int x, int z, int centerX, int centerZ, float radiusX, float radiusZ,
                                           int lobeCenterX, int lobeCenterZ, float lobeRadiusX, float lobeRadiusZ,
                                           int y, long shapeSeed, float edgeNoiseScale) {
        float mainDistance = ellipseDistanceSq(x, z, centerX, centerZ, radiusX, radiusZ);
        float lobeDistance = ellipseDistanceSq(x, z, lobeCenterX, lobeCenterZ, lobeRadiusX, lobeRadiusZ);
        float edgeNoise = noiseValue(x, y, z, shapeSeed) * edgeNoiseScale;
        return mainDistance <= 1.0f + edgeNoise || lobeDistance <= 1.0f + edgeNoise * 0.85f;
    }

    private static float ellipseDistanceSq(int x, int z, int centerX, int centerZ, float radiusX, float radiusZ) {
        float nx = (x - centerX) / Math.max(1.0f, radiusX);
        float nz = (z - centerZ) / Math.max(1.0f, radiusZ);
        return nx * nx + nz * nz;
    }

    private static float noiseValue(int x, int y, int z, long seed) {
        long hash = seed;
        hash ^= (long) x * 341873128712L;
        hash ^= (long) y * 132897987541L;
        hash ^= (long) z * 42317861L;
        hash = hash * hash * 42317861L + hash * 11L;
        return ((hash >>> 16) & 1023L) / 511.5f - 1.0f;
    }

    private static float lerpFloat(float start, float end, float progress) {
        return start + (end - start) * progress;
    }

    private static BlockPos findSurface(World world, BlockPos origin) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(origin.getX(), world.getHeight(origin).getY(), origin.getZ());
        while (cursor.getY() > 1) {
            IBlockState state = world.getBlockState(cursor);
            Material material = state.getMaterial();
            if (!material.isReplaceable() && !material.isLiquid()) {
                return cursor.toImmutable();
            }
            cursor.move(EnumFacing.DOWN);
        }
        return null;
    }

    private static boolean canAnchorTo(Block block) {
        return block == Blocks.STONE
                || block == Blocks.HARDENED_CLAY
                || block == Blocks.STAINED_HARDENED_CLAY
                || block == Blocks.SANDSTONE
                || block == Blocks.RED_SANDSTONE
                || block == Blocks.SAND;
    }

    private static void clearAbove(FastBlockWriter out, BlockPos start, int height) {
        World world = out.world();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(start);
        for (int i = 0; i < height; i++) {
            IBlockState state = out.get(cursor.getX(), cursor.getY(), cursor.getZ());
            Block block = state.getBlock();
            if (!block.isAir(state, world, cursor)
                    && (state.getMaterial().isReplaceable() || state.getMaterial().isLiquid() || block.isLeaves(state, world, cursor))) {
                out.set(cursor, AIR);
            }
            cursor.move(EnumFacing.UP);
        }
    }

    private static void placeTrees(World world, Random rand, List<BlockPos> topPositions, boolean large, boolean huge) {
        if (rand.nextInt(huge ? 5 : (large ? 4 : 3)) == 0) {
            return;
        }

        int targetTrees = huge ? 3 + rand.nextInt(3) : (large ? 2 + rand.nextInt(3) : 1 + rand.nextInt(2));
        int attempts = huge ? 28 : (large ? 18 : 10);
        List<BlockPos> placed = new ArrayList<>();

        for (int i = 0; i < attempts && placed.size() < targetTrees; i++) {
            BlockPos candidate = topPositions.get(rand.nextInt(topPositions.size()));
            if (!hasTreeSpacing(candidate, placed, large ? 5 : 6)) {
                continue;
            }

            BlockPos treePos = candidate.up();
            WorldGenAbstractTree tree = new WorldGenSavannaTree(false);
            tree.setDecorationDefaults();
            if (tree.generate(world, rand, treePos)) {
                placed.add(treePos);
            }
        }
    }

    private static boolean hasTreeSpacing(BlockPos candidate, List<BlockPos> placed, int minDistance) {
        for (BlockPos existing : placed) {
            int dx = candidate.getX() - existing.getX();
            int dz = candidate.getZ() - existing.getZ();
            if (dx * dx + dz * dz < minDistance * minDistance) {
                return false;
            }
        }
        return true;
    }

    private static List<SupportColumn> createSupportColumns(Random rand, boolean large, boolean huge, boolean plateByThree, boolean grandDisc, boolean grandPillar, int centerX, int centerZ, int capRadiusX, int capRadiusZ, int shaftRadius) {
        List<SupportColumn> supports = new ArrayList<>();
        if (grandPillar) {
            int topRadius = Math.max(shaftRadius + 8, Math.min(capRadiusX, capRadiusZ) / 2 + 3);
            supports.add(new SupportColumn(centerX, centerZ, shaftRadius, topRadius, 0));
            return supports;
        }

        if (grandDisc) {
            int supportRadius = Math.max(4, shaftRadius - 1);
            int offsetX = Math.max(6, capRadiusX / 2);
            int offsetZ = Math.max(6, capRadiusZ / 2);
            int centerTopRadius = Math.max(shaftRadius + 6, Math.min(capRadiusX, capRadiusZ) / 2);
            int outerTopRadius = Math.max(supportRadius + 8, Math.min(capRadiusX, capRadiusZ) - 1);
            supports.add(new SupportColumn(centerX, centerZ, shaftRadius, centerTopRadius, 0));
            supports.add(new SupportColumn(centerX - offsetX, centerZ, supportRadius, outerTopRadius, 1 + rand.nextInt(2)));
            supports.add(new SupportColumn(centerX + offsetX, centerZ, supportRadius, outerTopRadius, 1 + rand.nextInt(2)));
            supports.add(new SupportColumn(centerX, centerZ - offsetZ, supportRadius, outerTopRadius, 1 + rand.nextInt(2)));
            supports.add(new SupportColumn(centerX, centerZ + offsetZ, supportRadius, outerTopRadius, 1 + rand.nextInt(2)));
            return supports;
        }

        if (plateByThree) {
            int supportRadius = Math.max(3, shaftRadius - 1);
            int offsetX = Math.max(4, capRadiusX / 2);
            int offsetZ = Math.max(4, capRadiusZ / 2);
            int topRadius = Math.max(supportRadius + 7, Math.min(capRadiusX, capRadiusZ) - 1);
            supports.add(new SupportColumn(centerX - offsetX, centerZ - offsetZ / 2, supportRadius, topRadius, 1 + rand.nextInt(2)));
            supports.add(new SupportColumn(centerX + offsetX, centerZ - offsetZ / 2, supportRadius, topRadius, 1 + rand.nextInt(2)));
            supports.add(new SupportColumn(centerX, centerZ + offsetZ, supportRadius, topRadius, 1 + rand.nextInt(2)));
            return supports;
        }

        int centerTopRadius = huge ? shaftRadius + 5 : (large && rand.nextInt(4) == 0 ? shaftRadius + 3 : shaftRadius);
        supports.add(new SupportColumn(centerX, centerZ, shaftRadius, centerTopRadius, 0));

        int extraSupports = huge ? 2 + rand.nextInt(2) : (large ? 1 + rand.nextInt(2) : (rand.nextInt(3) == 0 ? 1 : 0));
        for (int i = 0; i < extraSupports; i++) {
            int offsetX = (rand.nextBoolean() ? 1 : -1) * (capRadiusX / 3 + rand.nextInt(Math.max(2, capRadiusX / 3)));
            int offsetZ = (rand.nextBoolean() ? 1 : -1) * (capRadiusZ / 3 + rand.nextInt(Math.max(2, capRadiusZ / 3)));
            int radius = Math.max(huge ? 4 : 3, shaftRadius - 1 - rand.nextInt(huge ? 1 : 2));
            int topYOffset = 1 + rand.nextInt(huge ? 3 : 4);
            int topRadius = large && rand.nextInt(3) == 0
                    ? Math.max(radius + (huge ? 6 + rand.nextInt(3) : 4 + rand.nextInt(2)), Math.min(capRadiusX, capRadiusZ) / 3)
                    : radius;
            supports.add(new SupportColumn(centerX + offsetX, centerZ + offsetZ, radius, topRadius, topYOffset));
        }
        return supports;
    }

    private static final class MesaLayer {
        private final int centerX;
        private final int y;
        private final int centerZ;
        private final float radiusX;
        private final float radiusZ;
        private final int lobeCenterX;
        private final int lobeCenterZ;
        private final float lobeRadiusX;
        private final float lobeRadiusZ;
        private final float edgeNoiseScale;
        private final long shapeSeed;
        private final int extentX;
        private final int extentZ;

        private MesaLayer(int centerX, int y, int centerZ, float radiusX, float radiusZ,
                          int lobeCenterX, int lobeCenterZ, float lobeRadiusX, float lobeRadiusZ,
                          float edgeNoiseScale, long shapeSeed) {
            this.centerX = centerX;
            this.y = y;
            this.centerZ = centerZ;
            this.radiusX = radiusX;
            this.radiusZ = radiusZ;
            this.lobeCenterX = lobeCenterX;
            this.lobeCenterZ = lobeCenterZ;
            this.lobeRadiusX = lobeRadiusX;
            this.lobeRadiusZ = lobeRadiusZ;
            this.edgeNoiseScale = edgeNoiseScale;
            this.shapeSeed = shapeSeed;
            this.extentX = Math.max(Math.round(radiusX), Math.round(lobeRadiusX)) + 2;
            this.extentZ = Math.max(Math.round(radiusZ), Math.round(lobeRadiusZ)) + 2;
        }

        private boolean isInside(int x, int z) {
            return isInsideMesaTop(x, z, centerX, centerZ, radiusX, radiusZ, lobeCenterX, lobeCenterZ, lobeRadiusX, lobeRadiusZ, y, shapeSeed + 700L, edgeNoiseScale);
        }

        private boolean covers(int x, int z) {
            return Math.abs(x - centerX) <= extentX && Math.abs(z - centerZ) <= extentZ && isInside(x, z);
        }
    }

    private enum Profile {
        SMOOTH, UMBRELLA, FUNNEL, TERRACED;

        private float flare(float progress) {
            switch (this) {
                case UMBRELLA:
                    return progress * progress * progress;
                case FUNNEL:
                    return progress;
                case TERRACED:
                    return Math.min(1.0f, (float) Math.floor(progress * 4.0f) / 3.0f);
                default:
                    return progress * progress * (3.0f - 2.0f * progress);
            }
        }
    }

    private static final class Style {
        private final Profile profile;
        private final int leanX;
        private final int leanZ;
        private final int baseY;
        private final int height;
        private final float waistAmplitude;
        private final float waistFrequency;
        private final float waistPhase;
        @Nullable
        private final IBlockState[] bands;
        private final long bandSeed;
        private final IBlockState spotState;
        private final float spotThreshold;

        private Style(Random rand, boolean spire, boolean huge, int baseY, int height) {
            this.baseY = baseY;
            this.height = Math.max(1, height);
            this.profile = Profile.values()[rand.nextInt(Profile.values().length)];

            if (!huge && rand.nextInt(spire ? 2 : 3) == 0) {
                int magnitude = spire ? 1 + rand.nextInt(3) : 2 + rand.nextInt(4);
                float angle = rand.nextFloat() * (float) (Math.PI * 2.0);
                this.leanX = Math.round(MathHelper.cos(angle) * magnitude);
                this.leanZ = Math.round(MathHelper.sin(angle) * magnitude);
            } else {
                this.leanX = 0;
                this.leanZ = 0;
            }

            this.waistAmplitude = spire ? 1.0f + rand.nextFloat() * 0.6f : (rand.nextInt(3) == 0 ? 1.0f : 0.0f);
            this.waistFrequency = (float) (Math.PI * 2.0) / (5 + rand.nextInt(5));
            this.waistPhase = rand.nextFloat() * (float) (Math.PI * 2.0);

            this.spotState = SPOT_COLOURS[rand.nextInt(SPOT_COLOURS.length)];
            float spotThreshold = -0.4f - rand.nextFloat() * 0.35f;
            if (rand.nextBoolean()) {
                IBlockState firstColour = BAND_COLOURS[rand.nextInt(BAND_COLOURS.length)];
                IBlockState secondColour = BAND_COLOURS[rand.nextInt(BAND_COLOURS.length)];
                List<IBlockState> sequence = new ArrayList<>();
                int stripes = 3 + rand.nextInt(3);
                for (int i = 0; i < stripes; i++) {
                    addBand(sequence, HARDENED_CLAY, 2 + rand.nextInt(3));
                    addBand(sequence, rand.nextBoolean() ? firstColour : secondColour, 1 + rand.nextInt(2));
                }
                this.bands = sequence.toArray(new IBlockState[0]);
                spotThreshold -= 0.25f;
            } else {
                this.bands = null;
            }
            this.spotThreshold = spotThreshold;
            this.bandSeed = rand.nextLong();
        }

        private static void addBand(List<IBlockState> sequence, IBlockState state, int thickness) {
            for (int i = 0; i < thickness; i++) {
                sequence.add(state);
            }
        }

        private int leanOffset(int lean, int y) {
            return Math.round(lean * MathHelper.clamp((float) (y - baseY) / height, 0.0f, 1.0f));
        }

        private int waist(int y) {
            return Math.round(waistAmplitude * MathHelper.sin(y * waistFrequency + waistPhase));
        }

        private IBlockState clay(int x, int y, int z, long seed) {
            IBlockState state = HARDENED_CLAY;
            if (bands != null) {
                // Coarse 4x4 noise lifts patches of a band by one block so the strata aren't ruler-straight.
                int wobble = noiseValue(x >> 2, 0, z >> 2, bandSeed) > 0.4f ? 1 : 0;
                state = bands[Math.floorMod(y + wobble, bands.length)];
            }
            if (state == HARDENED_CLAY && noiseValue(x, y / 2, z, seed) < spotThreshold) {
                return spotState;
            }
            return state;
        }
    }

    private static final class SupportColumn {
        private final int x;
        private final int z;
        private final int baseRadius;
        private final int topRadius;
        private final int topYOffset;

        private SupportColumn(int x, int z, int baseRadius, int topRadius, int topYOffset) {
            this.x = x;
            this.z = z;
            this.baseRadius = baseRadius;
            this.topRadius = topRadius;
            this.topYOffset = topYOffset;
        }
    }
}

