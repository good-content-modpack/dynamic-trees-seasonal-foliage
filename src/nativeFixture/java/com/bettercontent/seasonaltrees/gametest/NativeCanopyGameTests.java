package com.bettercontent.seasonaltrees.gametest;

import com.bettercontent.seasonaltrees.BetterSeasonalTrees;
import com.ferreusveritas.dynamictrees.block.leaves.DynamicLeavesBlock;
import com.ferreusveritas.dynamictrees.tree.species.Species;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.bettercontent.seasonaltrees.gametest.SeasonalPilotGameTests.*;

/** Isolate leaf placement and propagation from structural growth and ticket restoration. */
@GameTestHolder(BetterSeasonalTrees.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NativeCanopyGameTests {
    private record Tree(BlockPos root, String name, Map<BlockPos, BlockState> wood,
                        BlockState soil, int original, BlockPos obstruction) {}

    @GameTest(template = "empty", batch = "native_canopy", timeoutTicks = 320)
    public static void bareMatureCanopyFromNativeLeafGrowth(GameTestHelper h) {
        var level = h.getLevel();
        var trees = new ArrayList<Tree>();
        var random = RandomSource.create(78123L);
        h.runAtTickTime(1, () -> {
            setPhase(level, 4.0);
            for (String name : List.of("birch", "cherry")) {
                BlockPos root = h.absolutePos(new BlockPos(10 + trees.size() * 28, 2, 10)).atY(240);
                generate(h, root, name);
                var leaves = find(level, root, true);
                var wood = find(level, root, false);
                h.assertTrue(leaves.size() > 20 && wood.size() >= 5, "Expected a mature " + name);
                for (var pos : leaves.keySet()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                var obstruction = leaves.keySet().iterator().next();
                level.setBlock(obstruction, Blocks.GLASS.defaultBlockState(), 2);
                trees.add(new Tree(root, name, wood, level.getBlockState(root), leaves.size(), obstruction));
            }
        });
        h.runAtTickTime(10, () -> {
            for (Tree tree : trees) {
                h.assertTrue(find(level, tree.root, true).isEmpty(), "Expected a bare crown");
                var properties = Species.REGISTRY.get(new ResourceLocation("dynamictrees", tree.name)).getLeavesProperties();
                var block = properties.getDynamicLeavesBlock().orElseThrow();
                for (var branch : tree.wood.keySet()) for (Direction face : Direction.values()) {
                    var pos = branch.relative(face);
                    if (!level.getBlockState(pos).isAir()) continue;
                    int hydration = block.getHydrationLevelFromNeighbors(level, pos, properties);
                    if (hydration > 0) block.growLeavesIfLocationIsSuitable(level, properties, pos, hydration);
                }
                int seeds = find(level, tree.root, true).size();
                System.out.println("CANOPY_SEEDS " + tree.name + " count=" + seeds);
                h.assertTrue(seeds > 0, "No native seed leaves " + tree.name);
            }
        });
        // Accelerate native updates, not the passage of seasons. No root ticks or growth signals requested.
        for (int tick = 15; tick <= 165; tick += 5) h.runAtTickTime(tick, () -> {
            for (Tree tree : trees) for (var pos : find(level, tree.root, true).keySet()) {
                var state = level.getBlockState(pos);
                if (state.getBlock() instanceof DynamicLeavesBlock leaves)
                    leaves.updateLeaves(level, pos, state, random, false);
            }
        });
        h.runAtTickTime(180, () -> {
            for (Tree tree : trees) {
                int count = find(level, tree.root, true).size();
                System.out.println("CANOPY_RECOVERY " + tree.name + " before=" + tree.original + " after=" + count);
                h.assertTrue(count * 2 >= tree.original, "Failed to rebuild half the mature crown " + tree.name);
                h.assertTrue(tree.wood.equals(find(level, tree.root, false)), "Wood changed " + tree.name);
                h.assertTrue(level.getBlockState(tree.root) == tree.soil, "Root changed " + tree.name);
                h.assertTrue(level.getBlockState(tree.obstruction).is(Blocks.GLASS), "Obstruction replaced");
                h.assertTrue(!java.nio.file.Files.exists(level.getServer().getWorldPath(
                        net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data/better_seasonal_trees_tickets.dat")),
                        "Unexpected seasonal ticket file");
            }
            h.succeed();
        });
    }
}
