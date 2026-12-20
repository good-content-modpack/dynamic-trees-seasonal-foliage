package com.bettercontent.seasonaltrees.gametest;

import com.bettercontent.seasonaltrees.BetterSeasonalTrees;
import com.bettercontent.seasonaltrees.runtime.SeasonalRuntime;
import com.ferreusveritas.dynamictrees.block.branch.BranchBlock;
import com.ferreusveritas.dynamictrees.block.leaves.DynamicLeavesBlock;
import com.ferreusveritas.dynamictrees.block.rooty.RootyBlock;
import com.ferreusveritas.dynamictrees.tree.species.Species;
import com.ferreusveritas.dynamictrees.util.LevelContext;
import com.ferreusveritas.dynamictrees.util.SafeChunkBounds;
import com.ferreusveritas.dynamictrees.worldgen.GenerationContext;
import com.ferreusveritas.dynamictrees.worldgen.JoCode;
import com.ferreusveritas.dynamictrees.worldgen.JoCodeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import sereneseasons.api.season.SeasonHelper;
import sereneseasons.season.SeasonHandler;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Serial native safety cases: the calendar is dimension-global, and no player world is touched. */
@GameTestHolder(BetterSeasonalTrees.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SeasonalSafetyGameTests {
    private static final ResourceLocation BIRCH = new ResourceLocation("dynamictrees:birch");
    private static final int PRUNED = 0, STONE = 1, FLUID = 2, REPLACED_ROOT = 3, REMOVED_BRANCH = 4;

    private SeasonalSafetyGameTests() { }

    @GameTest(batch = "seasonal_safety", template = "safety", timeoutTicks = 2400)
    public static void nativePruningObstructionAndTopologySafety(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        List<BlockPos> roots = new ArrayList<>();
        for (int index = 0; index < 5; index++)
            roots.add(h.absolutePos(new BlockPos(128 + index * 32, 2, 10)).atY(220));
        Set<ChunkPos> ownedForcedChunks = new LinkedHashSet<>();
        List<Map<BlockPos, BlockState>> summerLeaves = new ArrayList<>();
        BlockPos[] prunedLeaf = new BlockPos[1];
        BlockPos[] restoredLeaf = new BlockPos[1];
        BlockPos[] stonePos = new BlockPos[1];
        BlockPos[] waterPos = new BlockPos[1];
        BlockPos[] cutBranch = new BlockPos[1];

        h.runAtTickTime(1, () -> {
            setPhase(level, 4.0);
            for (int index = 0; index < roots.size(); index++)
                generate(h, roots.get(index), index, ownedForcedChunks);
        });
        // Native hydration maintenance removes unqualified JoCode edge leaves without
        // stochastic age() regrowth, before any baseline or seasonal capture is taken.
        for (int settleTick : new int[]{10, 20, 30, 40, 50, 60, 70, 75}) h.runAtTickTime(settleTick, () -> {
            for (BlockPos root : roots) for (var entry : findLeaves(level, root).entrySet()) {
                BlockState state = level.getBlockState(entry.getKey());
                if (state.getBlock() instanceof DynamicLeavesBlock leaves) {
                    leaves.updateHydro(level, entry.getKey(), state, false);
                    BlockState hydrated = level.getBlockState(entry.getKey());
                    if (hydrated.getBlock() instanceof DynamicLeavesBlock live)
                        live.removeIfLightIsInadequate(hydrated, level, entry.getKey(), level.random);
                }
            }
        });
        h.runAtTickTime(80, () -> {
            for (BlockPos root : roots) {
                Map<BlockPos, BlockState> leaves = findLeaves(level, root);
                h.assertTrue(leaves.size() >= 20, "Native birch canopy too small at " + root);
                h.assertTrue(findBranches(level, root).size() >= 5, "Native birch wood too small at " + root);
                for (var entry : leaves.entrySet()) {
                    DynamicLeavesBlock block = (DynamicLeavesBlock) entry.getValue().getBlock();
                    h.assertTrue(block.getHydrationLevelFromNeighbors(level, entry.getKey(),
                            block.getProperties(entry.getValue())) > 0,
                        "Unqualified native baseline leaf at " + entry.getKey());
                    h.assertTrue(block.hasAdequateLight(entry.getValue(), level,
                            block.getProperties(entry.getValue()), entry.getKey()),
                        "Native baseline leaf has inadequate survival light at " + entry.getKey());
                }
                summerLeaves.add(leaves);
            }
            prunedLeaf[0] = summerLeaves.get(PRUNED).keySet().stream()
                    .max(Comparator.comparingInt(BlockPos::getY)).orElseThrow();
            h.assertTrue(level.destroyBlock(prunedLeaf[0], false), "Pre-shed pruning failed");
            for (BlockPos root : roots) {
                h.assertTrue(SeasonalRuntime.ensureTracked(level, root), "Native root not tracked at " + root);
            }
            setPhase(level, 9.1);
        });
        h.runAtTickTime(800, () -> {
            for (int index = 0; index < roots.size(); index++) {
                BlockPos root = roots.get(index);
                h.assertTrue(level.hasChunkAt(root), "Winter root chunk unloaded at " + root);
                BlockState rootState = level.getBlockState(root);
                h.assertTrue(rootState.getBlock() instanceof RootyBlock,
                    "Winter native root block missing at " + root + ": " + rootState);
                RootyBlock rootBlock = (RootyBlock) rootState.getBlock();
                BlockPos trunk = root.relative(rootBlock.getTrunkDirection(level, root));
                h.assertTrue(level.hasChunkAt(trunk), "Winter trunk chunk unloaded at " + trunk);
                BlockState trunkState = level.getBlockState(trunk);
                h.assertTrue(trunkState.getBlock() instanceof BranchBlock,
                    "Winter native trunk missing at " + trunk + ": " + trunkState);
                h.assertTrue(findLeaves(level, root).isEmpty(), "Winter canopy still has leaves at " + root);
            }
            stonePos[0] = direct(level, summerLeaves.get(STONE));
            waterPos[0] = direct(level, summerLeaves.get(FLUID));
            h.assertTrue(level.setBlock(stonePos[0], Blocks.STONE.defaultBlockState(), 3),
                "Stone obstruction placement failed");
            h.assertTrue(level.setBlock(waterPos[0], Blocks.WATER.defaultBlockState(), 3),
                "Fluid obstruction placement failed");

            BlockPos replacement = roots.get(REPLACED_ROOT);
            BlockState originalRoot = level.getBlockState(replacement);
            h.assertTrue(originalRoot.getBlock() instanceof RootyBlock, "Native root absent before replacement");
            h.assertTrue(level.setBlock(replacement, Blocks.AIR.defaultBlockState(), 3),
                "Root-to-air replacement failed");
            h.assertTrue(!SeasonalRuntime.inspectSnapshot(level, replacement).tracked(), "Removed root retained");
            h.assertTrue(level.setBlock(replacement, originalRoot, 3), "Same-root replacement failed");
            h.assertTrue(SeasonalRuntime.ensureTracked(level, replacement), "Replacement root not tracked");

            cutBranch[0] = findBranches(level, roots.get(REMOVED_BRANCH)).keySet().stream()
                    .max(Comparator.comparingInt(BlockPos::getY)).orElseThrow();
            BlockState originalBranch = level.getBlockState(cutBranch[0]);
            h.assertTrue(originalBranch.getBlock() instanceof BranchBlock,
                "Dependent native branch absent before cut");
            h.assertTrue(level.setBlock(cutBranch[0], Blocks.AIR.defaultBlockState(), 2),
                "True branch removal failed");
            h.assertTrue(level.getBlockState(cutBranch[0]).isAir(), "Cut branch remained present");
            setPhase(level, 0.4);
        });
        h.runAtTickTime(1700, () -> {
            for (int i=0;i<roots.size();i++)
                h.assertTrue(findLeaves(level, roots.get(i)).size() > 0, "Living canopy did not recover " + i);
            h.assertTrue(level.getBlockState(stonePos[0]).is(Blocks.STONE), "Stone overwritten");
            h.assertTrue(level.getBlockState(waterPos[0]).getFluidState().isSource(), "Water overwritten");
            h.assertTrue(!(level.getBlockState(cutBranch[0]).getBlock() instanceof BranchBlock), "Pruned wood grew back");
            restoredLeaf[0] = direct(level, findLeaves(level, roots.get(PRUNED)));
            h.assertTrue(level.destroyBlock(restoredLeaf[0], false), "Restored leaf break failed");
            setPhase(level, 0.5);
            h.assertTrue(SeasonalRuntime.ensureTracked(level, roots.get(PRUNED)), "Living root not admitted for reconciliation");
        });
        h.runAtTickTime(1900, () -> {
            h.assertTrue(level.getBlockState(restoredLeaf[0]).getBlock() instanceof DynamicLeavesBlock, "Living twig failed to replace picked leaf");
            setPhase(level, 4.0);
            // The disposable fixture owns only tickets it added. GameTest's own
            // forced chunks (and any pre-existing tickets) are left untouched.
            for (ChunkPos chunk : ownedForcedChunks) {
                h.assertTrue(level.getForcedChunks().contains(chunk.toLong()),
                    "Fixture-owned chunk ticket vanished before cleanup: " + chunk);
                h.assertTrue(level.setChunkForced(chunk.x, chunk.z, false),
                    "Could not release fixture-owned chunk ticket: " + chunk);
            }
            ownedForcedChunks.clear();
            h.succeed();
        });
    }

    private static BlockPos direct(ServerLevel level, Map<BlockPos, BlockState> leaves) {
        return leaves.keySet().stream().filter(p -> java.util.Arrays.stream(Direction.values())
                .anyMatch(d -> level.getBlockState(p.relative(d)).getBlock() instanceof BranchBlock))
                .max(Comparator.comparingInt(BlockPos::getY)).orElseThrow();
    }
    private static void setPhase(ServerLevel level, double phase) {
        var data = SeasonHandler.getSeasonSavedData(level);
        int duration = SeasonHelper.getSeasonState(level).getSubSeasonDuration();
        data.seasonCycleTicks = (int) (phase * duration);
        data.setDirty();
        SeasonHandler.sendSeasonUpdate(level);
    }

    private static void generate(GameTestHelper h, BlockPos root, int index,
                                 Set<ChunkPos> ownedForcedChunks) {
        ServerLevel level = h.getLevel();
        // GameTest forceLoadChunks covers only a 3x3 area around the template
        // origin even with a wide SNBT. These are fixture workload controls,
        // never addon runtime behavior; only newly forced tickets are owned.
        for (int cx = (root.getX() >> 4) - 2; cx <= (root.getX() >> 4) + 2; cx++)
            for (int cz = (root.getZ() >> 4) - 2; cz <= (root.getZ() >> 4) + 2; cz++) {
                ChunkPos chunk = new ChunkPos(cx, cz);
                if (!level.getForcedChunks().contains(chunk.toLong())) {
                    h.assertTrue(level.setChunkForced(cx, cz, true),
                        "Could not force isolated fixture chunk " + chunk);
                    ownedForcedChunks.add(chunk);
                }
                level.getChunk(cx, cz);
            }
        for (BlockPos p : BlockPos.betweenClosed(root.offset(-10, 0, -10), root.offset(10, 0, 10)))
            level.setBlock(p, Blocks.DIRT.defaultBlockState(), 2);
        Species species = Species.REGISTRY.get(BIRCH);
        h.assertTrue(species != null, "Native Dynamic Trees birch registry entry absent");
        var codes = JoCodeRegistry.getCodes(species.getRegistryName());
        int radius = codes.keySet().stream().min(Comparator.comparingInt(r -> Math.abs(r - 5))).orElseThrow();
        JoCode code = codes.get(radius).get(0);
        level.random.setSeed(8675309L + index * 104729L);
        new JoCode(code.toString()).setCareful(true).generate(new GenerationContext(
            LevelContext.create(level), species, root, root.mutable(), level.getBiome(root),
            Direction.NORTH, radius, SafeChunkBounds.ANY));
        h.assertTrue(level.getBlockState(root).getBlock() instanceof RootyBlock,
            "Native JoCode did not create birch root at " + root);
    }

    private static Map<BlockPos, BlockState> findLeaves(ServerLevel level, BlockPos root) {
        return find(level, root, true);
    }

    private static Map<BlockPos, BlockState> findBranches(ServerLevel level, BlockPos root) {
        return find(level, root, false);
    }

    private static Map<BlockPos, BlockState> find(ServerLevel level, BlockPos root, boolean leaves) {
        Map<BlockPos, BlockState> result = new LinkedHashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(root.offset(-10, 0, -10), root.offset(10, 30, 10))) {
            BlockState state = level.getBlockState(pos);
            if (leaves ? state.getBlock() instanceof DynamicLeavesBlock : state.getBlock() instanceof BranchBlock)
                result.put(pos.immutable(), state);
        }
        return result;
    }
}
