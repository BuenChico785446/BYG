package windanesz.byg.blocks;

import net.minecraft.block.BlockPlanks;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LeafSaplingDropTest {
    private static final int ROLLS = 4000;
    private static final ItemStack BIRCH_SAPLING = new ItemStack(Blocks.SAPLING, 1, BlockPlanks.EnumType.BIRCH.getMetadata());

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    // A null world makes vanilla roll with a fresh Random, the same path as leaf decay and breaking.
    @Test
    void leavesDropTheirSaplingAboutOneTimeInTwenty() {
        BlockShearableLeavesBase leaves = new BlockShearableLeavesBase("sapling_test_leaves", 0,
                () -> Blocks.LEAVES, BIRCH_SAPLING::copy, 0.05);
        int saplings = 0;
        for (int i = 0; i < ROLLS; i++) {
            NonNullList<ItemStack> drops = NonNullList.create();
            leaves.getDrops(drops, null, BlockPos.ORIGIN, leaves.getDefaultState(), 0);
            for (ItemStack drop : drops) {
                assertTrue(ItemStack.areItemStacksEqual(BIRCH_SAPLING, drop), drop.toString());
                saplings++;
            }
        }
        assertTrue(saplings > 120 && saplings < 280, "saplings: " + saplings);
    }

    @Test
    void leavesWithoutASaplingDropNothing() {
        BlockShearableLeavesBase leaves = new BlockShearableLeavesBase("sapling_test_bare_leaves", 0,
                () -> Blocks.LEAVES, () -> ItemStack.EMPTY, 0.0);
        NonNullList<ItemStack> drops = NonNullList.create();
        for (int i = 0; i < ROLLS; i++) {
            leaves.getDrops(drops, null, BlockPos.ORIGIN, leaves.getDefaultState(), 3);
        }
        assertEquals(0, drops.size());
    }
}
