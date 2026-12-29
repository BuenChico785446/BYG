package windanesz.byg.registry;

import net.minecraft.block.BlockLog;
import net.minecraft.init.Bootstrap;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.chunk.NibbleArray;
import org.junit.jupiter.api.Test;
import windanesz.byg.blocks.BlockDirectionalLogBase;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ModDataFixesTest {

    @Test
    void structuresAndWorldsReadAnOldLogAsTheSameAxis() {
        Bootstrap.register();
        BlockDirectionalLogBase log = new BlockDirectionalLogBase("fix_test_log", 0, false);
        for (EnumFacing facing : EnumFacing.values()) {
            String fromWorld = log.getStateFromMeta(facing.getIndex()).getValue(BlockLog.LOG_AXIS).getName();
            assertEquals(fromWorld, ModDataFixes.LogAxisFix.axisOf(facing.getName()), facing.getName());
        }
    }

    @Test
    void oldGlowshroomIdsBecomeTheFullSizeAndKeepTheirMetadata() {
        NBTTagCompound section = section(new int[]{0x234, 0x2a1, 7}, new int[]{5, 3, 0});
        Map<Integer, Integer> ids = new HashMap<>();
        ids.put(0x234, 0x133);
        ids.put(0x2a1, 0x2b0);
        ModDataFixes.RemovedGlowshroomFix.replaceIds(section, ids);
        assertEquals(0x133, idAt(section, 0));
        assertEquals(0x2b0, idAt(section, 1));
        assertEquals(7, idAt(section, 2));
        NibbleArray data = new NibbleArray(section.getByteArray("Data"));
        assertEquals(5, data.getFromIndex(0));
        assertEquals(3, data.getFromIndex(1));
    }

    @Test
    void aSectionWithoutHighIdsGetsTheAddArrayWhenTheNewIdNeedsIt() {
        NBTTagCompound section = section(new int[]{0x40, 0x41}, new int[]{2, 0});
        section.removeTag("Add");
        Map<Integer, Integer> ids = new HashMap<>();
        ids.put(0x40, 0x307);
        ModDataFixes.RemovedGlowshroomFix.replaceIds(section, ids);
        assertEquals(0x307, idAt(section, 0));
        assertEquals(0x41, idAt(section, 1));
    }

    @Test
    void aSectionWithNothingToReplaceIsLeftWithoutAnAddArray() {
        NBTTagCompound section = section(new int[]{0x40}, new int[]{0});
        section.removeTag("Add");
        ModDataFixes.RemovedGlowshroomFix.replaceIds(section, new HashMap<>());
        assertFalse(section.hasKey("Add"));
    }

    @Test
    void savedStacksOfOldGlowshroomsBecomeTheFullSize() {
        NBTTagCompound stack = new NBTTagCompound();
        stack.setString("id", "byg:medium_purple_glowshroom");
        stack.setByte("Count", (byte) 5);
        new ModDataFixes.RemovedGlowshroomItemFix().fixTagCompound(stack);
        assertEquals("byg:purple_glowshroom", stack.getString("id"));
        assertEquals(5, stack.getByte("Count"));

        NBTTagCompound other = new NBTTagCompound();
        other.setString("id", "minecraft:stone");
        new ModDataFixes.RemovedGlowshroomItemFix().fixTagCompound(other);
        assertEquals("minecraft:stone", other.getString("id"));
    }

    private static NBTTagCompound section(int[] ids, int[] metas) {
        byte[] blocks = new byte[4096];
        NibbleArray add = new NibbleArray();
        NibbleArray data = new NibbleArray();
        for (int i = 0; i < ids.length; i++) {
            blocks[i] = (byte) (ids[i] & 255);
            add.setIndex(i, ids[i] >> 8);
            data.setIndex(i, metas[i]);
        }
        NBTTagCompound section = new NBTTagCompound();
        section.setByteArray("Blocks", blocks);
        section.setByteArray("Add", add.getData());
        section.setByteArray("Data", data.getData());
        return section;
    }

    private static int idAt(NBTTagCompound section, int index) {
        int id = section.getByteArray("Blocks")[index] & 255;
        if (section.hasKey("Add", 7)) {
            id |= new NibbleArray(section.getByteArray("Add")).getFromIndex(index) << 8;
        }
        return id;
    }
}
