package com.bettercontent.seasonaltrees.client;

import com.bettercontent.seasonaltrees.scheduler.ArchwoodCalendar;

import com.bettercontent.seasonaltrees.network.SeasonalNetwork.VisualProfile;
import com.bettercontent.seasonaltrees.network.SeasonalNetwork.VisualProfilesPacket;
import com.bettercontent.seasonaltrees.catalogue.SpeciesProfile.Habit;
import com.ferreusveritas.dynamictrees.tree.species.Species;
import sereneseasons.api.season.SeasonHelper;
import com.ferreusveritas.dynamictrees.block.branch.BasicBranchBlock;
import com.ferreusveritas.dynamictrees.block.leaves.DynamicLeavesBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.concurrent.ThreadLocalRandom;
import java.util.HashSet;

/** Cosmetic only. The calendar and species catalogue are the only server inputs. */
@Mod.EventBusSubscriber(modid = "better_seasonal_trees", bus = Mod.EventBusSubscriber.Bus.FORGE,
        value = Dist.CLIENT)
public final class ClientCalendar {
    public enum VisualStage { ORIGINAL, GREEN, AUTUMN, WINTER, SPARSE_BLOOM, FULL_BLOOM }

    private static volatile double phase;
    private static volatile boolean enabled;
    private static volatile long profileRevision = -1;
    private static volatile Map<ResourceLocation, VisualProfile> visualProfiles = Map.of();
    private static volatile Map<Block, VisualProfile> visuals = Map.of();
    private static volatile Map<Block, VisualProfile> natural = Map.of();
    private static Set<Block> changed = Set.of();
    private static final Deque<DirtySection> SECTION_REFRESHES = new ArrayDeque<>();
    private static volatile ResourceLocation calendarDimension;
    private static ClientLevel lastLevel;
    private static int refreshIndex = -1;
    private static int refreshCenterX, refreshCenterZ, refreshRadius;
    private static ClientLevel refreshLevel;
    private static double refreshFromPhase = Double.NaN;

    private ClientCalendar() {}

    public static boolean enabled() { return enabled; }
    public static double phase() { return phase; }
    public static long profileRevision() { return profileRevision; }
    public static Map<ResourceLocation, VisualProfile> visualProfiles() { return visualProfiles; }
    public static VisualProfile visualProfile(ResourceLocation species) { return visualProfiles.get(species); }

