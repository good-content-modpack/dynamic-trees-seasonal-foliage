package com.bettercontent.seasonaltrees.client;

import com.bettercontent.seasonaltrees.catalogue.SpeciesProfile.Habit;
import com.bettercontent.seasonaltrees.network.SeasonalNetwork.VisualProfile;
import com.ferreusveritas.dynamictrees.block.leaves.DynamicLeavesBlock;
import com.ferreusveritas.dynamictrees.tree.species.Species;
import com.seibel.distanthorizons.api.DhApi;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fml.ModList;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Only the immutable block snapshot crosses from the client tick to DH's workers. */
public final class DhSeasonalLeaves {
    private static volatile Set<Block> hidden = Set.of();
    private static Map<ResourceLocation, VisualProfile> lastProfiles = Map.of();
    private static double lastPhase = Double.NaN;
    private static final Refresh refresh = new Refresh();

    private DhSeasonalLeaves() {}

    public static boolean hide(Object wrapped) {
        return wrapped instanceof BlockState state && hidden.contains(state.getBlock());
    }

    static void tick(ClientLevel level, ResourceLocation dimension, boolean enabled, double phase,
                     Map<ResourceLocation, VisualProfile> profiles) {
        if (!Support.PINNED) return;
        if (level == null) {
            hidden = Set.of();
            lastProfiles = Map.of();
            lastPhase = Double.NaN;
            refresh.reset();
            return;
        }
        double active = enabled && level.dimension().location().equals(dimension) ? phase : Double.NaN;
        if (profiles != lastProfiles || Double.compare(active, lastPhase) != 0) {
            lastProfiles = profiles;
            lastPhase = active;
            Set<Block> next = Double.isNaN(active) || profiles.isEmpty() ? Set.of() : resolve(profiles, active);
            if (!hidden.equals(next)) {
                hidden = next;
                refresh.changed();
            }
        }
        if (refresh.due() && !Support.reload()) refresh.retry();
    }

    // Coalesce packet bursts, including profile/calendar packets arriving on different ticks.
    static final class Refresh {
        private int remaining;
        void changed() { if (remaining == 0 || remaining > 20) remaining = 20; }
        boolean due() { return remaining > 0 && --remaining == 0; }
        void retry() { remaining = 100; }
        void reset() { remaining = 0; }
    }

    private static Set<Block> resolve(Map<ResourceLocation, VisualProfile> profiles, double phase) {
        Map<Block, Boolean> decisions = new HashMap<>();
        for (Species species : Species.REGISTRY.getAll()) {
            var leaves = species.getLeavesBlock().orElse(null);
            if (!(leaves instanceof DynamicLeavesBlock)) continue;
            var id = species.getRegistryName();
            vote(decisions, leaves, id == null ? null : profiles.get(id), phase);
        }
        Set<Block> result = new HashSet<>();
        decisions.forEach((block, bare) -> { if (bare) result.add(block); });
        return Set.copyOf(result);
    }

    // DH retains block identity, not root species. Unknown or leafy co-owners veto suppression.
    static <T> void vote(Map<T, Boolean> decisions, T block, VisualProfile profile, double phase) {
        boolean bare = profile != null && profile.habit() == Habit.TEMPERATE
                && (phase <= profile.leafOutStart() || phase >= profile.shedEnd());
        decisions.merge(block, bare, Boolean::logicalAnd);
    }

    // Keep DH linkage out of the normal calendar path when the optional mod is absent.
    private static final class Support {
        static final boolean PINNED = ModList.get().getModContainerById("distanthorizons")
                .map(mod -> mod.getModInfo().getVersion().toString().equals("3.4.1")).orElse(false);

        static boolean reload() {
            var proxy = DhApi.Delayed.renderProxy;
            return proxy != null && proxy.reloadRenderDataCache().success;
        }
    }
}
