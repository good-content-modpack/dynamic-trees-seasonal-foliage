package com.bettercontent.seasonaltrees.client;

import com.bettercontent.seasonaltrees.network.SeasonalNetwork.VisualProfile;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** A shared block has no per-tree identity. Never guess from registry order or block names. */
final class VisualOwners<K> {
    private final Map<K, VisualProfile> owners = new HashMap<>();
    private final Set<K> ambiguous = new HashSet<>();

    void include(K block, VisualProfile profile) {
        if (ambiguous.contains(block)) return;
        VisualProfile existing = owners.get(block);
        if (profile == null || (existing != null && !sameVisual(existing, profile))) {
            owners.remove(block);
            ambiguous.add(block);
        } else if (existing == null || profile.speciesId().compareTo(existing.speciesId()) < 0) {
            owners.put(block, profile);
        }
    }

    private static boolean sameVisual(VisualProfile a, VisualProfile b) {
        return a.bloomVisual().equals(b.bloomVisual()) && a.habit() == b.habit()
                && a.bloomStart() == b.bloomStart() && a.bloomEnd() == b.bloomEnd()
                && a.shedStart() == b.shedStart() && a.shedEnd() == b.shedEnd();
    }

    Map<K, VisualProfile> snapshot() { return Map.copyOf(owners); }
}