    public static VisualProfile visualAt(BlockPos pos, BlockState state) {
        if (!enabled) return null;
        Block block = state.getBlock();
        VisualProfile profile = visuals.get(block);
        if (profile == null && block instanceof BasicBranchBlock) profile = SharedBloomBranches.at(pos, block);
        if (profile == null && natural.containsKey(block) && net.minecraft.world.level.Level.OVERWORLD.location().equals(calendarDimension)
                && NaturalCanopies.eligible(state)) profile = natural.get(block);
        if (profile == null) return null;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().location().equals(calendarDimension)) return null;
        if (profile.habit() == Habit.TROPICAL && (!level.hasChunkAt(pos)
                || !SeasonHelper.usesTropicalSeasons(level.getBiome(pos)))) return null;
        return profile;
    }

    public static VisualStage visualStage(ResourceLocation id) { return visualStage(visualProfiles.get(id)); }
    public static boolean ownsBranch(BlockPos pos) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !level.hasChunkAt(pos)) return false;
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof BasicBranchBlock && visualAt(pos, state) != null;
    }
    public static VisualStage visualStage(VisualProfile visual) {
        return visualStage(visual, phase, enabled);
    }

    private static VisualStage visualStage(VisualProfile visual, double rawPhase, boolean calendarEnabled) {
        if (visual == null || !calendarEnabled) return VisualStage.ORIGINAL;
        ClientVisualDefinitions.Definition definition = ClientVisualDefinitions.current().get(visual.bloomVisual());
        if (definition == null) return VisualStage.ORIGINAL;
        double atPhase = visual.habit() == Habit.TROPICAL
                ? (rawPhase >= 9.0 ? rawPhase - 9.0 : rawPhase + 3.0) : rawPhase;
        double bloomPhase = ArchwoodCalendar.bloomPhase(visual.bloomVisual(), atPhase);
        if (!visual.bloomVisual().equals("none") && visual.bloomEnd() > visual.bloomStart()
                && bloomPhase >= visual.bloomStart() && bloomPhase < visual.bloomEnd()) {
            double progress = (bloomPhase - visual.bloomStart()) / (visual.bloomEnd() - visual.bloomStart());
            return progress < definition.bloomSparseUntil() || progress >= definition.bloomFullUntil()
                    ? VisualStage.SPARSE_BLOOM : VisualStage.FULL_BLOOM;
        }
        if (ArchwoodCalendar.seasonalShade(visual.bloomVisual(), atPhase)) return VisualStage.AUTUMN;
        if (definition.winterModel() != null && (atPhase < visual.leafOutStart() || atPhase >= visual.shedEnd()))
            return VisualStage.WINTER;
        if (visual.habit() == Habit.TEMPERATE
                && visual.shedEnd() > visual.shedStart()
                && atPhase >= visual.shedStart() && atPhase < visual.shedEnd()) return VisualStage.AUTUMN;
        return natural.containsValue(visual) ? VisualStage.ORIGINAL : VisualStage.GREEN;
    }

    private static void rebuildVisuals() {
        VisualOwners<Block> next = new VisualOwners<>();
        // Include unprofiled and UNCHANGED species: spruce shares its branch with fruit trees.
        for (Species species : Species.REGISTRY.getAll()) {
            ResourceLocation id = species.getRegistryName();
            VisualProfile profile = id == null ? null : visualProfiles.get(id);
            species.getLeavesBlock().ifPresent(block -> next.include(block, profile));
            species.getFamily().getBranch().ifPresent(block -> next.include(block, profile));
        }
        visuals = next.snapshot();
    }
    public static boolean suppressNativeCherryParticles(BlockPos pos) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !level.hasChunkAt(pos)) return false;
        var visual = visualAt(pos, level.getBlockState(pos));
        return visual != null && visual.speciesId().toString().equals("dynamictrees:cherry");
    }
    /** Schedules a caller-bounded set of section rebakes, shared by the isolated visual fixture only. */
    public static int scheduleBoundedSectionRefresh(ClientLevel level, Collection<Long> chunks,
                                                    int minY, int maxY, int maxChunks) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != level || chunks.size() > maxChunks || maxChunks < 0
                || minY < level.getMinBuildHeight() || maxY >= level.getMaxBuildHeight() || maxY < minY)
            throw new IllegalArgumentException("Invalid bounded client section refresh request");
        int scheduled = 0;
        for (long key : chunks) {
            if (level.hasChunk(ChunkPos.getX(key), ChunkPos.getZ(key))) {
                SECTION_REFRESHES.addLast(new DirtySection(level, key, minY, maxY));
                scheduled++;
            }
        }
        return scheduled;
    }

    public static int pendingSectionRefreshes() { return SECTION_REFRESHES.size(); }

    public static void acceptProfiles(VisualProfilesPacket packet) {
        if (packet.revision() < profileRevision) return;
        Map<String, ClientVisualDefinitions.Definition> definitions = ClientVisualDefinitions.current();
        if (definitions.isEmpty()) {
            definitions = ClientVisualDefinitions.reload(Minecraft.getInstance().getResourceManager());
        }
        Map<ResourceLocation, VisualProfile> next = new HashMap<>();
        for (VisualProfile profile : packet.profiles()) {
            validate(profile);
            ClientVisualDefinitions.Definition definition = definitions.get(profile.bloomVisual());
            if (definition == null)
                throw new IllegalStateException("Missing installed client visual for active profile "
                        + profile.speciesId() + " with bloom visual " + profile.bloomVisual());
            if (next.putIfAbsent(profile.speciesId(), profile) != null)
                throw new IllegalStateException("Duplicate server visual profile " + profile.speciesId());
        }
        boolean changed = !next.equals(visualProfiles);
        visualProfiles = Map.copyOf(next);
        profileRevision = packet.revision();
        if (changed) { SharedBloomBranches.reset(); rebuildVisuals(); requestRefresh(); }
    }

    public static void visualDefinitionsReloaded(Map<String, ClientVisualDefinitions.Definition> definitions) {
        natural = NaturalCanopies.resolve(definitions);
        if (!visualProfiles.isEmpty()) {
            for (VisualProfile profile : visualProfiles.values()) {
                if (!definitions.containsKey(profile.bloomVisual()))
                    throw new IllegalStateException("Reloaded client visuals are missing " + profile.bloomVisual());
            }
            requestRefresh();
        }
    }

    private static void validate(VisualProfile profile) {
        double[] times = {profile.leafOutStart(), profile.leafOutDuration(), profile.shedStart(),
                profile.shedEnd(), profile.bloomStart(), profile.bloomEnd()};
        for (double time : times) {
            if (!Double.isFinite(time) || time < 0 || time > 12)
                throw new IllegalArgumentException("Invalid timing in server visual profile " + profile.speciesId());
        }
        if (profile.leafOutStart() + profile.leafOutDuration() > 12
                || profile.shedEnd() < profile.shedStart() || profile.bloomEnd() < profile.bloomStart()
                || profile.autumnColor() < 0 || profile.autumnColor() > 0xFFFFFF
                || profile.bloomVisual() == null || !profile.bloomVisual().matches("[a-z0-9_]+")
                || (profile.bloomVisual().equals("none") != (profile.bloomStart() == profile.bloomEnd())))
            throw new IllegalArgumentException("Invalid server visual profile " + profile.speciesId());
    }

    public static void acceptCalendar(com.bettercontent.seasonaltrees.network.SeasonalNetwork.CalendarPacket packet) {
        if (!Double.isFinite(packet.phase()) || packet.phase() < 0 || packet.phase() >= 12
                || packet.cycleDuration() <= 0 || packet.cycleTick() < 0
                || packet.cycleTick() >= packet.cycleDuration()) return;
        ResourceLocation previousDimension = calendarDimension;
        double previousPhase = phase;
        boolean previousEnabled = enabled;
        boolean dimensionChanged = !packet.dimension().equals(previousDimension);
        if (dimensionChanged || !packet.enabled()) {
            SECTION_REFRESHES.clear();
            calendarDimension = packet.dimension();
            SharedBloomBranches.reset();
            PetalParticles.clear();
        }
        phase = packet.enabled() ? packet.phase() : 0;
        enabled = packet.enabled();
        if (dimensionChanged || previousEnabled != enabled) requestRefresh();
        else if (previousPhase != phase) {
            Set<Block> blocks = new HashSet<>(changed);
            visuals.forEach((block, profile) -> {
                if (visualStage(profile, previousPhase, true) != visualStage(profile)) blocks.add(block);
            });
            natural.forEach((block, profile) -> {
                if (visualStage(profile, previousPhase, true) != visualStage(profile)) blocks.add(block);
            });
            if (!blocks.isEmpty()) schedule(blocks);
        }
    }
    public static BlockPos nearbyOwnedBloom(ClientLevel level, BlockPos center, int radius) {
        var random = ThreadLocalRandom.current();
        for (int i = 0; i < 96; i++) {
            var pos = center.offset(random.nextInt(-radius, radius+1), random.nextInt(-4, 18), random.nextInt(-radius, radius+1));
            if (!level.hasChunkAt(pos) || !pos.closerThan(center, radius)) continue;
            var state = level.getBlockState(pos);
            // Species-specific leaves can emit petals even when the shared branch stays native.
            if (!(state.getBlock() instanceof DynamicLeavesBlock) && !(state.getBlock() instanceof BasicBranchBlock)
                    && !natural.containsKey(state.getBlock())) continue;
            var owner = visualAt(pos, state);
            if (owner == null) continue;
            var definition = ClientVisualDefinitions.current().get(owner.bloomVisual());
            if (definition == null || definition.petalSprite() == null) continue;
            if (state.getBlock() instanceof BasicBranchBlock branch
                    && (branch.getRadius(state) > 2) != definition.trunkFlowers()) continue;
            var stage = visualStage(owner);
            if (stage == VisualStage.FULL_BLOOM || stage == VisualStage.SPARSE_BLOOM) return pos;
        }
        return null;
    }
    private static void requestRefresh() { schedule(null); }
    private static void schedule(Set<Block> blocks) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if (blocks == null || refreshIndex >= 0 && changed.isEmpty()) changed = Set.of();
        else changed = Set.copyOf(blocks);
        refreshLevel = mc.level;
        refreshCenterX = mc.player.getBlockX() >> 4;
        refreshCenterZ = mc.player.getBlockZ() >> 4;
        refreshRadius = mc.options.renderDistance().get() + 1;
        refreshIndex = 0;
    }
    @SubscribeEvent public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        var level = mc.level;
        if (level != lastLevel) {
            if (level == null) {
                enabled = false; phase = 0; profileRevision = -1; calendarDimension = null;
                visualProfiles = Map.of(); visuals = Map.of();
                PetalParticles.clear();
            }
            if (level != refreshLevel) { refreshLevel = null; refreshIndex = -1; changed = Set.of(); }
            SharedBloomBranches.reset();
            SECTION_REFRESHES.clear(); lastLevel = level;
        }
        DhSeasonalLeaves.tick(level, calendarDimension, enabled, phase, visualProfiles);
        if (level == null) return;
        if (level.dimension().location().equals(calendarDimension)) SharedBloomBranches.tick(level, visuals);
        int budget = 8;
        while (budget > 0 && !SECTION_REFRESHES.isEmpty()) {
            var request = SECTION_REFRESHES.removeFirst();
            if (request.level() != level) continue;
            int x = ChunkPos.getX(request.chunkKey()), z = ChunkPos.getZ(request.chunkKey());
            if (!level.hasChunk(x,z)) continue;
            mc.levelRenderer.setBlocksDirty(x<<4, request.minY(), z<<4, (x<<4)+15, request.maxY(), (z<<4)+15);
            budget--;
        }
        if (refreshIndex < 0 || refreshLevel != level) return;
        int width = 2 * refreshRadius + 1;
        for (int checks=0; checks<32 && budget>0 && refreshIndex<width*width; checks++, refreshIndex++) {
            int x = refreshCenterX + refreshIndex % width - refreshRadius;
            int z = refreshCenterZ + refreshIndex / width - refreshRadius;
            var chunk = level.getChunkSource().getChunkNow(x,z);
            if (chunk == null) continue;
            budget--;
            var sections = chunk.getSections();
            for (int i=0;i<sections.length;i++) {
                if (!sections[i].getStates().maybeHas(state -> changed.isEmpty()
                        ? state.getBlock() instanceof DynamicLeavesBlock || state.getBlock() instanceof BasicBranchBlock
                            || natural.containsKey(state.getBlock())
                        : changed.contains(state.getBlock()))) continue;
                int y = (level.getMinSection()+i)<<4;
                mc.levelRenderer.setBlocksDirty(x<<4, y, z<<4, (x<<4)+15, y+15, (z<<4)+15);
            }
        }
        if (refreshIndex >= width*width) { refreshIndex = -1; changed = Set.of(); }
    }
    private record DirtySection(ClientLevel level, long chunkKey, int minY, int maxY) {}
}
