package com.bettercontent.seasonaltrees.persistence;

import com.bettercontent.seasonaltrees.BetterSeasonalTrees;
import com.bettercontent.seasonaltrees.catalogue.SeasonalCatalogue;
import com.bettercontent.seasonaltrees.runtime.SeasonalRuntime;
import com.bettercontent.seasonaltrees.scheduler.SeasonClock;
import com.ferreusveritas.dynamictrees.block.branch.BranchBlock;
import com.ferreusveritas.dynamictrees.block.leaves.DynamicLeavesBlock;
import com.ferreusveritas.dynamictrees.block.rooty.RootyBlock;
import com.ferreusveritas.dynamictrees.tree.species.Species;
import com.ferreusveritas.dynamictrees.util.LevelContext;
import com.ferreusveritas.dynamictrees.util.SafeChunkBounds;
import com.ferreusveritas.dynamictrees.worldgen.GenerationContext;
import com.ferreusveritas.dynamictrees.worldgen.JoCode;
import com.ferreusveritas.dynamictrees.worldgen.JoCodeRegistry;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import sereneseasons.api.season.SeasonHelper;
import sereneseasons.season.SeasonHandler;

import java.io.IOException;
import java.io.Reader;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Two independent server processes, one exact isolated world. Never included in the shipping JAR. */
@Mod.EventBusSubscriber(modid = BetterSeasonalTrees.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PersistenceFixture {
    private static final BlockPos ROOT = new BlockPos(0, 180, 0);
    private static final ResourceLocation BIRCH = new ResourceLocation("dynamictrees:birch");
    private static final Path EXPECTED_PARENT = Path.of(
        "/home/dev/mod_source/better-seasonal-trees/evidence/persistence");
    private static final int WRITE_DEADLINE = 2000;
    private static final int READ_DEADLINE = 2000;
    private static boolean initialized, stopped;
    private static String stage, mode;
    private static Path attempt;
    private static int tick;
    private static JsonObject summer;
    private static JsonObject baseline;
    private static JsonArray expectedWood;
    private static BlockPos earlyBranch;

    private PersistenceFixture() { }

    /** Damage before the first seasonal runtime tick. */
    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        if (!Boolean.getBoolean("better_seasonal_trees.persistence") ||
            !"read".equals(System.getProperty("better_seasonal_trees.persistenceStage", "")) ||
            !"earlyBranchDamage".equals(System.getProperty("better_seasonal_trees.persistenceMode", "winter")))
            return;
        try {
            if (!initialized) initialize();
            MinecraftServer server = event.getServer();
            require(tick == 0 && server.getTickCount() == 0,
                "early damage hook did not run before the first server/runtime tick");
            ServerLevel level = server.getLevel(Level.OVERWORLD);
            require(level != null, "Overworld unavailable at ServerStarted");
            loadSafetyRing(level); // Fixture preparation only; never addon chunk forcing.
            require(Marker.get(level).id.toString().equals(baseline.get("worldMarker").getAsString()),
                "early damage read loaded a different world");
            require(branchStates(level).equals(baseline.getAsJsonArray("branches")), "wood changed before startup damage");
            earlyBranch = BlockPos.of(baseline.get("damageBranch").getAsLong());
            BlockState branch = level.getBlockState(earlyBranch);
            require(branch.getBlock() instanceof BranchBlock &&
                    stateKey(branch).equals(baseline.get("damageBranchState").getAsString()),
                "saved distal native branch changed before startup damage");
            require(level.setBlock(earlyBranch, Blocks.AIR.defaultBlockState(), 2),
                "startup branch-to-air damage failed");
            require(level.getBlockState(earlyBranch).isAir(), "startup branch damage did not remove block");
            expectedWood = branchStates(level);
            require(expectedWood.size()+1 == baseline.getAsJsonArray("branches").size(), "unexpected branch loss");
        } catch (Exception ex) {
            fail(ex);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || stopped ||
            !Boolean.getBoolean("better_seasonal_trees.persistence")) return;
        try {
            if (!initialized) initialize();
            MinecraftServer server = event.getServer();
            ServerLevel level = server.getLevel(Level.OVERWORLD);
            require(level != null, "Overworld is unavailable");
            tick++;
            if (tick == 1) require(level.getGameRules().getInt(GameRules.RULE_RANDOMTICKING) > 0,
                "randomTickSpeed must remain active during persistence proof");
            if (stage.equals("write")) writeStage(server, level);
            else readStage(server, level);
        } catch (Exception ex) {
            fail(ex);
        }
    }

    private static void initialize() throws IOException {
        stage = System.getProperty("better_seasonal_trees.persistenceStage", "");
        require(stage.equals("write") || stage.equals("read"), "persistenceStage must be write or read");
        mode = System.getProperty("better_seasonal_trees.persistenceMode", "winter");
        require(mode.equals("winter") || mode.equals("partialAutumn") || mode.equals("earlyBranchDamage"),
            "persistenceMode must be winter, partialAutumn, or earlyBranchDamage");
        attempt = Path.of(System.getProperty("user.dir", "")).toRealPath();
        require(attempt.getParent() != null && attempt.getParent().equals(EXPECTED_PARENT.toRealPath()) &&
                attempt.getFileName().toString().matches("[A-Za-z0-9_-]{1,80}"),
            "refusing world outside evidence/persistence/<attempt>: " + attempt);
        require(SeasonalCatalogue.all().size() == 11 && SeasonalCatalogue.profile(BIRCH) != null
                && SeasonalCatalogue.profile(new ResourceLocation("dynamictrees:cherry")) != null
                && SeasonalCatalogue.profile(new ResourceLocation("dynamictrees:spruce")) != null,
            "Expected the core fixture's 11 profiles including all three pilot species");
        require(!Files.exists(attempt.resolve("success-read.json")), "read success already exists");
        require(!Files.exists(attempt.resolve("failure-" + stage + ".json")), "prior stage failure exists");
        if (stage.equals("write")) {
            require(!Files.exists(attempt.resolve("baseline.json")), "write stage refuses existing baseline");
        } else {
            require(Files.isRegularFile(attempt.resolve("baseline.json")), "read stage requires write baseline");
            require(Files.isRegularFile(attempt.resolve("success-write.json")), "read stage requires write receipt");
            try (Reader reader = Files.newBufferedReader(attempt.resolve("baseline.json"), StandardCharsets.UTF_8)) {
                baseline = JsonParser.parseReader(reader).getAsJsonObject();
            }
            require(baseline.get("schema").getAsString().equals("bst.persistence.v2"), "baseline schema mismatch");
            require(mode.equals(baseline.has("mode") ? baseline.get("mode").getAsString() : "winter"),
                "read mode differs from write baseline mode");
            require(baseline.get("attempt").getAsString().equals(attempt.getFileName().toString()),
                "baseline attempt mismatch");
            long priorPid = baseline.get("writePid").getAsLong();
            long priorVmStart = baseline.get("writeVmStart").getAsLong();
            require(priorPid != ProcessHandle.current().pid() ||
                    priorVmStart != ManagementFactory.getRuntimeMXBean().getStartTime(),
                "read stage must run in a different JVM");
        }
        initialized = true;
    }

    private static void writeStage(MinecraftServer server, ServerLevel level) throws IOException {
        if (tick == 20) {
            require(SeasonClock.read(level) != null, "Serene Seasons calendar unavailable");
            loadSafetyRing(level);
            setPhase(level, 4.0);
            generateBirch(level);
        }
        if (tick == 30 || tick == 35 || tick == 40 || tick == 45 ||
            tick == 50 || tick == 55 || tick == 60 || tick == 70) {
            for (long key : leafPositions(level)) {
                BlockPos pos = BlockPos.of(key);
                BlockState state = level.getBlockState(pos);
                if (state.getBlock() instanceof DynamicLeavesBlock leaves) {
                    leaves.updateHydro(level, pos, state, false);
                    BlockState hydrated = level.getBlockState(pos);
                    if (hydrated.getBlock() instanceof DynamicLeavesBlock live)
                        live.removeIfLightIsInadequate(hydrated, level, pos, level.random);
                }
            }
        }
        if (tick == 80) {
            require(level.getBlockState(ROOT).getBlock() instanceof RootyBlock, "native birch root absent");
            List<Long> leaves = leafPositions(level);
            require(leaves.size() >= 20, "native birch foliage insufficient: " + leaves.size());
            for (long key : leaves) {
                BlockPos pos = BlockPos.of(key);
                BlockState leafState = level.getBlockState(pos);
                DynamicLeavesBlock leaf = (DynamicLeavesBlock) leafState.getBlock();
                var properties = leaf.getProperties(leafState);
                require(leaf.getHydrationLevelFromNeighbors(level, pos, properties) > 0,
                    "native baseline has unsupported foliage at " + pos);
                require(leaf.hasAdequateLight(leafState, level, properties, pos),
                    "native baseline has inadequate survival light at " + pos);
            }
            JsonArray branches = branchStates(level);
            require(branches.size() >= 5, "native birch wood insufficient: " + branches.size());
            summer = new JsonObject();
            summer.add("leaves", longs(leaves));
            summer.add("branches", branches);
            require(SeasonalRuntime.ensureTracked(level, ROOT), "native birch root not admitted");
            summer.addProperty("rootState", stateKey(level.getBlockState(ROOT)));
            setPhase(level, mode.equals("partialAutumn") ? 8.5 : 9.1);
        }
        require(tick <= WRITE_DEADLINE, "write deadline exceeded");
        if (tick < 200 || SeasonalRuntime.inspectSnapshot(level, ROOT).queued()) return;
        var remaining = leafPositions(level);
        require(mode.equals("partialAutumn") ? !remaining.isEmpty() && remaining.size() < summer.getAsJsonArray("leaves").size()
                : remaining.isEmpty(), "unexpected canopy at save: " + remaining.size());
        require(branchStates(level).equals(summer.getAsJsonArray("branches")), "shedding changed wood");
        require(stateKey(level.getBlockState(ROOT)).equals(summer.get("rootState").getAsString()), "root changed");
        baseline = summer;
        baseline.addProperty("schema", "bst.persistence.v2");
        baseline.addProperty("mode", mode);
        baseline.addProperty("attempt", attempt.getFileName().toString());
        baseline.addProperty("worldMarker", Marker.get(level).id.toString());
        baseline.addProperty("writePid", ProcessHandle.current().pid());
        baseline.addProperty("writeVmStart", ManagementFactory.getRuntimeMXBean().getStartTime());
        baseline.add("savedLeaves", longs(remaining));
        if (mode.equals("earlyBranchDamage")) {
            var branch = jsonBranchTip(level);
            baseline.addProperty("damageBranch", branch.asLong());
            baseline.addProperty("damageBranchState", stateKey(level.getBlockState(branch)));
        }
        require(server.saveEverything(false, true, true), "write stage world save failed");
        writeJson("baseline.json", baseline);
        finish(server, level);
    }

    private static BlockPos jsonBranchTip(ServerLevel level) {
        return java.util.stream.StreamSupport.stream(branchStates(level).spliterator(), false)
                .map(item -> BlockPos.of(item.getAsJsonObject().get("pos").getAsLong()))
                .max(Comparator.comparingInt(BlockPos::getY)).orElseThrow();
    }

    private static void readStage(MinecraftServer server, ServerLevel level) throws IOException {
        require(tick <= READ_DEADLINE, "read deadline exceeded");
        if (tick == 1) {
            loadSafetyRing(level);
            require(Marker.get(level).id.toString().equals(baseline.get("worldMarker").getAsString()), "wrong world");
            require(longs(leafPositions(level)).equals(baseline.getAsJsonArray("savedLeaves")), "saved canopy changed on disk");
            require(mode.equals("earlyBranchDamage") == (earlyBranch != null), "startup damage did not run");
            if (earlyBranch == null) expectedWood = baseline.getAsJsonArray("branches");
            var clock = SeasonClock.read(level);
            require(clock != null && (mode.equals("partialAutumn") ? clock.phase() >= 8.5 && clock.phase() < 9
                    : clock.phase() >= 9 && clock.phase() < 10), "wrong saved season");
            if (mode.equals("partialAutumn")) setPhase(level, 9.1);
        }
        if (tick < 200) return;
        require(stateKey(level.getBlockState(ROOT)).equals(baseline.get("rootState").getAsString()), "root or fertility changed");
        require(branchStates(level).equals(expectedWood), "wood changed after restart");
        if (tick == 200) {
            require(leafPositions(level).isEmpty(), "winter shedding did not finish after restart");
            setPhase(level, 0.34);
        }
        if (tick < 500 || SeasonalRuntime.inspectSnapshot(level, ROOT).queued()) return;
        require(SeasonalRuntime.inspectSnapshot(level, ROOT).tracked(), "root was not rediscovered");
        require(leafPositions(level).size()*2 >= baseline.getAsJsonArray("leaves").size(), "insufficient spring foliage after restart");
        require(server.saveEverything(false, true, true), "read stage save failed");
        finish(server, level);
    }

    private static void finish(MinecraftServer server, ServerLevel level) throws IOException {
        require(!Files.exists(attempt.resolve("world/data/better_seasonal_trees_tickets.dat")), "unexpected ledger");
        writeJson("success-" + stage + ".json", receipt(stage, level));
        stopped = true;
        server.halt(false);
    }

    private static void loadSafetyRing(ServerLevel level) {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.getChunk(x, z);
    }

    private static void generateBirch(ServerLevel level) {
        for (BlockPos p : BlockPos.betweenClosed(ROOT.offset(-10, 0, -10), ROOT.offset(10, 0, 10)))
            level.setBlock(p, Blocks.DIRT.defaultBlockState(), 2);
        require(level.canSeeSky(ROOT.above()), "fixture root at y180 lacks clear sky");
        Species species = Species.REGISTRY.get(BIRCH);
        require(species != null && species.isValid(), "native birch species missing");
        var codes = JoCodeRegistry.getCodes(BIRCH);
        require(!codes.isEmpty(), "native birch JoCode registry empty");
        int radius = codes.keySet().stream().min(Comparator.comparingInt(value -> Math.abs(value - 5))).orElseThrow();
        JoCode nativeCode = codes.get(radius).get(0);
        new JoCode(nativeCode.toString()).setCareful(true).generate(new GenerationContext(
            LevelContext.create(level), species, ROOT, ROOT.mutable(), level.getBiome(ROOT), Direction.NORTH,
            radius, SafeChunkBounds.ANY));
        require(level.getBlockState(ROOT).getBlock() instanceof RootyBlock, "native JoCode did not create birch root");
    }

    private static void setPhase(ServerLevel level, double phase) {
        var data = SeasonHandler.getSeasonSavedData(level);
        int subSeasonDuration = SeasonHelper.getSeasonState(level).getSubSeasonDuration();
        data.seasonCycleTicks = (int) (phase * subSeasonDuration);
        data.setDirty();
        SeasonHandler.sendSeasonUpdate(level);
    }

    private static List<Long> leafPositions(ServerLevel level) {
        List<Long> positions = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(ROOT.offset(-10, 0, -10), ROOT.offset(10, 30, 10))) {
            if (level.getBlockState(p).getBlock() instanceof DynamicLeavesBlock) positions.add(p.asLong());
        }
        positions.sort(Long::compare);
        return positions;
    }

    private static JsonArray branchStates(ServerLevel level) {
        List<BlockPos> branches = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(ROOT.offset(-10, 0, -10), ROOT.offset(10, 30, 10))) {
            if (level.getBlockState(p).getBlock() instanceof BranchBlock) branches.add(p.immutable());
        }
        branches.sort(Comparator.comparingLong(BlockPos::asLong));
        JsonArray result = new JsonArray();
        for (BlockPos p : branches) {
            JsonObject item = new JsonObject();
            item.addProperty("pos", p.asLong());
            item.addProperty("state", stateKey(level.getBlockState(p)));
            result.add(item);
        }
        return result;
    }

    private static String stateKey(BlockState state) {
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        require(id != null, "unregistered block state in fixture");
        StringBuilder key = new StringBuilder(id.toString());
        state.getProperties().stream().sorted(Comparator.comparing(Property::getName)).forEach(property ->
            key.append(';').append(property.getName()).append('=').append(state.getValue(property)));
        return key.toString();
    }

    private static JsonArray longs(List<Long> values) {
        JsonArray result = new JsonArray();
        for (long value : values) result.add(value);
        return result;
    }

    private static JsonObject receipt(String name, ServerLevel level) {
        JsonObject result = new JsonObject();
        result.addProperty("schema", "bst.persistence.receipt.v2");
        result.addProperty("status", "PASS");
        result.addProperty("stage", name);
        if (!mode.equals("winter")) result.addProperty("mode", mode);
        result.addProperty("pid", ProcessHandle.current().pid());
        result.addProperty("vmStart", ManagementFactory.getRuntimeMXBean().getStartTime());
        result.addProperty("attempt", attempt.getFileName().toString());
        result.addProperty("worldMarker", Marker.get(level).id.toString());
        result.addProperty("leaves", leafPositions(level).size());
        result.add("wood", branchStates(level));
        result.addProperty("rootState", stateKey(level.getBlockState(ROOT)));
        result.addProperty("serverTick", level.getGameTime());
        return result;
    }

    private static void writeJson(String filename, JsonObject value) throws IOException {
        Path target = attempt.resolve(filename);
        require(!Files.exists(target), "refusing to overwrite " + filename);
        Path partial = attempt.resolve(filename + ".partial");
        Files.writeString(partial, value.toString() + "\n", StandardCharsets.UTF_8,
            StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        Files.move(partial, target, StandardCopyOption.ATOMIC_MOVE);
    }

    private static void fail(Exception problem) {
        stopped = true;
        JsonObject failure = new JsonObject();
        failure.addProperty("schema", "bst.persistence.receipt.v2");
        failure.addProperty("status", "FAIL");
        failure.addProperty("stage", stage == null ? "uninitialized" : stage);
        failure.addProperty("tick", tick);
        failure.addProperty("reason", problem.toString());
        if (attempt != null && attempt.getParent() != null &&
            attempt.getParent().equals(EXPECTED_PARENT)) {
            try { writeJson("failure-" + stage + ".json", failure); }
            catch (Exception writeFailure) { problem.addSuppressed(writeFailure); }
        }
        throw new IllegalStateException("Seasonal persistence fixture failed: " + problem, problem);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private static final class Marker extends SavedData {
        private static final String ID = "bst_persistence_fixture_world_marker";
        final UUID id;
        Marker() { this(UUID.randomUUID()); setDirty(); }
        private Marker(UUID id) { this.id = id; }
        static Marker get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(Marker::load, Marker::new, ID);
        }
        static Marker load(CompoundTag tag) {
            return tag.hasUUID("id") ? new Marker(tag.getUUID("id")) : new Marker();
        }
        @Override public CompoundTag save(CompoundTag tag) {
            tag.putUUID("id", id);
            return tag;
        }
    }
}
