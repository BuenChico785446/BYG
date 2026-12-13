package windanesz.byg.worldgen;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.init.Biomes;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;

class RiverReedDryLandTest {

    private static final BlockPos BANK = new BlockPos(100, 63, 100);

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    @Test
    void desertsAndMesasAreDryLand() {
        Biome[] dry = {Biomes.DESERT, Biomes.DESERT_HILLS, Biomes.MUTATED_DESERT, Biomes.MESA, Biomes.MESA_ROCK,
                Biomes.MESA_CLEAR_ROCK, Biomes.MUTATED_MESA, Biomes.MUTATED_MESA_ROCK, Biomes.MUTATED_MESA_CLEAR_ROCK};
        for (Biome biome : dry) {
            assertTrue(VanillaBiomeWorldgen.isDryLand(biome), biome.getBiomeName());
        }
    }

    @Test
    void greenAndWetLandIsNotDry() {
        Biome[] green = {Biomes.RIVER, Biomes.PLAINS, Biomes.FOREST, Biomes.SAVANNA, Biomes.SWAMPLAND, Biomes.BEACH,
                Biomes.JUNGLE, Biomes.TAIGA};
        for (Biome biome : green) {
            assertFalse(VanillaBiomeWorldgen.isDryLand(biome), biome.getBiomeName());
        }
    }

    @Test
    void riverThroughPlainsKeepsItsReeds() {
        assertFalse(VanillaBiomeWorldgen.isInDryCountry(pos -> pos.getX() < BANK.getX() + 3 ? Biomes.RIVER : Biomes.PLAINS, BANK));
    }

    @Test
    void riverThroughDesertLosesItsReeds() {
        assertTrue(VanillaBiomeWorldgen.isInDryCountry(pos -> pos.getX() < BANK.getX() + 3 ? Biomes.RIVER : Biomes.DESERT, BANK));
        assertTrue(VanillaBiomeWorldgen.isInDryCountry(pos -> pos.getZ() > BANK.getZ() - 5 ? Biomes.RIVER : Biomes.MESA, BANK));
    }

    @Test
    void desertFarFromTheBankDoesNotCount() {
        assertFalse(VanillaBiomeWorldgen.isInDryCountry(pos -> pos.getX() < BANK.getX() + 12 ? Biomes.RIVER : Biomes.DESERT, BANK));
    }
}
