package windanesz.byg.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.event.FMLInterModComms;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.common.versioning.ComparableVersion;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.commons.io.IOUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;
import org.lwjgl.util.vector.Matrix4f;
import windanesz.byg.BiomesYouGo;
import windanesz.byg.Config;
import windanesz.byg.registry.ModBiomes;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Volumetric mist over BYG's swamp and sea biomes. After the world is drawn, the depth buffer is
 * copied into a texture and a full-screen shader marches each pixel's view ray through a slab of
 * mist shaped by a 64x64 grid of 4x4 block columns around the player: each column's biome mist
 * colour, density, haze and height, and its floor (ground or water surface).
 */
@Mod.EventBusSubscriber(modid = BiomesYouGo.MODID, value = Side.CLIENT)
public final class BiomeFogHandler {

    private static final Logger LOGGER = LogManager.getLogger(BiomesYouGo.MODID + "-fog");
    private static final ResourceLocation VERTEX_SHADER = new ResourceLocation(BiomesYouGo.MODID, "shaders/biome_fog/fog.vsh");
    private static final ResourceLocation FRAGMENT_SHADER = new ResourceLocation(BiomesYouGo.MODID, "shaders/biome_fog/fog.fsh");

    private static final int GRID = 64;
    private static final int COLUMN = 4;
    private static final float MAX_DIST = 120f;
    private static final float MAX_DENSITY = 0.16f;
    // The shader's noise repeats every 192 blocks on every axis.
    private static final double NOISE_PERIOD = 192.0;
    private static final int NOISE_SIZE = 64;
    private static final int COLUMN_BUDGET = 512;
    private static final int UNLOADED_RETRY_TICKS = 20;
    private static final MistProfile[] PROFILES = MistProfile.values();

    private static boolean broken;
    private static int program;
    private static int depthFbo = -1, depthTex = -1, gridTex = -1, colorTex = -1, noiseTex = -1;
    private static int depthWidth, depthHeight;
    private static boolean depthStencil;
    private static boolean checkedBlit;

    // Packed per column: bits 16-19 = profile ordinal + 1 (0 = no mist), bits 0-7 = floor.
    private static final Long2IntOpenHashMap columns = new Long2IntOpenHashMap();
    private static World cachedWorld;
    private static int gridOriginX = Integer.MIN_VALUE, gridOriginZ = Integer.MIN_VALUE;
    private static boolean lookupsPending = true;
    private static boolean waitingOnChunks;
    private static long lastChunkRetryTick;
    private static boolean anyMist;
    private static float slabMinY, slabMaxY;

    private static final float[] mask = new float[GRID * GRID];
    private static final float[] density = new float[GRID * GRID];
    private static final float[] haze = new float[GRID * GRID];
    private static final float[] red = new float[GRID * GRID];
    private static final float[] green = new float[GRID * GRID];
    private static final float[] blue = new float[GRID * GRID];
    private static final float[] floorY = new float[GRID * GRID];
    private static final float[] ceilY = new float[GRID * GRID];
    private static final float[] scratch = new float[GRID * GRID];
    private static final ByteBuffer gridPixels = BufferUtils.createByteBuffer(GRID * GRID * 3);
    private static final ByteBuffer colorPixels = BufferUtils.createByteBuffer(GRID * GRID * 4);
    private static final FloatBuffer matrixBuffer = BufferUtils.createFloatBuffer(16);
    private static final FloatBuffer invProj = BufferUtils.createFloatBuffer(16);
    private static final FloatBuffer invView = BufferUtils.createFloatBuffer(16);
    private static final Matrix4f matrix = new Matrix4f();

    private static float fogR, fogG, fogB;

    private static boolean optifineChecked;
    private static Field optifineShaderPackLoaded;
    private static Method optifineIsFastRender;
    private static long lastOptifineCheck;
    private static boolean optifineBlocks;

    private static final String BRUME = "brume";
    private static Boolean brumeLoaded;

    static {
        columns.defaultReturnValue(-1);
    }

