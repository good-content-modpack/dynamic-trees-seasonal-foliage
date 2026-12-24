package com.goodcontent.seasonalfoliage.client;

import com.goodcontent.seasonalfoliage.network.SeasonalNetwork.VisualProfile;
import com.ferreusveritas.dynamictrees.block.branch.BranchBlock;
import com.ferreusveritas.dynamictrees.block.entity.SpeciesBlockEntity;
import com.ferreusveritas.dynamictrees.block.rooty.RootyBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Resolve shared wood only from DT's synced species roots. No world reads on chunk mesh workers. */
final class SharedBloomBranches {
    private static final int RADIUS = 3, WIDTH = RADIUS * 2 + 1, MAX_WOOD = 128;
    private static final ArrayDeque<BlockPos> pending = new ArrayDeque<>();
    private static final Map<BlockPos, Owner> building = new HashMap<>();
    private static volatile Map<BlockPos, Owner> published = Map.of();
    private static int cursor, centerX, centerZ;
    private record Owner(Block block, VisualProfile profile) {}

    private SharedBloomBranches() {}

    static VisualProfile at(BlockPos pos, Block block) {
        Owner owner = published.get(pos);
        return owner != null && owner.block == block ? owner.profile : null;
    }

    static void reset() {
        cursor = 0;
        pending.clear();
        building.clear();
        published = Map.of();
    }

    static void tick(ClientLevel level, Map<Block, VisualProfile> direct) {
        var player = Minecraft.getInstance().player;
        if (player == null || !ClientCalendar.enabled()) return;
        if (cursor == 0 && published.isEmpty() && ClientCalendar.visualProfiles().values().stream().noneMatch(SharedBloomBranches::blooming))
            return;
        if (cursor == 0) {
            centerX = player.getBlockX() >> 4;
            centerZ = player.getBlockZ() >> 4;
        }
        // One already-loaded chunk and at most two small trees per tick, regardless of view distance.
        if (pending.isEmpty() && cursor < WIDTH * WIDTH) {
            int x = centerX + cursor % WIDTH - RADIUS, z = centerZ + cursor / WIDTH - RADIUS;
            cursor++;
            var chunk = level.getChunkSource().getChunkNow(x, z);
            if (chunk != null) chunk.findBlocks(state -> state.getBlock() instanceof RootyBlock,
                    (pos, state) -> { if (pending.size() < 64) pending.add(pos.immutable()); });
        }
        int remaining = 2;
        for (int i = 0; i < 16 && remaining > 0 && !pending.isEmpty(); i++) {
            BlockPos root = pending.removeFirst();
            if (!level.hasChunkAt(root)) continue;
            var state = level.getBlockState(root);
            if (!(state.getBlock() instanceof RootyBlock soil)) continue;
            BlockPos trunk = root.relative(soil.getTrunkDirection(level, root));
            if (!level.hasChunkAt(trunk) || !(level.getBlockState(trunk).getBlock() instanceof BranchBlock branch)
                    || direct.containsKey(branch)) continue;
            // Never substitute the common species while a variant's update tag is still in flight.
            var species = state.getValue(RootyBlock.IS_VARIANT)
                    ? (level.getBlockEntity(root) instanceof SpeciesBlockEntity be ? be.getSpecies() : null)
                    : soil.getSpecies(state, level, root);
            if (species == null || species.getRegistryName() == null || branch.getFamily() != species.getFamily()) continue;
            VisualProfile profile = ClientCalendar.visualProfile(species.getRegistryName());
            if (!blooming(profile)) continue;
            remaining--;
            Owner owner = new Owner(branch, profile);
            for (BlockPos wood : connected(root, trunk, pos -> classify(level, pos, branch))) {
                building.put(wood, owner);
            }
        }
        if (cursor < WIDTH * WIDTH || !pending.isEmpty()) return;
        cursor = 0;
        Map<BlockPos, Owner> old = published;
        published = Map.copyOf(building);
        building.clear();
        // A season transition may have already rebaked the native model before this sweep finished.
        var dirty = new HashSet<SectionPos>();
        old.forEach((pos, owner) -> { if (!owner.equals(published.get(pos))) dirty.add(SectionPos.of(pos)); });
        published.forEach((pos, owner) -> { if (!owner.equals(old.get(pos))) dirty.add(SectionPos.of(pos)); });
        for (var section : dirty) Minecraft.getInstance().levelRenderer.setSectionDirty(section.x(), section.y(), section.z());
    }

    private static boolean blooming(VisualProfile profile) {
        var stage = ClientCalendar.visualStage(profile);
        return stage == ClientCalendar.VisualStage.SPARSE_BLOOM || stage == ClientCalendar.VisualStage.FULL_BLOOM;
    }

    enum Part { WOOD, OTHER, ROOT, UNKNOWN }

    private static Part classify(ClientLevel level, BlockPos pos, BranchBlock branch) {
        if (!level.hasChunkAt(pos)) return Part.UNKNOWN;
        BlockState state = level.getBlockState(pos);
        if (state.is(branch)) return Part.WOOD;
        if (state.getBlock() instanceof RootyBlock) return Part.ROOT;
        return Part.OTHER;
    }

    // Reject incomplete components and trees that touch another root. Never paint from proximity.
    static Set<BlockPos> connected(BlockPos root, BlockPos trunk, Function<BlockPos, Part> read) {
        var wood = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        if (read.apply(trunk) != Part.WOOD) return Set.of();
        wood.add(trunk);
        queue.add(trunk);
        while (!queue.isEmpty()) {
            var current = queue.removeFirst();
            for (var direction : Direction.values()) {
                var pos = current.relative(direction);
                if (pos.equals(root) || wood.contains(pos)) continue;
                switch (read.apply(pos)) {
                    case ROOT, UNKNOWN -> { return Set.of(); }
                    case WOOD -> {
                        if (wood.size() >= MAX_WOOD) return Set.of();
                        wood.add(pos);
                        queue.add(pos);
                    }
                    case OTHER -> { }
                }
            }
        }
        return wood;
    }
}
