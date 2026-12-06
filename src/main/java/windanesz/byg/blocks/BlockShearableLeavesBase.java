package windanesz.byg.blocks;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

public class BlockShearableLeavesBase extends BlockBygLeaves {
    private final Supplier<Block> shearedDropSupplier;
    private final Supplier<ItemStack> naturalDropSupplier;
    private final double naturalDropChance;
    private final boolean silkHarvest;

    public BlockShearableLeavesBase(String name, int harvestLevel, Supplier<Block> shearedDropSupplier,
                                    Supplier<ItemStack> naturalDropSupplier, double naturalDropChance) {
        this(name, harvestLevel, shearedDropSupplier, naturalDropSupplier, naturalDropChance,
                0.0f, BlockRenderLayer.CUTOUT_MIPPED, true);
    }

    public BlockShearableLeavesBase(String name, int harvestLevel, Supplier<Block> shearedDropSupplier,
                                    Supplier<ItemStack> naturalDropSupplier, double naturalDropChance,
                                    float lightLevel, BlockRenderLayer renderLayer, boolean silkHarvest) {
        super(name, harvestLevel, lightLevel, renderLayer);
        this.shearedDropSupplier = shearedDropSupplier;
        this.naturalDropSupplier = naturalDropSupplier;
        this.naturalDropChance = naturalDropChance;
        this.silkHarvest = silkHarvest;
    }

    @Override
    public List<ItemStack> onSheared(ItemStack item, IBlockAccess world, BlockPos pos, int fortune) {
        return NonNullList.withSize(1, new ItemStack(this.shearedDropSupplier.get(), 1));
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        return this.silkHarvest;
    }

    // Vanilla BlockLeaves.getDrops rolls 1 in getSaplingDropChance (less with Fortune) for this item.
    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return this.naturalDropChance > 0 ? this.naturalDropSupplier.get().getItem() : Items.AIR;
    }

    @Override
    public int damageDropped(IBlockState state) {
        return this.naturalDropChance > 0 ? this.naturalDropSupplier.get().getMetadata() : 0;
    }

    @Override
    protected int getSaplingDropChance(IBlockState state) {
        return this.naturalDropChance > 0 ? Math.max(1, (int) Math.round(1 / this.naturalDropChance)) : 20;
    }
}
