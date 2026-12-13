package windanesz.byg.registry;

import net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GlowshroomRemapTest {

    @Test
    void smallAndMediumGlowshroomsBecomeTheFullSize() {
        for (String color : new String[]{"blue", "green", "purple"}) {
            ResourceLocation full = new ResourceLocation("byg", color + "_glowshroom");
            assertEquals(full, ModBlocks.removedGlowshroomSize(new ResourceLocation("byg", "small_" + color + "_glowshroom")));
            assertEquals(full, ModBlocks.removedGlowshroomSize(new ResourceLocation("byg", "medium_" + color + "_glowshroom")));
        }
    }

    @Test
    void otherNamesAreLeftAlone() {
        assertNull(ModBlocks.removedGlowshroomSize(new ResourceLocation("byg", "blue_glowshroom")));
        assertNull(ModBlocks.removedGlowshroomSize(new ResourceLocation("byg", "glowshroom_block_blue")));
        assertNull(ModBlocks.removedGlowshroomSize(new ResourceLocation("byg", "small_ivy")));
        assertNull(ModBlocks.removedGlowshroomSize(new ResourceLocation("othermod", "small_blue_glowshroom")));
    }
}
