package windanesz.byg.items;

import net.minecraft.block.material.Material;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.EntityAreaEffectCloud;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.stats.StatList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import windanesz.byg.client.BYGTab;

import javax.annotation.Nullable;
import java.util.List;

// Poured into water, the salts make a healing patch that lasts a minute
public class ItemMineralSalts extends Item {
    private static final int DURATION = 1200;
    private static final float RADIUS = 3.0f;
    private static final int COLOUR = 0xBFE3DC;

    public ItemMineralSalts() {
        setTranslationKey("mineral_salts");
        setRegistryName("mineral_salts");
        setCreativeTab(BYGTab.tab);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        RayTraceResult hit = rayTrace(world, player, true);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) {
            return new ActionResult<>(EnumActionResult.PASS, stack);
        }
        BlockPos pos = hit.getBlockPos();
        if (world.getBlockState(pos).getMaterial() != Material.WATER || !world.isBlockModifiable(player, pos)) {
            return new ActionResult<>(EnumActionResult.PASS, stack);
        }

        if (!world.isRemote) {
            // Sits at the water surface, where a swimming player's body is
            EntityAreaEffectCloud cloud = new EntityAreaEffectCloud(world, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5);
            cloud.setOwner(player);
            cloud.setRadius(RADIUS);
            cloud.setDuration(DURATION);
            cloud.setWaitTime(10);
            cloud.setColor(COLOUR);
            cloud.addEffect(new PotionEffect(MobEffects.REGENERATION, 100));
            setReapplicationDelay(cloud, 40);
            world.spawnEntity(cloud);
            world.playSound(null, pos, SoundEvents.ENTITY_PLAYER_SPLASH, SoundCategory.PLAYERS, 0.4f, 1.2f);
        }

        player.addStat(StatList.getObjectUseStats(this));
        if (!player.capabilities.isCreativeMode) {
            stack.shrink(1);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    // Regeneration heals only when its remaining time is a multiple of 50 ticks. The cloud's default 20 tick refresh
    // either always or never lands on one; every 40 ticks heals about as fast as Regeneration I. There is no setter.
    private static void setReapplicationDelay(EntityAreaEffectCloud cloud, int ticks) {
        NBTTagCompound tag = cloud.writeToNBT(new NBTTagCompound());
        tag.setInteger("ReapplicationDelay", ticks);
        cloud.readFromNBT(tag);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(TextFormatting.GRAY + I18n.format("tooltip.byg.mineral_salts"));
    }
}
