package windanesz.byg.biome;

import net.minecraft.init.Blocks;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.WorldGenAbstractTree;
import windanesz.byg.worldgen.treegenerator.BygTrees;

import java.util.Random;

public class BiomeAlliumFields
        extends Biome {

    public BiomeAlliumFields() {
        super(new Biome.BiomeProperties("Allium Fields").setRainfall(0.6f).setBaseHeight(0.25f).setHeightVariation(0.15f).setTemperature(0.8f));
        this.setRegistryName("byg_allium_fields");
        this.topBlock = Blocks.GRASS.getDefaultState();
        this.fillerBlock = Blocks.DIRT.getStateFromMeta(0);
        this.decorator.generateFalls = true;
        this.decorator.treesPerChunk = 0;
        this.decorator.flowersPerChunk = 0;
        this.decorator.grassPerChunk = 20;
        this.decorator.deadBushPerChunk = 0;
        this.decorator.mushroomsPerChunk = 0;
        this.decorator.bigMushroomsPerChunk = 0;
        this.decorator.reedsPerChunk = 15;
        this.decorator.cactiPerChunk = 0;
        this.decorator.sandPatchesPerChunk = 15;
        this.decorator.gravelPatchesPerChunk = 0;
    }

    public WorldGenAbstractTree getRandomTreeFeature(Random rand) {
        if (!windanesz.byg.Config.isWoodSetEnabled("jacaranda")) {
            return TREE_FEATURE;
        }
        return rand.nextInt(3) != 0 ? BygTrees.JACARANDA_LARGE : BygTrees.JACARANDA;
    }

}
