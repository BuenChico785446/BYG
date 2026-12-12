package windanesz.byg.event;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.living.LivingSpawnEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import windanesz.byg.BiomesYouGo;
import windanesz.byg.Config;
import windanesz.byg.biome.BiomeWeepingWitchForest;

@Mod.EventBusSubscriber(modid = BiomesYouGo.MODID)
public final class WeepingWitchSpawnHandler {
    private static final double WITCH_COUNT_RADIUS = 64.0D;

    private WeepingWitchSpawnHandler() {
    }

    @SubscribeEvent
    public static void allowDaytimeWitches(LivingSpawnEvent.CheckSpawn event) {
        World world = event.getWorld();
        if (!Config.allowDaytimeWitchesInWeepingWitchForest()
                || event.isSpawner() || !(event.getEntityLiving() instanceof EntityWitch)
                || world.isRemote || world.getDifficulty() == EnumDifficulty.PEACEFUL
                || !world.isDaytime()) {
            return;
        }
        BlockPos pos = new BlockPos(event.getX(), event.getY(), event.getZ());
        // ALLOW skips the collision check as well as the light check, so redo it here
        if (!(world.getBiome(pos) instanceof BiomeWeepingWitchForest) || !world.canSeeSky(pos)
                || !((EntityLiving) event.getEntityLiving()).isNotColliding()) {
            return;
        }
        // Nothing else can spawn in daylight, so without a cap witches fill the whole hostile mob cap
        AxisAlignedBB area = new AxisAlignedBB(pos).grow(WITCH_COUNT_RADIUS, world.getHeight(), WITCH_COUNT_RADIUS);
        if (world.getEntitiesWithinAABB(EntityWitch.class, area).size() < Config.daytimeWitchLimit()) {
            event.setResult(Event.Result.ALLOW);
        }
    }
}
