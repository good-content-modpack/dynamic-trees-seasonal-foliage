package com.goodcontent.seasonalfoliage.client;

import com.goodcontent.seasonalfoliage.catalogue.SpeciesProfile.Habit;
import com.goodcontent.seasonalfoliage.network.SeasonalNetwork.VisualProfile;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Optional natural vanilla-style leaves. Never changes a block, collision, decay or drops. */
final class NaturalCanopies {
    private NaturalCanopies() {}

    // Only dedicated, unambiguous non-DT block IDs with a pack-provided art family.
    private static final List<VisualProfile> PROFILES = List.of(
            deciduous("upgrade_aquatic:river_leaves", "river_mulberry", 1.0, 1.2, 2.1, 7.4, 8.85),
            deciduous("goety:marsh_leaves", "marsh", 0.8, 0.85, 1.6, 7.7, 9),
            deciduous("goety:windswept_leaves", "windswept", 1.1, 1.5, 2.3, 7, 8.6),
            new VisualProfile(id("goety:pine_leaves"), 0, 0, 0, 0, 2.3, 3.0, 0, "forest_pine", Habit.EVERGREEN));

    private static ResourceLocation id(String name) { return java.util.Objects.requireNonNull(ResourceLocation.tryParse(name)); }

    private static VisualProfile deciduous(String block, String visual, double leaf, double from,
                                             double to, double shed, double bare) {
        return new VisualProfile(id(block), leaf, 1.0 / 3, shed, bare, from, to, 0, visual, Habit.TEMPERATE);
    }

    static Map<Block, VisualProfile> resolve(Map<String, ClientVisualDefinitions.Definition> definitions) {
        Map<Block, VisualProfile> result = new HashMap<>();
        for (var profile : PROFILES) {
            if (!definitions.containsKey(profile.bloomVisual())) continue;
            BuiltInRegistries.BLOCK.getOptional(profile.speciesId()).filter(LeavesBlock.class::isInstance)
                    .ifPresent(block -> result.put(block, profile));
        }
        return Map.copyOf(result);
    }

    static boolean eligible(BlockState state) {
        return state.hasProperty(LeavesBlock.PERSISTENT) && !state.getValue(LeavesBlock.PERSISTENT)
                && state.hasProperty(LeavesBlock.DISTANCE) && state.getValue(LeavesBlock.DISTANCE) < 7;
    }
}
