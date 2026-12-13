package windanesz.byg.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

class BygTreePlacementTest {

    @Test
    void wholePopulatedAreaNamesTheChunkBeingPopulated() {
        for (int offset = 8; offset <= 23; offset++) {
            assertEquals(new ChunkPos(3, -2), BygTreePlacement.decoratedChunk(new BlockPos(48 + offset, 70, -32 + offset)));
        }
    }

    @Test
    void negativeCoordinatesRoundDown() {
        assertEquals(new ChunkPos(-1, -1), BygTreePlacement.decoratedChunk(new BlockPos(-8, 64, 7)));
        assertEquals(new ChunkPos(-2, -1), BygTreePlacement.decoratedChunk(new BlockPos(-9, 64, -8)));
    }
}
