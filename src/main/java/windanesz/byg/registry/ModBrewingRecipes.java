package windanesz.byg.registry;

import net.minecraft.init.Items;
import net.minecraft.init.PotionTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionUtils;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.common.brewing.IBrewingRecipe;
import windanesz.byg.Config;

public final class ModBrewingRecipes {
    private ModBrewingRecipes() {
    }

    public static void init() {
        if (Config.isClarityPotionBrewingEnabled() && Config.isBaobabContentEnabled()) {
            addClarityRecipes();
        }
        if (Config.isRegenerationBrewingEnabled()) {
            addRegenerationRecipe();
        }
    }

    // A recipe of its own because Forge's stack recipes ignore NBT, so they can't tell an Awkward Potion apart.
    // Vanilla's own mixes then turn the result into the long, strong, splash and lingering versions.
    private static void addRegenerationRecipe() {
        BrewingRecipeRegistry.addRecipe(new IBrewingRecipe() {
            @Override
            public boolean isInput(ItemStack input) {
                Item item = input.getItem();
                return (item == Items.POTIONITEM || item == Items.SPLASH_POTION || item == Items.LINGERING_POTION)
                        && PotionUtils.getPotionFromItem(input) == PotionTypes.AWKWARD;
            }

            @Override
            public boolean isIngredient(ItemStack ingredient) {
                return ingredient.getItem() == ModItems.rich_mineral_salts;
            }

            @Override
            public ItemStack getOutput(ItemStack input, ItemStack ingredient) {
                if (!isInput(input) || !isIngredient(ingredient)) {
                    return ItemStack.EMPTY;
                }
                return PotionUtils.addPotionToItemStack(new ItemStack(input.getItem()), PotionTypes.REGENERATION);
            }
        });
    }

    private static void addClarityRecipes() {
        ItemStack clarityPotion = PotionUtils.addPotionToItemStack(new ItemStack(Items.POTIONITEM), ModPotions.clarity_potion);
        ItemStack claritySplashPotion = PotionUtils.addPotionToItemStack(new ItemStack(Items.SPLASH_POTION), ModPotions.clarity_potion);
        ItemStack clarityLingeringPotion = PotionUtils.addPotionToItemStack(new ItemStack(Items.LINGERING_POTION), ModPotions.clarity_potion);

        BrewingRecipeRegistry.addRecipe(
                new ItemStack(Items.POTIONITEM),
                new ItemStack(ModItems.baobab_powder),
                clarityPotion);
        BrewingRecipeRegistry.addRecipe(
                clarityPotion,
                new ItemStack(Items.GUNPOWDER),
                claritySplashPotion);
        BrewingRecipeRegistry.addRecipe(
                claritySplashPotion,
                new ItemStack(Items.DRAGON_BREATH),
                clarityLingeringPotion);
    }
}
