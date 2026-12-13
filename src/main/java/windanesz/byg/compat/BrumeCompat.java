package windanesz.byg.compat;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.event.FMLInterModComms;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.common.versioning.ComparableVersion;
import windanesz.byg.registry.ModBiomes;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Brume, the standalone fog mod, draws the mist over BYG's swamp and sea biomes. It reads its fogs from JSON
 * profiles players can edit, and takes them over inter-mod comms.
 */
public final class BrumeCompat {
    private static final String MOD_ID = "brume";

    private BrumeCompat() {
    }

    public static void init() {
        if (!Loader.isModLoaded(MOD_ID)) {
            return;
        }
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
            FMLInterModComms.sendMessage(MOD_ID, "profile", json.toString());
        }
        if (ModBiomes.byg_enchanted_forest != null) {
            FMLInterModComms.sendMessage(MOD_ID, "profile", enchantedForestGlow().toString());
        }
        // Brume 1.0.0 rejects profiles with chance, wind or season fields.
        if (ModBiomes.byg_alps != null && brumeAtLeast("1.0.1")) {
            FMLInterModComms.sendMessage(MOD_ID, "profile", alpsSnowstorm().toString());
        }
    }

    private static boolean brumeAtLeast(String version) {
        ModContainer brume = Loader.instance().getIndexedModList().get(MOD_ID);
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

    // A faint violet glow from evening until dawn.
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
        // How much sunlight the mist scatters when looking toward the sun.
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
