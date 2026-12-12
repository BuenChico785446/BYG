package windanesz.byg.compat;

import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import windanesz.byg.BiomesYouGo;
import windanesz.byg.Config;
import windanesz.byg.registry.ModBiomes;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

// Oceanic Expanse. Its blocks are looked up by name, so BYG doesn't need the mod to compile.
public final class OceanicExpanseCompat {
    private static final Logger LOGGER = LogManager.getLogger(BiomesYouGo.MODID);
    private static final String MOD_ID = "oe";
    private static final String[] COLOURS = {"blue", "pink", "purple", "red", "yellow"};

    private static final List<IBlockState> deadCoralBlocks = new ArrayList<>();
    private static final List<IBlockState> deadCoral = new ArrayList<>();
    private static final List<IBlockState> deadCoralFans = new ArrayList<>();

    private OceanicExpanseCompat() {
    }

    // Called from init, after the block registry is filled. Each coral kind can be turned off in Oceanic Expanse's
    // own config, in which case its blocks are never registered.
    public static void init() {
        if (!Loader.isModLoaded(MOD_ID)) return;
        for (String colour : COLOURS) {
            addIfRegistered(deadCoralBlocks, colour + "_coral_block_dead");
            addIfRegistered(deadCoral, colour + "_coral_dead");
            addIfRegistered(deadCoralFans, colour + "_coral_fan_dead");
        }
        LOGGER.info("Oceanic Expanse bleached coral for the Dead Sea: {} blocks, {} plants, {} fans",
                deadCoralBlocks.size(), deadCoral.size(), deadCoralFans.size());
    }

    // Oceanic Expanse adds its sea life to every OCEAN biome in its own init, so it is taken back out here. The drowned
    // stay, as they suit the place.
    public static void postInit() {
        if (!Loader.isModLoaded(MOD_ID) || !Config.noSeaLifeInDeadSea()) return;
        List<Biome.SpawnListEntry> spawns = ModBiomes.byg_dead_sea.getSpawnableList(EnumCreatureType.WATER_CREATURE);
        spawns.removeIf(OceanicExpanseCompat::isSeaLife);
        LOGGER.info("Dead Sea water creature spawns with Oceanic Expanse: {}", spawns);
    }

    private static boolean isSeaLife(Biome.SpawnListEntry spawn) {
        EntityEntry entry = EntityRegistry.getEntry(spawn.entityClass);
        ResourceLocation id = entry == null ? null : entry.getRegistryName();
        return id != null && MOD_ID.equals(id.getNamespace()) && !"drowned".equals(id.getPath());
    }

    public static boolean deadSeaReefs() {
        return !deadCoralBlocks.isEmpty() && Config.bleachedCoralInDeadSea();
    }

    public static IBlockState randomDeadCoralBlock(Random rand) {
        return deadCoralBlocks.get(rand.nextInt(deadCoralBlocks.size()));
    }

    @Nullable
    public static IBlockState randomDeadCoral(Random rand) {
        return deadCoral.isEmpty() ? null : with(deadCoral.get(rand.nextInt(deadCoral.size())), "in_water", true);
    }

    // The fan points along facing, away from the block it hangs on.
    @Nullable
    public static IBlockState randomDeadCoralFan(Random rand, EnumFacing facing) {
        if (deadCoralFans.isEmpty()) return null;
        return with(with(deadCoralFans.get(rand.nextInt(deadCoralFans.size())), "in_water", true), "facing", facing);
    }

    private static void addIfRegistered(List<IBlockState> list, String name) {
        ResourceLocation id = new ResourceLocation(MOD_ID, name);
        if (ForgeRegistries.BLOCKS.containsKey(id)) {
            Block block = ForgeRegistries.BLOCKS.getValue(id);
            if (block != null) list.add(block.getDefaultState());
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static IBlockState with(IBlockState state, String name, Comparable value) {
        for (IProperty property : state.getPropertyKeys()) {
            if (property.getName().equals(name) && property.getAllowedValues().contains(value)) {
                return state.withProperty(property, value);
            }
        }
        return state;
    }
}
