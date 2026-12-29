package windanesz.byg.registry;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.datafix.FixTypes;
import net.minecraft.util.datafix.IFixableData;
import net.minecraft.world.chunk.NibbleArray;
import net.minecraftforge.common.util.ModFixs;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import windanesz.byg.BiomesYouGo;
import windanesz.byg.blocks.BlockDirectionalLogBase;

import java.util.HashMap;
import java.util.Map;

public final class ModDataFixes {
    private static final int VERSION = 2;

    private ModDataFixes() {
    }

    public static void register() {
        ModFixs fixes = FMLCommonHandler.instance().getDataFixer().init(BiomesYouGo.MODID, VERSION);
        fixes.registerFix(FixTypes.STRUCTURE, new LogAxisFix());
        fixes.registerFix(FixTypes.CHUNK, new RemovedGlowshroomFix());
        fixes.registerFix(FixTypes.ITEM_INSTANCE, new RemovedGlowshroomItemFix());
    }

    // Saved stacks name their item, and the small and medium glowshroom items are gone.
    static final class RemovedGlowshroomItemFix implements IFixableData {
        @Override
        public int getFixVersion() {
            return 2;
        }

        @Override
        public NBTTagCompound fixTagCompound(NBTTagCompound compound) {
            if (compound.hasKey("id", 8)) {
                ResourceLocation full = ModBlocks.removedGlowshroomSize(new ResourceLocation(compound.getString("id")));
                if (full != null) {
                    compound.setString("id", full.toString());
                }
            }
            return compound;
        }
    }

    // Forge can't remap an old block id onto a block that already has one, so chunks saved with the small or medium
    // glowshrooms swap their ids for the full size when they load.
    static final class RemovedGlowshroomFix implements IFixableData {
        @Override
        public int getFixVersion() {
            return 2;
        }

        @Override
        public NBTTagCompound fixTagCompound(NBTTagCompound compound) {
            Map<Integer, Integer> ids = new HashMap<>();
            for (String name : ModBlocks.REMOVED_GLOWSHROOMS) {
                ResourceLocation old = new ResourceLocation(BiomesYouGo.MODID, name);
                ResourceLocation full = ModBlocks.removedGlowshroomSize(old);
                if (ForgeRegistries.BLOCKS.containsKey(old) && ForgeRegistries.BLOCKS.containsKey(full)) {
                    ids.put(Block.getIdFromBlock(ForgeRegistries.BLOCKS.getValue(old)), Block.getIdFromBlock(ForgeRegistries.BLOCKS.getValue(full)));
                }
            }
            if (ids.isEmpty()) {
                return compound;
            }
            NBTTagList sections = compound.getCompoundTag("Level").getTagList("Sections", 10);
            for (int i = 0; i < sections.tagCount(); i++) {
                replaceIds(sections.getCompoundTagAt(i), ids);
            }
            return compound;
        }

        // Metadata is left alone, as every glowshroom size stores its facing the same way.
        static void replaceIds(NBTTagCompound section, Map<Integer, Integer> ids) {
            byte[] blocks = section.getByteArray("Blocks");
            NibbleArray add = section.hasKey("Add", 7) ? new NibbleArray(section.getByteArray("Add")) : null;
            boolean addCreated = false;
            for (int i = 0; i < blocks.length; i++) {
                Integer newId = ids.get((blocks[i] & 255) | (add == null ? 0 : add.getFromIndex(i) << 8));
                if (newId == null) {
                    continue;
                }
                blocks[i] = (byte) (newId & 255);
                if (add == null && newId > 255) {
                    add = new NibbleArray();
                    addCreated = true;
                }
                if (add != null) {
                    add.setIndex(i, (newId >> 8) & 15);
                }
            }
            if (addCreated) {
                section.setByteArray("Add", add.getData());
            }
        }
    }

    // Structures saved the logs with the facing they used to have, which a vanilla-style log would silently drop and stand upright.
    // Placed blocks need no fix, as the logs read their old metadata back as the same axis.
    static final class LogAxisFix implements IFixableData {
        @Override
        public int getFixVersion() {
            return 1;
        }

        @Override
        public NBTTagCompound fixTagCompound(NBTTagCompound compound) {
            NBTTagList palette = compound.getTagList("palette", 10);
            for (int i = 0; i < palette.tagCount(); i++) {
                NBTTagCompound entry = palette.getCompoundTagAt(i);
                NBTTagCompound properties = entry.getCompoundTag("Properties");
                if (!properties.hasKey("facing", 8)) {
                    continue;
                }
                Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(entry.getString("Name")));
                if (block instanceof BlockDirectionalLogBase) {
                    properties.setString("axis", axisOf(properties.getString("facing")));
                    properties.removeTag("facing");
                }
            }
            return compound;
        }

        static String axisOf(String facing) {
            switch (facing) {
                case "down":
                case "up":
                    return "x";
                case "west":
                case "east":
                    return "z";
                default:
                    return "y";
            }
        }
    }
}