    private BiomeFogHandler() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFogColors(EntityViewRenderEvent.FogColors event) {
        fogR = event.getRed();
        fogG = event.getGreen();
        fogB = event.getBlue();
    }

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        if (event.getWorld() == cachedWorld) resetGrid(null);
    }

    @SubscribeEvent
    public static void onRenderWorldLast(RenderWorldLastEvent event) {
        if (broken || !Config.clientSettings.enableBiomeFog) return;
        // Brume, the standalone fog mod, draws these mists itself from the profiles sent to it.
        if (brumeLoaded()) return;

        Minecraft mc = Minecraft.getMinecraft();
        World world = mc.world;
        Entity view = mc.getRenderViewEntity();
        if (world == null || view == null) return;
        // Vanilla underwater fog takes over below the surface.
        if (view.isInsideOfMaterial(Material.WATER) || view.isInsideOfMaterial(Material.LAVA)) return;
        if (!supported() || optifineBlocksFog(world.getTotalWorldTime())) return;

        mc.profiler.startSection("byg-biome-fog");
        try {
            if (world != cachedWorld) resetGrid(world);

            float partialTicks = event.getPartialTicks();
            double feetX = view.lastTickPosX + (view.posX - view.lastTickPosX) * partialTicks;
            double feetY = view.lastTickPosY + (view.posY - view.lastTickPosY) * partialTicks;
            double feetZ = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * partialTicks;

            updateGrid(world, feetX, feetZ, world.getTotalWorldTime());
            if (anyMist) render(mc, world, feetX, feetY, feetZ, partialTicks);
        } catch (Exception e) {
            LOGGER.error("Biome fog failed and has been turned off for this session", e);
            broken = true;
        } finally {
            mc.profiler.endSection();
        }
    }

    private static boolean brumeLoaded() {
        if (brumeLoaded == null) brumeLoaded = Loader.isModLoaded(BRUME);
        return brumeLoaded;
    }

    // Brume reads its fogs from JSON profiles players can edit; these match the look of BYG's own fog.
    public static void sendBrumeProfiles() {
        if (!brumeLoaded()) return;
        Map<MistProfile, List<String>> biomes = new EnumMap<>(MistProfile.class);
        for (Biome biome : ForgeRegistries.BIOMES) {
            MistProfile profile = profileFor(biome);
            if (profile != null) biomes.computeIfAbsent(profile, p -> new ArrayList<>()).add(String.valueOf(biome.getRegistryName()));
        }
        for (Map.Entry<MistProfile, List<String>> entry : biomes.entrySet()) {
            MistProfile profile = entry.getKey();
            JsonObject json = new JsonObject();
            json.addProperty("name", profile.name().toLowerCase(Locale.ROOT));
            JsonArray ids = new JsonArray();
            for (String id : entry.getValue()) ids.add(id);
            json.add("biomes", ids);
            json.addProperty("color", String.format("#%02X%02X%02X",
                    Math.round(profile.red * 255), Math.round(profile.green * 255), Math.round(profile.blue * 255)));
            json.addProperty("density", profile.density);
            json.addProperty("haze", profile.haze);
            json.addProperty("height_mode", "fixed");
            json.addProperty("height", profile.height);
            json.addProperty("sun_glow", profile.sunGlow);
            FMLInterModComms.sendMessage(BRUME, "profile", json.toString());
        }
        if (ModBiomes.byg_enchanted_forest != null) {
            FMLInterModComms.sendMessage(BRUME, "profile", enchantedForestGlow().toString());
        }
        // Brume 1.0.0 rejects profiles with chance, wind or season fields.
        if (ModBiomes.byg_alps != null && brumeAtLeast("1.0.1")) {
            FMLInterModComms.sendMessage(BRUME, "profile", alpsSnowstorm().toString());
        }
    }

    private static boolean brumeAtLeast(String version) {
        ModContainer brume = Loader.instance().getIndexedModList().get(BRUME);
        return brume != null && new ComparableVersion(brume.getVersion()).compareTo(new ComparableVersion(version)) >= 0;
    }

    private static JsonObject brumeProfile(String name, Biome biome) {
        JsonObject json = new JsonObject();
        json.addProperty("name", name);
        JsonArray ids = new JsonArray();
        ids.add(String.valueOf(biome.getRegistryName()));
        json.add("biomes", ids);
        return json;
    }

    // Brume's own ice plains snowstorm, on about one day in five.
    private static JsonObject alpsSnowstorm() {
        JsonObject json = brumeProfile("alps_snowstorm", ModBiomes.byg_alps);
        json.addProperty("chance", 0.2f);
        json.addProperty("color", "#E3E9F0");
        json.addProperty("night_color", "#1D2229");
        json.addProperty("density", 0.12f);
        json.addProperty("haze", 0.35f);
        json.addProperty("height_mode", "fixed");
        json.addProperty("height", 32f);
        json.addProperty("rain_multiplier", 1.5f);
        json.addProperty("wind", 0.85f);
        json.addProperty("rain_wind", 1f);
        json.addProperty("sun_glow", 0.6f);
        JsonObject seasons = new JsonObject();
        seasons.addProperty("summer", 0.5f);
        seasons.addProperty("winter", 1.3f);
        json.add("season_multiplier", seasons);
        return json;
    }

    // Brume only, as BYG's own fog has no time of day: a faint violet glow from evening until dawn.
    private static JsonObject enchantedForestGlow() {
        JsonObject json = brumeProfile("enchanted_forest", ModBiomes.byg_enchanted_forest);
        json.addProperty("color", "#E0A8D8");
        // Brume doesn't darken surface mist at night, so a bright night colour reads as a glow.
        json.addProperty("night_color", "#9058B8");
        json.addProperty("density", 0.025f);
        json.addProperty("haze", 0.35f);
        json.addProperty("height_mode", "fixed");
        json.addProperty("height", 10f);
        json.addProperty("sun_glow", 0.2f);
        JsonObject timeCurve = new JsonObject();
        timeCurve.addProperty("0", 0);
        timeCurve.addProperty("10500", 0);
        timeCurve.addProperty("13000", 1);
        timeCurve.addProperty("22500", 1);
        json.add("time_curve", timeCurve);
        return json;
    }

    private static MistProfile profileFor(Biome biome) {
        if (biome == ModBiomes.byg_bayou) return MistProfile.BAYOU;
        if (biome == ModBiomes.byg_cypress_swamplands) return MistProfile.CYPRESS;
        if (biome == ModBiomes.byg_mangrove_marshes) return MistProfile.MANGROVE;
        if (biome == ModBiomes.byg_bog) return MistProfile.BOG;
        if (biome == ModBiomes.byg_glowshroom_bayou) return MistProfile.GLOWSHROOM;
        if (biome == ModBiomes.byg_dead_sea) return MistProfile.DEAD_SEA;
        if (biome == ModBiomes.byg_fungal_jungle) return MistProfile.FUNGAL_JUNGLE;
        if (biome == ModBiomes.byg_weeping_witch_forest) return MistProfile.WEEPING_WITCH;
        return null;
    }

    private static void resetGrid(World world) {
        columns.clear();
        cachedWorld = world;
        gridOriginX = gridOriginZ = Integer.MIN_VALUE;
        lookupsPending = true;
        waitingOnChunks = false;
        anyMist = false;
    }

    private static void updateGrid(World world, double feetX, double feetZ, long worldTick) {
        int originX = MathHelper.floor(feetX / COLUMN) - GRID / 2;
        int originZ = MathHelper.floor(feetZ / COLUMN) - GRID / 2;
        boolean moved = originX != gridOriginX || originZ != gridOriginZ;
        // At low render distances the grid edge never loads, so don't rebuild for it every frame.
        boolean retryChunks = waitingOnChunks && Math.abs(worldTick - lastChunkRetryTick) >= UNLOADED_RETRY_TICKS;
        if (!moved && !lookupsPending && !retryChunks) return;
        if (retryChunks) lastChunkRetryTick = worldTick;
        gridOriginX = originX;
        gridOriginZ = originZ;

        if (columns.size() > GRID * GRID * 4) columns.clear();

        int budget = COLUMN_BUDGET;
        boolean pending = false;
        boolean unloaded = false;
        for (int gz = 0; gz < GRID; gz++) {
            for (int gx = 0; gx < GRID; gx++) {
                int cx = originX + gx, cz = originZ + gz;
                long key = ((long) cx << 32) | (cz & 0xFFFFFFFFL);
                int packed = columns.get(key);
                if (packed == -1) {
                    if (budget > 0) {
                        packed = lookUpColumn(world, cx * COLUMN + COLUMN / 2, cz * COLUMN + COLUMN / 2);
                        // Unloaded columns are cheap to check, so only real lookups count against the budget.
                        if (packed != -1) {
                            columns.put(key, packed);
                            budget--;
                        } else {
                            unloaded = true;
                        }
                    } else {
                        pending = true;
                    }
                }
                int i = gz * GRID + gx;
                int profile = packed == -1 ? 0 : (packed >> 16) & 0xF;
                floorY[i] = packed == -1 ? 63f : packed & 0xFF;
                if (profile == 0) {
                    mask[i] = density[i] = haze[i] = red[i] = green[i] = blue[i] = 0f;
                    ceilY[i] = floorY[i] + 10f;
                } else {
                    MistProfile p = PROFILES[profile - 1];
                    mask[i] = 1f;
                    density[i] = p.density / MAX_DENSITY;
                    haze[i] = p.haze;
                    red[i] = p.red;
                    green[i] = p.green;
                    blue[i] = p.blue;
                    // A fixed height over the ground or water keeps the layer even; following treetops
                    // made it thick around trees and thin over open water.
                    ceilY[i] = floorY[i] + p.height;
                }
            }
        }
        lookupsPending = pending;
        waitingOnChunks = unloaded;
        buildGridTextures();
    }

    // Returns -1 if the chunk isn't loaded. The floor is only searched for under a misty biome.
    private static int lookUpColumn(World world, int x, int z) {
        // isBlockLoaded is always true on the client: a chunk that hasn't arrived yet comes back as a
        // blank chunk with no height and a guessed biome, which must not be cached.
        Chunk chunk = world.getChunkProvider().getLoadedChunk(x >> 4, z >> 4);
        if (chunk == null || chunk.isEmpty()) return -1;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, 64, z);
        int top = MathHelper.clamp(world.getHeight(x, z), 0, 255);
        MistProfile profile = profileFor(world.getBiome(pos));
        if (profile == null) return top;
        int floor = top;
        for (int y = top; y > Math.max(0, top - 48); y--) {
            pos.setY(y);
            IBlockState state = world.getBlockState(pos);
            Material material = state.getMaterial();
            if (material.isLiquid()) {
                floor = y + 1;
                break;
            }
            if (!material.blocksMovement() || material == Material.LEAVES || material == Material.WOOD) continue;
            floor = y + 1;
            break;
        }
        floor = MathHelper.clamp(floor, 0, 255);
        return ((profile.ordinal() + 1) << 16) | floor;
    }

    private static void buildGridTextures() {
        // Colours are blurred weighted by mask and then divided back out, so a border fades in
        // density without the colour fading toward black.
        for (int i = 0; i < GRID * GRID; i++) {
            density[i] *= mask[i];
        }
        float[][] soft = {mask, density, haze, red, green, blue, ceilY, floorY};
        for (float[] values : soft) {
            boxBlur(values);
            boxBlur(values);
        }

        anyMist = false;
        slabMinY = 255f;
        slabMaxY = 0f;
        gridPixels.clear();
        colorPixels.clear();
        for (int i = 0; i < GRID * GRID; i++) {
            float ceiling = ceilY[i];
            if (density[i] > 0.004f) {
                anyMist = true;
                slabMinY = Math.min(slabMinY, floorY[i] - 2f);
                slabMaxY = Math.max(slabMaxY, ceiling + 4f);
            }
            float weight = mask[i] > 0.001f ? 1f / mask[i] : 0f;
            gridPixels.put(toByte(density[i]));
            gridPixels.put((byte) (int) MathHelper.clamp(floorY[i], 0f, 255f));
            gridPixels.put((byte) (int) MathHelper.clamp(ceiling, 0f, 255f));
            colorPixels.put(toByte(red[i] * weight));
            colorPixels.put(toByte(green[i] * weight));
            colorPixels.put(toByte(blue[i] * weight));
            colorPixels.put(toByte(haze[i] * weight));
        }
        gridPixels.flip();
        colorPixels.flip();
        if (!anyMist) return;

        gridTex = uploadGridTexture(gridTex, gridPixels, GL11.GL_RGB8, GL11.GL_RGB);
        colorTex = uploadGridTexture(colorTex, colorPixels, GL11.GL_RGBA8, GL11.GL_RGBA);
    }

    private static byte toByte(float value) {
        return (byte) (int) (MathHelper.clamp(value, 0f, 1f) * 255f);
    }

    private static int uploadGridTexture(int id, ByteBuffer pixels, int internalFormat, int format) {
        boolean create = id == -1;
        if (create) id = GL11.glGenTextures();
        GlStateManager.bindTexture(id);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
        if (create) {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, GRID, GRID, 0, format, GL11.GL_UNSIGNED_BYTE, pixels);
        } else {
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, GRID, GRID, format, GL11.GL_UNSIGNED_BYTE, pixels);
        }
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        return id;
    }

    private static void boxBlur(float[] values) {
        for (int z = 0; z < GRID; z++) {
            for (int x = 0; x < GRID; x++) {
                float sum = 0f;
                for (int dx = -1; dx <= 1; dx++) sum += values[z * GRID + clampIndex(x + dx)];
                scratch[z * GRID + x] = sum / 3f;
            }
        }
        for (int z = 0; z < GRID; z++) {
            for (int x = 0; x < GRID; x++) {
                float sum = 0f;
                for (int dz = -1; dz <= 1; dz++) sum += scratch[clampIndex(z + dz) * GRID + x];
                values[z * GRID + x] = sum / 3f;
            }
        }
    }

    private static int clampIndex(int i) {
        return i < 0 ? 0 : i >= GRID ? GRID - 1 : i;
    }

    private static void render(Minecraft mc, World world, double feetX, double feetY, double feetZ, float partialTicks) {
        if (program == 0) program = createProgram(mc);
        if (program == 0) return;

        // Read the camera matrices before any state here changes.
        if (!readInverse(GL11.GL_PROJECTION_MATRIX, invProj) || !readInverse(GL11.GL_MODELVIEW_MATRIX, invView)) return;

        Framebuffer fb = mc.getFramebuffer();
        if (!copyDepth(fb)) return;
        if (noiseTex == -1) noiseTex = createNoiseTexture();

        float farPlane = mc.gameSettings.renderDistanceChunks * 16f;

        GL20.glUseProgram(program);
        GL20.glUniform1i(uniform("depthTex"), 2);
        GL20.glUniform1i(uniform("gridTex"), 3);
        GL20.glUniform1i(uniform("noiseTex"), 4);
        GL20.glUniform1i(uniform("colorTex"), 5);
        GL20.glUniformMatrix4(uniform("invProj"), false, invProj);
        GL20.glUniformMatrix4(uniform("invView"), false, invView);
        GL20.glUniform2f(uniform("depthTexSize"), depthWidth, depthHeight);
        GL20.glUniform1f(uniform("feetY"), (float) feetY);
        GL20.glUniform2f(uniform("gridOffset"), (float) (feetX - gridOriginX * COLUMN), (float) (feetZ - gridOriginZ * COLUMN));
        GL20.glUniform1f(uniform("gridSize"), GRID * COLUMN);
        GL20.glUniform3f(uniform("noiseOffset"), (float) wrap(feetX), (float) wrap(feetY), (float) wrap(feetZ));
        GL20.glUniform1f(uniform("time"), (float) ((world.getTotalWorldTime() % 2_400_000L) + partialTicks));
        GL20.glUniform1f(uniform("maxDensity"), MAX_DENSITY);
        GL20.glUniform1f(uniform("maxDist"), Math.min(MAX_DIST, farPlane));
        GL20.glUniform2f(uniform("slabY"), slabMinY, slabMaxY);
        GL20.glUniform1f(uniform("light"), 0.15f + 0.85f * world.getSunBrightness(partialTicks));
        GL20.glUniform3f(uniform("fogColor"), fogR, fogG, fogB);
        GL20.glUniform1f(uniform("patchiness"), (float) Config.clientSettings.biomeFogPatchiness);

        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + 2);
        GlStateManager.bindTexture(depthTex);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + 3);
        GlStateManager.bindTexture(gridTex);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + 4);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, noiseTex);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + 5);
        GlStateManager.bindTexture(colorTex);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);

        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.disableFog();
        GlStateManager.enableBlend();
        // scene * (light that gets through) + mist, leaving destination alpha alone
        GlStateManager.tryBlendFuncSeparate(
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.SRC_ALPHA,
                GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);

        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
        buffer.pos(-1, -1, 0).endVertex();
        buffer.pos(1, -1, 0).endVertex();
        buffer.pos(1, 1, 0).endVertex();
        buffer.pos(-1, 1, 0).endVertex();
        tessellator.draw();

        GL20.glUseProgram(0);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + 2);
        GlStateManager.bindTexture(0);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + 3);
        GlStateManager.bindTexture(0);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + 4);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, 0);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + 5);
        GlStateManager.bindTexture(0);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);

        // All four factors: plain blendFunc would leave GlStateManager's cached alpha factors stale.
        GlStateManager.tryBlendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableCull();
        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
    }

    private static boolean readInverse(int glMatrix, FloatBuffer out) {
        matrixBuffer.clear();
        GL11.glGetFloat(glMatrix, matrixBuffer);
        matrix.load(matrixBuffer);
        if (Matrix4f.invert(matrix, matrix) == null) return false;
        out.clear();
        matrix.store(out);
        out.flip();
        return true;
    }

    private static int uniform(String name) {
        return GL20.glGetUniformLocation(program, name);
    }

    private static double wrap(double v) {
        return v - Math.floor(v / NOISE_PERIOD) * NOISE_PERIOD;
    }

    // Minecraft's depth buffer is a renderbuffer, which a shader can't sample, so copy it into a texture.
    private static boolean copyDepth(Framebuffer fb) {
        int w = fb.framebufferTextureWidth, h = fb.framebufferTextureHeight;
        boolean stencil = fb.isStencilEnabled();
        if (depthFbo == -1 || w != depthWidth || h != depthHeight || stencil != depthStencil) {
            if (!createDepthTarget(w, h, stencil)) {
                fb.bindFramebuffer(false);
                return false;
            }
        }

        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fb.framebufferObject);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, depthFbo);
        GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
        if (!checkedBlit) {
            checkedBlit = true;
            int error = GL11.glGetError();
            if (error != GL11.GL_NO_ERROR) {
                LOGGER.warn("Biome fog can't copy the depth buffer on this GPU (GL error {}); turning it off", error);
                broken = true;
                fb.bindFramebuffer(false);
                return false;
            }
        }
        fb.bindFramebuffer(false);
        return true;
    }

    private static boolean createDepthTarget(int w, int h, boolean stencil) {
        if (depthTex == -1) depthTex = GL11.glGenTextures();
        if (depthFbo == -1) depthFbo = GL30.glGenFramebuffers();
        depthWidth = w;
        depthHeight = h;
        depthStencil = stencil;
        checkedBlit = false;

        GlStateManager.bindTexture(depthTex);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE, GL11.GL_NONE);
        // A depth blit needs the same format as Minecraft's depth renderbuffer.
        if (stencil) {
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_DEPTH24_STENCIL8, w, h, 0, GL30.GL_DEPTH_STENCIL, GL30.GL_UNSIGNED_INT_24_8, (ByteBuffer) null);
        } else {
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL14.GL_DEPTH_COMPONENT24, w, h, 0, GL11.GL_DEPTH_COMPONENT, GL11.GL_UNSIGNED_INT, (ByteBuffer) null);
        }
        GlStateManager.bindTexture(0);

        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, depthFbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, 0, 0);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_STENCIL_ATTACHMENT, GL11.GL_TEXTURE_2D, 0, 0);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER,
                stencil ? GL30.GL_DEPTH_STENCIL_ATTACHMENT : GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, depthTex, 0);
        GL11.glDrawBuffer(GL11.GL_NONE);
        GL11.glReadBuffer(GL11.GL_NONE);
        int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
            LOGGER.warn("Biome fog depth target is incomplete (status {}); turning it off", status);
            broken = true;
            return false;
        }
        return true;
    }

    // Tileable three-octave value noise.
    private static int createNoiseTexture() {
        int n = NOISE_SIZE;
        float[] volume = new float[n * n * n];
        Random rand = new Random(0x5EEDF06L);
        int[] periods = {4, 8, 16};
        float[] weights = {0.55f, 0.30f, 0.15f};
        for (int o = 0; o < periods.length; o++) {
            int p = periods[o];
            float[] lattice = new float[p * p * p];
            for (int i = 0; i < lattice.length; i++) lattice[i] = rand.nextFloat();
            for (int z = 0; z < n; z++) {
                float fz = (float) z * p / n;
                int z0 = (int) fz, z1 = (z0 + 1) % p;
                float tz = smooth(fz - z0);
                for (int y = 0; y < n; y++) {
                    float fy = (float) y * p / n;
                    int y0 = (int) fy, y1 = (y0 + 1) % p;
                    float ty = smooth(fy - y0);
                    for (int x = 0; x < n; x++) {
                        float fx = (float) x * p / n;
                        int x0 = (int) fx, x1 = (x0 + 1) % p;
                        float tx = smooth(fx - x0);
                        float c00 = lerp(lattice[(z0 * p + y0) * p + x0], lattice[(z0 * p + y0) * p + x1], tx);
                        float c10 = lerp(lattice[(z0 * p + y1) * p + x0], lattice[(z0 * p + y1) * p + x1], tx);
                        float c01 = lerp(lattice[(z1 * p + y0) * p + x0], lattice[(z1 * p + y0) * p + x1], tx);
                        float c11 = lerp(lattice[(z1 * p + y1) * p + x0], lattice[(z1 * p + y1) * p + x1], tx);
                        volume[(z * n + y) * n + x] += weights[o] * lerp(lerp(c00, c10, ty), lerp(c01, c11, ty), tz);
                    }
                }
            }
        }
        float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
        for (float v : volume) {
            min = Math.min(min, v);
            max = Math.max(max, v);
        }
        ByteBuffer pixels = BufferUtils.createByteBuffer(volume.length);
        for (float v : volume) pixels.put((byte) (int) ((v - min) / (max - min) * 255f));
        pixels.flip();

        int id = GL11.glGenTextures();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + 4);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, id);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL12.GL_TEXTURE_WRAP_R, GL11.GL_REPEAT);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
        GL12.glTexImage3D(GL12.GL_TEXTURE_3D, 0, GL11.GL_LUMINANCE8, n, n, n, 0, GL11.GL_LUMINANCE, GL11.GL_UNSIGNED_BYTE, pixels);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, 0);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        return id;
    }

    private static float smooth(float t) {
        return t * t * (3f - 2f * t);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static int createProgram(Minecraft mc) {
        try {
            int vertex = compile(mc, GL20.GL_VERTEX_SHADER, VERTEX_SHADER);
            int fragment = compile(mc, GL20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER);
            int id = GL20.glCreateProgram();
            GL20.glAttachShader(id, vertex);
            GL20.glAttachShader(id, fragment);
            GL20.glLinkProgram(id);
            GL20.glDeleteShader(vertex);
            GL20.glDeleteShader(fragment);
            if (GL20.glGetProgrami(id, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
                throw new IllegalStateException("link failed: " + GL20.glGetProgramInfoLog(id, 8192));
            }
            return id;
        } catch (Exception e) {
            LOGGER.error("Biome fog shader failed to load; turning it off", e);
            broken = true;
            return 0;
        }
    }

    private static int compile(Minecraft mc, int type, ResourceLocation location) throws Exception {
        String source;
        try (InputStream in = mc.getResourceManager().getResource(location).getInputStream()) {
            source = IOUtils.toString(in, StandardCharsets.UTF_8);
        }
        int id = GL20.glCreateShader(type);
        GL20.glShaderSource(id, source);
        GL20.glCompileShader(id);
        if (GL20.glGetShaderi(id, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(id, 8192);
            GL20.glDeleteShader(id);
            throw new IllegalStateException(location + " failed to compile: " + log);
        }
        return id;
    }

    private static boolean supported() {
        return OpenGlHelper.isFramebufferEnabled()
                && OpenGlHelper.shadersSupported
                && GLContext.getCapabilities().OpenGL30;
    }

    // OptiFine shader packs replace the world framebuffer and Fast Render draws the world in a way
    // the depth copy can't read, so the fog would come out as nonsense under either.
    private static boolean optifineBlocksFog(long worldTick) {
        if (!optifineChecked) {
            optifineChecked = true;
            try {
                optifineShaderPackLoaded = Class.forName("net.optifine.shaders.Shaders").getField("shaderPackLoaded");
            } catch (Throwable ignored) {
                optifineShaderPackLoaded = null;
            }
            try {
                // OptiFine's Config class lives in the default package in 1.12.2.
                optifineIsFastRender = Class.forName("Config").getMethod("isFastRender");
            } catch (Throwable ignored) {
                optifineIsFastRender = null;
            }
        }
        if (optifineShaderPackLoaded == null && optifineIsFastRender == null) return false;
        if (Math.abs(worldTick - lastOptifineCheck) < 20) return optifineBlocks;
        lastOptifineCheck = worldTick;
        boolean blocks = false;
        try {
            if (optifineShaderPackLoaded != null) blocks = optifineShaderPackLoaded.getBoolean(null);
            if (!blocks && optifineIsFastRender != null) blocks = (Boolean) optifineIsFastRender.invoke(null);
        } catch (Throwable ignored) {
            blocks = false;
        }
        optifineBlocks = blocks;
        return optifineBlocks;
    }

    private enum MistProfile {
        BAYOU(0.58f, 0.64f, 0.56f, 0.12f, 0.35f, 14f),
        CYPRESS(0.55f, 0.62f, 0.54f, 0.11f, 0.35f, 14f),
        MANGROVE(0.62f, 0.65f, 0.57f, 0.10f, 0.45f, 12f),
        BOG(0.62f, 0.66f, 0.68f, 0.13f, 0.35f, 12f),
        GLOWSHROOM(0.52f, 0.60f, 0.76f, 0.10f, 0.30f, 14f),
        DEAD_SEA(0.60f, 0.63f, 0.66f, 0.07f, 0.50f, 10f),
        FUNGAL_JUNGLE(0.60f, 0.66f, 0.56f, 0.045f, 0.30f, 8f),
        // Pale green-gold; the stronger sun glow lets Brume light it gold toward the sun.
        WEEPING_WITCH(0.72f, 0.74f, 0.50f, 0.055f, 0.50f, 16f, 0.9f);

        private final float red;
        private final float green;
        private final float blue;
        // Extinction per block inside a full bank; higher is thicker.
        private final float density;
        // Share of the density left between banks; higher is more even, lower is patchier.
        private final float haze;
        // Blocks of mist above the ground or water surface.
        private final float height;
        // Brume only: how much sunlight the mist scatters when looking toward the sun.
        private final float sunGlow;

        MistProfile(float red, float green, float blue, float density, float haze, float height) {
            this(red, green, blue, density, haze, height, 0.4f);
        }

        MistProfile(float red, float green, float blue, float density, float haze, float height, float sunGlow) {
            this.red = red;
            this.green = green;
            this.blue = blue;
            this.density = density;
            this.haze = haze;
            this.height = height;
            this.sunGlow = sunGlow;
        }
    }
}
