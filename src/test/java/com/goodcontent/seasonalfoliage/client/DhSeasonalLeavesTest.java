package com.goodcontent.seasonalfoliage.client;

import com.goodcontent.seasonalfoliage.catalogue.SpeciesProfile.Habit;
import com.goodcontent.seasonalfoliage.network.SeasonalNetwork.VisualProfile;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DhSeasonalLeavesTest {
    private static VisualProfile profile(Habit habit) {
        return new VisualProfile(null, 0.5, 1, 7, 9, 0, 0, 0, "none", habit);
    }

    private static boolean hidden(double phase, VisualProfile... owners) {
        Map<String, Boolean> decisions = new HashMap<>();
        for (var owner : owners) DhSeasonalLeaves.vote(decisions, "leaves", owner, phase);
        return decisions.get("leaves");
    }

    @Test void suppressOnlyDuringFullDormancy() {
        var oak = profile(Habit.TEMPERATE);
        assertTrue(hidden(9, oak));
        assertTrue(hidden(11.99, oak));
        assertTrue(hidden(0, oak));
        assertTrue(hidden(0.5, oak));
        assertFalse(hidden(0.51, oak));
        assertFalse(hidden(4, oak));
        assertFalse(hidden(8.99, oak));
        assertFalse(hidden(Double.NaN, oak));
    }

    @Test void anyUnknownOrNonDeciduousOwnerPreservesSharedLeaves() {
        var oak = profile(Habit.TEMPERATE);
        assertTrue(hidden(10, oak, oak));
        assertFalse(hidden(10, oak, null));
        for (var habit : new Habit[]{Habit.EVERGREEN, Habit.TROPICAL, Habit.UNCHANGED}) {
            assertFalse(hidden(10, profile(habit), oak));
            assertFalse(hidden(10, oak, profile(habit)));
        }
        var late = new VisualProfile(null, 1, 1, 8, 11, 0, 0, 0, "none", Habit.TEMPERATE);
        assertFalse(hidden(10, oak, late));
        assertTrue(hidden(11, oak, late));
    }

    @Test void refreshCoalescesRetriesAndStopsOnDisconnect() {
        var refresh = new DhSeasonalLeaves.Refresh();
        assertFalse(refresh.due());
        for (int i = 0; i < 19; i++) {
            refresh.changed();
            assertFalse(refresh.due());
        }
        assertTrue(refresh.due());
        assertFalse(refresh.due());
        refresh.retry();
        for (int i = 0; i < 99; i++) assertFalse(refresh.due());
        assertTrue(refresh.due());
        refresh.changed();
        refresh.reset();
        for (int i = 0; i < 100; i++) assertFalse(refresh.due());
    }

    @Test void renderHookUsesActiveLoaderInsteadOfTheFabricWrapper() throws IOException {
        var node = new ClassNode();
        try (var stream = getClass().getResourceAsStream("/com/goodcontent/seasonalfoliage/mixin/client/DhSeasonalLeavesMixin.class")) {
            assertNotNull(stream);
            new ClassReader(stream).accept(node, ClassReader.SKIP_FRAMES);
        }
        int calls = 0;
        for (var method : node.methods) for (var insn : method.instructions) {
            if (insn instanceof org.objectweb.asm.tree.FieldInsnNode field)
                assertNotEquals("com/seibel/distanthorizons/common/wrappers/block/BlockStateWrapper", field.owner);
            if (insn instanceof MethodInsnNode call && call.name.equals("getAirBlockStateWrapper")) {
                assertEquals("com/seibel/distanthorizons/core/wrapperInterfaces/IWrapperFactory", call.owner);
                calls++;
            }
        }
        assertEquals(1, calls);
    }

    @Test void pinnedTransformerHasAllSixRenderOnlyLookups() throws IOException {
        var node = new ClassNode();
        try (var stream = getClass().getResourceAsStream("/com/seibel/distanthorizons/core/dataObjects/transformers/FullDataToRenderDataTransformer.class")) {
            assertNotNull(stream);
            new ClassReader(stream).accept(node, ClassReader.SKIP_FRAMES);
        }
        assertTrue(node.fields.stream().anyMatch(field -> field.name.equals("WRAPPER_FACTORY")
                && field.desc.equals("Lcom/seibel/distanthorizons/core/wrapperInterfaces/IWrapperFactory;")));
        Map<String, Integer> reads = new HashMap<>();
        for (var method : node.methods) for (var insn : method.instructions) {
            if (insn instanceof MethodInsnNode call && call.name.equals("getBlockStateWrapper")
                    && call.owner.equals("com/seibel/distanthorizons/core/dataObjects/fullData/FullDataPointIdMap")
                    && call.desc.equals("(I)Lcom/seibel/distanthorizons/core/wrapperInterfaces/block/IBlockStateWrapper;"))
                reads.merge(method.name, 1, Integer::sum);
        }
        assertEquals(Map.of("setRenderColumnView", 1, "applyTopBlockData", 2,
                "getBlockAtY", 1, "isReplacedWithWater", 2), reads);
    }
}
