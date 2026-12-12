package windanesz.byg.compat;

import com.bluefire.fishesrise.FishesConfig;
import com.bluefire.fishesrise.entity.EntityBoneTrout;
import com.bluefire.fishesrise.entity.EntityFishbones;
import com.bluefire.fishesrise.entity.EntityFossor;
import com.bluefire.fishesrise.entity.EntityGuulfish;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.monster.EntityGuardian;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingSpawnEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import windanesz.byg.BiomesYouGo;
import windanesz.byg.Config;
import windanesz.byg.registry.ModBiomes;

// Fishes! Undead, Rise Ye
public final class FishesRiseCompat {
    private static final Logger LOGGER = LogManager.getLogger(BiomesYouGo.MODID);
    private static final String MOD_ID = "fishesrise";
    private static final String DEAD_SEA_SPAWN_TAG = BiomesYouGo.MODID + ":dead_sea_spawn";
    // About one school per 3x3 chunks
    private static final int NEARBY_RADIUS = 24;
    private static final int MAX_NEARBY = 6;

    private FishesRiseCompat() {
    }

    public static void init() {
        if (Config.undeadFishInDeadSea() && Loader.isModLoaded(MOD_ID)) {
            replaceDeadSeaGuardians(ModBiomes.byg_dead_sea);
            MinecraftForge.EVENT_BUS.register(DeadSeaFishDespawning.class);
        }
    }

    // The fish are mobs, so like the guardians they go on the monster list and count toward the hostile cap. A fish
    // turned off in the mod's own config stays out of the Dead Sea too.
    private static void replaceDeadSeaGuardians(Biome deadSea) {
        EntityRegistry.removeSpawn(EntityGuardian.class, EnumCreatureType.MONSTER, deadSea);
        addSpawn(EntityFishbones.class, FishesConfig.fishbonesSpawnWeight, 20, 3, 6, deadSea);
        addSpawn(EntityBoneTrout.class, FishesConfig.bonetroutSpawnWeight, 12, 1, 3, deadSea);
        addSpawn(EntityGuulfish.class, FishesConfig.guulfishSpawnWeight, 2, 1, 1, deadSea);
        addSpawn(EntityFossor.class, FishesConfig.fossorSpawnWeight, 2, 1, 1, deadSea);
        LOGGER.info("Dead Sea monster spawns with Fishes! Undead, Rise Ye: {}", deadSea.getSpawnableList(EnumCreatureType.MONSTER));
    }

    private static void addSpawn(Class<? extends EntityLiving> fish, int modWeight, int weight, int min, int max, Biome biome) {
        if (modWeight > 0) {
            EntityRegistry.addSpawn(fish, weight, min, max, EnumCreatureType.MONSTER, biome);
        }
    }

    private static boolean isUndeadFish(Entity entity) {
        return entity instanceof EntityFishbones || entity instanceof EntityBoneTrout
                || entity instanceof EntityGuulfish || entity instanceof EntityFossor;
    }

    // The fish ignore light, so they spawn by day as well, but they never despawn and would pile up until they fill
    // the hostile cap. The ones the Dead Sea spawns get the vanilla monster despawn rules instead.
    public static final class DeadSeaFishDespawning {
        private DeadSeaFishDespawning() {
        }

        // Every Dead Sea water block passes the fish's own spawn check, so without a local limit the first few chunks
        // the spawner visits take the whole hostile cap
        @SubscribeEvent
        public static void onCheckSpawn(LivingSpawnEvent.CheckSpawn event) {
            EntityLivingBase entity = event.getEntityLiving();
            World world = event.getWorld();
            if (event.isSpawner() || !isUndeadFish(entity)
                    || world.getBiome(new BlockPos(event.getX(), event.getY(), event.getZ())) != ModBiomes.byg_dead_sea) {
                return;
            }
            AxisAlignedBB area = new AxisAlignedBB(event.getX() - NEARBY_RADIUS, event.getY() - 16, event.getZ() - NEARBY_RADIUS,
                    event.getX() + NEARBY_RADIUS, event.getY() + 16, event.getZ() + NEARBY_RADIUS);
            if (world.getEntitiesWithinAABB(EntityMob.class, area, FishesRiseCompat::isUndeadFish).size() >= MAX_NEARBY) {
                event.setResult(Event.Result.DENY);
                return;
            }
            entity.getEntityData().setBoolean(DEAD_SEA_SPAWN_TAG, true);
        }

        // Fires every 32 idle ticks, so vanilla's 1 in 800 chance per tick becomes about 1 in 25
        @SubscribeEvent
        public static void onAllowDespawn(LivingSpawnEvent.AllowDespawn event) {
            EntityLivingBase entity = event.getEntityLiving();
            if (!entity.getEntityData().getBoolean(DEAD_SEA_SPAWN_TAG)) {
                return;
            }
            EntityPlayer player = entity.world.getClosestPlayerToEntity(entity, -1.0D);
            if (player == null) {
                return;
            }
            double distanceSq = entity.getDistanceSq(player);
            if (distanceSq > 16384.0D || entity.getIdleTime() > 600 && distanceSq > 1024.0D && entity.getRNG().nextInt(25) == 0) {
                event.setResult(Event.Result.ALLOW);
            }
        }
    }
}
