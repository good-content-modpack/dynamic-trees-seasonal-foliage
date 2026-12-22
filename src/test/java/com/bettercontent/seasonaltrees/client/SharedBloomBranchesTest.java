package com.bettercontent.seasonaltrees.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static com.bettercontent.seasonaltrees.client.SharedBloomBranches.Part;
import static org.junit.jupiter.api.Assertions.*;

class SharedBloomBranchesTest {
    private static final BlockPos ROOT = new BlockPos(15, 65, 15);
    private static final BlockPos TRUNK = ROOT.above();

    private static Set<BlockPos> trace(Map<BlockPos, Part> blocks) {
        return SharedBloomBranches.connected(ROOT, TRUNK, pos -> blocks.getOrDefault(pos, Part.OTHER));
    }

    @Test void crossesLoadedChunkBoundaryButDoesNotJumpAGapToNearbySpruce() {
        var blocks = new HashMap<BlockPos, Part>();
        blocks.put(ROOT, Part.ROOT);
        blocks.put(TRUNK, Part.WOOD);
        blocks.put(TRUNK.east(), Part.WOOD);
        blocks.put(TRUNK.east(3), Part.WOOD);
        blocks.put(ROOT.east(3), Part.ROOT);
        assertEquals(Set.of(TRUNK, TRUNK.east()), trace(blocks));
        blocks.put(TRUNK.east(2), Part.WOOD);
        assertTrue(trace(blocks).isEmpty(), "two connected roots are not a unique owner");
    }

    @Test void incompleteOrOversizedTreesDoNotPublishPartialOwnership() {
        assertTrue(trace(Map.of()).isEmpty());
        assertTrue(trace(Map.of(TRUNK, Part.WOOD, TRUNK.north(), Part.UNKNOWN)).isEmpty());
        assertTrue(SharedBloomBranches.connected(ROOT, TRUNK, pos -> Part.WOOD).isEmpty());
    }
}
