package com.goodcontent.seasonalfoliage.runtime;

import com.goodcontent.seasonalfoliage.catalogue.SeasonalCatalogue;
import com.goodcontent.seasonalfoliage.catalogue.SpeciesProfile;
import com.goodcontent.seasonalfoliage.network.SeasonalNetwork;
import com.goodcontent.seasonalfoliage.scheduler.SeasonClock;
import com.ferreusveritas.dynamictrees.block.branch.BranchBlock;
import com.ferreusveritas.dynamictrees.block.leaves.DynamicLeavesBlock;
import com.ferreusveritas.dynamictrees.block.leaves.LeavesProperties;
import com.ferreusveritas.dynamictrees.block.rooty.RootyBlock;
import com.ferreusveritas.dynamictrees.event.SpeciesPostGenerationEvent;
import com.ferreusveritas.dynamictrees.tree.species.Species;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import sereneseasons.api.season.SeasonHelper;

import java.util.*;

import static com.goodcontent.seasonalfoliage.runtime.GenerationCanopyData.publishedChunk;

/** Loaded roots only. The world blocks and the current calendar are the entire save format. */
public final class SeasonalRuntime {
    private SeasonalRuntime() {}
    private static final Direction[] SIDES = Direction.values();
    private static final Map<ServerLevel, Work> LEVELS = new IdentityHashMap<>();
    private static int mutations, inspections, rotation;
    private static int mutationLimit = 64, inspectionLimit = 2048;
    private static boolean planting;
    public record BudgetSnapshot(int mutations, int inspections, int mutationLimit, int inspectionLimit,
                                 int rootBacklog, int chunkBacklog) {}
    private static volatile BudgetSnapshot budget = new BudgetSnapshot(0, 0, 64, 2048, 0, 0);
    public static BudgetSnapshot budgetSnapshot() { return budget; }
    public record RuntimeSnapshot(boolean tracked, boolean queued, int rootBacklog, int chunkBacklog) {}
    public static RuntimeSnapshot inspectSnapshot(ServerLevel level, BlockPos root) {
        Work work = LEVELS.get(level);
        if (work == null) return new RuntimeSnapshot(false, false, 0, 0);
        return new RuntimeSnapshot(work.roots.contains(root), work.pending.contains(root)
                || work.active != null && work.active.root.equals(root), work.backlog(), work.scans.size());
    }
    public static void register() {
        SeasonalRuntimeConfig.register();
        MinecraftForge.EVENT_BUS.register(SeasonalRuntime.class);
        MinecraftForge.EVENT_BUS.register(GenerationCanopyData.class);
    }
    @SubscribeEvent public static void onGenerated(SpeciesPostGenerationEvent event) {
        GeneratedTreeWrites.afterGeneration(event);
    }
    @SubscribeEvent public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        GenerationCanopyData.admit(level, chunk);
        if (SeasonClock.read(level) == null) return;
        Work work = work(level);
        work.scans.put(chunk.getPos(), 0);
        // A Load event precedes FULL publication. Wake deferred roots only from scan().
    }
    @SubscribeEvent public static void onChunkUnload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Work work = LEVELS.get(level);
        if (work == null) return;
        ChunkPos chunk = event.getChunk().getPos();
        work.scans.remove(chunk);
        Set<BlockPos> roots = work.byChunk.remove(chunk);
        if (roots != null) {
            for (BlockPos pos : roots) work.forget(pos);
            work.waiting.values().removeIf(set -> { set.removeAll(roots); return set.isEmpty(); });
        }
        if (work.active != null && work.active.chunks.contains(chunk)) work.restart();
    }
    @SubscribeEvent public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) LEVELS.remove(level);
    }
    @SubscribeEvent public static void onRootPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getPlacedBlock().getBlock() instanceof RootyBlock)
            ensureTracked(level, event.getPos());
    }
    public static void onRootReplaced(ServerLevel level, BlockPos root) {
        Work work = LEVELS.get(level);
        if (work == null) return;
        work.forget(root);
        var positions = work.byChunk.get(new ChunkPos(root));
        if (positions != null) positions.remove(root);
    }
    public static void onBranchReplaced(ServerLevel level, BlockPos branch) {
        Work work = LEVELS.get(level);
        if (work != null && work.active != null && work.active.seen.contains(branch)) work.restart();
    }
    @SubscribeEvent public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) SeasonalNetwork.sendCalendar(p, SeasonClock.read(p.serverLevel()));
    }
    @SubscribeEvent public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) SeasonalNetwork.sendCalendar(p, SeasonClock.read(p.serverLevel()));
    }
    private static Work work(ServerLevel level) { return LEVELS.computeIfAbsent(level, ignored -> new Work()); }
    private static SpeciesProfile eligible(ServerLevel level, BlockPos pos, Species species) {
        if (species == null) return null;
        var profile = SeasonalCatalogue.profile(species.getRegistryName());
        if (profile == null) return null;
        return switch (profile.habit()) {
            case TEMPERATE -> profile;
            case TROPICAL -> SeasonHelper.usesTropicalSeasons(level.getBiome(pos)) ? profile : null;
            default -> null;
        };
    }
    private static double local(SeasonClock.Reading clock, SpeciesProfile profile) {
        return profile.habit() == SpeciesProfile.Habit.TROPICAL ? SeasonClock.tropical(clock, 0).phase() : clock.phase();
    }
    private static Species living(ServerLevel level, BlockPos root, RootyBlock block) {
        BlockPos trunk = root.relative(block.getTrunkDirection(level, root));
        LevelChunk chunk = publishedChunk(level, trunk);
        if (chunk == null || !(chunk.getBlockState(trunk).getBlock() instanceof BranchBlock wood)) return null;
        if (level.getChunkSource().getChunkNow(root.getX() >> 4, root.getZ() >> 4) != publishedChunk(level, root)) return null;
        Species species = block.getSpecies(level.getBlockState(root), level, root);
        return species != null && species.getFamily() == wood.getFamily() ? species : null;
    }
    /** Native updates discover new trunks but must not requeue a known canopy. */
    public static void discoverRoot(ServerLevel level, BlockPos root) {
        Work work = LEVELS.get(level);
        if (work != null && !work.roots.contains(root)) ensureTracked(level, root);
    }
    public static boolean ensureTracked(ServerLevel level, BlockPos root) {
        LevelChunk chunk = publishedChunk(level, root);
        if (chunk == null || SeasonClock.read(level) == null || !(chunk.getBlockState(root).getBlock() instanceof RootyBlock block)
                || eligible(level, root, living(level, root, block)) == null) return false;
        Work work = work(level);
        work.track(root);
        work.pending.add(root.immutable());
        return true;
    }
    public static boolean dormantRoot(ServerLevel level, BlockPos root, BlockState state, RootyBlock block) {
        var clock = SeasonClock.read(level);
        if (clock == null || publishedChunk(level, root) == null) return false;
        var profile = eligible(level, root, living(level, root, block));
        if (profile == null) return false;
        work(level).track(root);
        double phase = local(clock, profile);
        return phase >= profile.shedStart() || phase < profile.leafOutStart() + profile.leafOutDuration();
    }
    /** Native propagation must not bypass dormancy. Never block unrelated evergreen leaves. */
    public static boolean suppressLeafGrowth(LevelAccessor accessor, BlockPos pos, LeavesProperties properties) {
        if (!(accessor instanceof ServerLevel level) || !level.getServer().isSameThread() || planting) return false;
        var clock = SeasonClock.read(level);
        if (clock == null) return false;
        Work work = work(level);
        if (work.revision != SeasonalCatalogue.revision()) work.reload();
        var profile = work.leaves.get(properties);
        if (profile == null || profile.habit() == SpeciesProfile.Habit.TROPICAL
                && !SeasonHelper.usesTropicalSeasons(level.getBiome(pos))) return false;
        double phase = local(clock, profile);
        return phase >= profile.shedStart() || phase < profile.leafOutStart() + profile.leafOutDuration();
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        mutationLimit = SeasonalRuntimeConfig.maxMutations(); inspectionLimit = SeasonalRuntimeConfig.maxInspections();
        mutations = inspections = 0;
        List<ServerLevel> levels = new ArrayList<>(LEVELS.keySet());
        int roots = 0, chunks = 0;
        for (int i = 0; i < levels.size(); i++) {
            var level = levels.get(Math.floorMod(rotation + i, levels.size()));
            var clock = SeasonClock.read(level);
            if (clock == null) { LEVELS.remove(level); continue; }
            var work = LEVELS.get(level);
            work.tick(level, clock);
            roots += work.backlog(); chunks += work.scans.size();
        }
        rotation++;
        budget = new BudgetSnapshot(mutations, inspections, mutationLimit, inspectionLimit, roots, chunks);
    }
    private static final class Work {
        final Map<ChunkPos,Integer> scans = new LinkedHashMap<>();
        final Map<ChunkPos,Set<BlockPos>> byChunk = new HashMap<>();
        final Map<ChunkPos,Set<BlockPos>> waiting = new LinkedHashMap<>();
        final Set<BlockPos> roots = new LinkedHashSet<>(), pending = new LinkedHashSet<>();
        final Map<LeavesProperties,SpeciesProfile> leaves = new IdentityHashMap<>();
        final Map<BlockPos,SpeciesProfile> profiles = new HashMap<>();
        SeasonClock.Reading previous;
        long revision = -1;
        int day = -1;
        Crown active;
        int backlog() { return pending.size() + (active == null ? 0 : 1); }
        void track(BlockPos pos) {
            BlockPos key = pos.immutable();
            if (!roots.add(key)) return;
            byChunk.computeIfAbsent(new ChunkPos(key), ignored -> new HashSet<>()).add(key);
            pending.add(key);
        }
        void forget(BlockPos root) {
            roots.remove(root); pending.remove(root); profiles.remove(root);
            if (active != null && active.root.equals(root)) active = null;
        }
        void restart() { if (active != null) { pending.add(active.root); active = null; } }
        void reload() {
            revision = SeasonalCatalogue.revision();
            leaves.clear();
            for (var profile : SeasonalCatalogue.all().values()) {
                if (profile.habit() != SpeciesProfile.Habit.TEMPERATE && profile.habit() != SpeciesProfile.Habit.TROPICAL) continue;
                Species.REGISTRY.getOptional(profile.speciesId()).ifPresent(s -> leaves.put(s.getLeavesProperties(), profile));
            }
            restart(); day = -1; previous = null; profiles.clear();
        }
        void tick(ServerLevel level, SeasonClock.Reading clock) {
            if (revision != SeasonalCatalogue.revision()) reload();
            int now = clock.cycleTick() / clock.dayDuration();
            if (day != now) {
                day = now;
                for (var player : level.players()) SeasonalNetwork.sendDayUpdate(player, clock);
                restart();
                for (var root : roots) {
                    var profile = profiles.get(root);
                    if (previous == null || profile == null || CanopySeason.coverage(local(previous, profile), profile)
                            != CanopySeason.coverage(local(clock, profile), profile)) pending.add(root);
                }
                previous = clock;
            }
            // A holder demoted below FULL can become accessible again without a new Load event.
            if (level.getGameTime() % 20 == 0) {
                int checks = Math.min(16, Math.min(waiting.size(), inspectionLimit - inspections));
                for (int i=0; i<checks; i++) {
                    var key = waiting.keySet().iterator().next();
                    var deferred = waiting.remove(key);
                    inspections++;
                    if (publishedChunk(level, key.x, key.z) != null) pending.addAll(deferred);
                    else waiting.put(key, deferred);
                }
            }
            scan(level);
            while (inspections < inspectionLimit && mutations < mutationLimit) {
                if (active == null) {
                    var it = pending.iterator();
                    if (!it.hasNext()) return;
                    BlockPos root = it.next(); it.remove(); inspections++;
                    var chunk = publishedChunk(level, root);
                    if (chunk == null || !roots.contains(root)) continue;
                    if (!(chunk.getBlockState(root).getBlock() instanceof RootyBlock block)) { forget(root); continue; }
                    Species species = living(level, root, block);
                    var profile = eligible(level, root, species);
                    if (profile == null) { forget(root); continue; }
                    profiles.put(root, profile);
                    active = new Crown(root, root.relative(block.getTrunkDirection(level, root)), species, profile, local(clock, profile));
                }
                Crown job = active;
                if (!job.advance(level, this)) return;
                if (active == job) active = null;
            }
        }
        void scan(ServerLevel level) {
            int end = inspections + (inspectionLimit - inspections) / 2;
            var it = scans.entrySet().iterator();
            while (it.hasNext() && inspections < end) {
                var entry = it.next(); var key = entry.getKey();
                LevelChunk chunk = publishedChunk(level, key.x, key.z);
                if (chunk == null) { inspections++; continue; }
                Set<BlockPos> deferred = waiting.remove(key);
                if (deferred != null) pending.addAll(deferred);
                var sections = chunk.getSections(); int cursor = entry.getValue();
                while (cursor < sections.length * 4096 && inspections < end) {
                    int section = cursor >> 12;
                    var part = sections[section];
                    if ((cursor & 4095) == 0 && !part.getStates().maybeHas(s -> s.getBlock() instanceof RootyBlock)) {
                        inspections++; cursor += 4096; continue;
                    }
                    int x = cursor & 15, z = cursor >> 4 & 15, y = cursor >> 8 & 15;
                    if (part.getBlockState(x, y, z).getBlock() instanceof RootyBlock)
                        track(new BlockPos(key.getMinBlockX()+x, (level.getMinSection()+section)*16+y, key.getMinBlockZ()+z));
                    cursor++; inspections++;
                }
                if (cursor == sections.length * 4096) it.remove(); else entry.setValue(cursor);
            }
        }
    }

    /** A single temporary traversal per level, never a saved leaf list. */
    private static final class Crown {
        final BlockPos root;
        final Species species;
        final SpeciesProfile profile;
        final double coverage;
        final boolean shedding;
        boolean checkSummer;
        final BlockPos trunk;
        final Set<BlockPos> seen = new HashSet<>();
        final Set<ChunkPos> chunks = new HashSet<>();
        final Deque<BlockPos> frontier = new ArrayDeque<>(), remove = new ArrayDeque<>();
        int side;
        Crown(BlockPos root, BlockPos trunk, Species species, SpeciesProfile profile, double phase) {
            this.root = root; this.species = species; this.profile = profile;
            coverage = CanopySeason.coverage(phase, profile);
            shedding = phase >= profile.shedStart() || phase < profile.leafOutStart();
            this.trunk = trunk;
            checkSummer = phase >= 3 && !shedding;
            frontier.add(trunk); seen.add(trunk); chunks.add(new ChunkPos(trunk));
        }
        boolean advance(ServerLevel level, Work work) {
            while (!frontier.isEmpty() && seen.size() <= 81920) {
                if (inspections + 8 > inspectionLimit || mutations >= mutationLimit) return false;
                BlockPos source = frontier.peek();
                LevelChunk src = publishedChunk(level, source);
                if (src == null) { waitFor(work, source); return true; }
                BlockState from = src.getBlockState(source);
                boolean branch = from.getBlock() instanceof BranchBlock wood && wood.getFamily() == species.getFamily();
                BlockPos pos = source.relative(SIDES[side]);
                if (++side == 6) { frontier.remove(); side = 0; }
                inspections++;
                if (!branch && !leaf(from) || seen.contains(pos) || level.isOutsideBuildHeight(pos)) continue;
                LevelChunk chunk = publishedChunk(level, pos);
                if (chunk == null) { waitFor(work, pos); continue; }
                if (src != chunk) chunks.add(chunk.getPos());
                BlockState state = chunk.getBlockState(pos);
                if (branch && state.getBlock() instanceof BranchBlock other && other.getFamily() == species.getFamily()) {
                    seen.add(pos); frontier.add(pos); continue;
                }
                boolean keep = CanopySeason.keep(root.asLong(), pos.asLong(), coverage);
                if (leaf(state)) {
                    // A populated summer crown needs no assistance from the calendar.
                    if (checkSummer) return true;
                    // Walk outwards only. An adjacent crown of the same species is not this tree.
                    if (!branch && from.getValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE)
                            <= state.getValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE)) continue;
                    seen.add(pos); frontier.add(pos);
                    if (shedding && !keep) remove.addFirst(pos);
                } else if (!checkSummer && !shedding && keep && state.isAir() && state.getFluidState().isEmpty() && neighbors(level,work,pos)) {
                    var properties = species.getLeavesProperties();
                    var leaves = properties.getDynamicLeavesBlock().orElse(null);
                    if (leaves == null) continue;
                    int hydration = leaves.getHydrationLevelFromNeighbors(level, pos, properties);
                    if (hydration <= 0 || !leaves.hasAdequateLight(properties.getDynamicLeavesState(hydration), level, properties, pos)) continue;
                    mutations++;
                    planting = true;
                    try {
                        if (leaves.growLeavesIfLocationIsSuitable(level, properties, pos, hydration)) {
                            seen.add(pos); frontier.add(pos);
                        }
                    } finally { planting = false; }
                }
            }
            if (checkSummer && frontier.isEmpty()) {
                // A bare tree returning after a missed spring needs one native seeding pass.
                checkSummer = false;
                seen.clear(); seen.add(trunk); frontier.add(trunk);
                return false;
            }
            while (!remove.isEmpty()) {
                if (mutations >= mutationLimit || inspections + 16 > inspectionLimit) return false;
                var pos = remove.peek(); var chunk = publishedChunk(level, pos); inspections++;
                if (chunk == null) waitFor(work, pos);
                else if (leaf(chunk.getBlockState(pos)) && !shed(level, chunk, pos, profile)) return false;
                remove.remove();
            }
            return true;
        }
        boolean leaf(BlockState state) {
            return state.getBlock() instanceof DynamicLeavesBlock block && species.isValidLeafBlock(block);
        }
        void waitFor(Work work, BlockPos pos) {
            work.waiting.computeIfAbsent(new ChunkPos(pos), ignored -> new HashSet<>()).add(root);
        }
        boolean neighbors(ServerLevel level, Work work, BlockPos pos) {
            for (Direction face : SIDES) {
                BlockPos adjacent = pos.relative(face); inspections++;
                if (publishedChunk(level, adjacent) == null) { waitFor(work, adjacent); return false; }
            }
            return true;
        }
    }
    private static boolean shed(ServerLevel level, LevelChunk chunk, BlockPos pos, SpeciesProfile profile) {
        BlockPos above = pos.above(), below = pos.below();
        BlockState snow = chunk.getBlockState(above);
        boolean web = GenerationCanopyData.isNaturalCobweb(chunk.getBlockState(below));
        int reserve = 1 + (snow.is(Blocks.SNOW) ? 2 : 0) + (web ? 1 : 0);
        if (web) for (var face : SIDES) {
            inspections++;
            if (publishedChunk(level, below.relative(face)) == null) return true;
        }
        int limit = Math.min(inspectionLimit / 2, inspectionLimit - inspections);
        int[] reads = {0};
        var vines = CanopyVines.plan(profile.speciesId(), pos, p -> {
            if (++reads[0] > limit) return null;
            inspections++;
            var nearby = publishedChunk(level, p);
            return nearby == null ? null : nearby.getBlockState(p);
        });
        if (reads[0] > limit && limit < inspectionLimit / 2) return false;
        if (reserve + vines.size() > mutationLimit || reads[0] > limit) vines = List.of();
        if (mutations + reserve + vines.size() > mutationLimit) return reserve > mutationLimit;
        int flags = vines.isEmpty() ? 2 : 2 | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE;
        mutations++;
        if (!level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags)) return true;
        for (var vine : vines) { mutations++; level.setBlock(vine.pos(), vine.state(), flags); }
        if (web && GenerationCanopyData.isNaturalCobweb(chunk.getBlockState(below))
                && !chunk.getBlockState(below).canSurvive(level, below)) {
            mutations++; level.setBlock(below, Blocks.AIR.defaultBlockState(), 2);
        }
        if (snow.is(Blocks.SNOW) && !snow.canSurvive(level, above)) {
            mutations++;
            if (level.setBlock(above, Blocks.AIR.defaultBlockState(), 3)) {
                BlockPos ground = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, above);
                if (ground.getY() < above.getY() && level.getBlockState(ground).isAir()
                        && level.getBiome(ground).value().shouldSnow(level, ground)) {
                    mutations++; level.setBlock(ground, snow, 3);
                }
            }
        }
        return true;
    }
}
