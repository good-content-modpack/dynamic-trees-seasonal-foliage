package com.bettercontent.seasonaltrees.client;

import com.bettercontent.seasonaltrees.catalogue.SpeciesProfile.Habit;
import com.bettercontent.seasonaltrees.network.SeasonalNetwork.VisualProfile;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VisualOwnersTest {
    private static VisualProfile profile(String id, String visual, double start) {
        return new VisualProfile(new ResourceLocation(id), 0, 0.33, 8, 9, start, start + 0.33,
                0xCC8800, visual, Habit.TEMPERATE);
    }

    @Test void unchangedSpruceVetoesSharedFruitBranchInEitherOrderButNotFruitLeaves() {
        var haw = profile("dtfruitsdelight:hawberry", "hawberry", 1);
        for (boolean spruceFirst : new boolean[]{true, false}) {
            var owners = new VisualOwners<String>();
            owners.include("spruce_branch", spruceFirst ? null : haw);
            owners.include("spruce_branch", spruceFirst ? haw : null);
            owners.include("spruce_branch", haw);
            owners.include("hawberry_leaves", haw);
            assertFalse(owners.snapshot().containsKey("spruce_branch"));
            assertEquals(haw, owners.snapshot().get("hawberry_leaves"));
        }
    }

    @Test void onlyMatchingVisualsAndWindowsCanShareABlock() {
        var birch = profile("dynamictrees:birch", "birch", 1);
        var tall = profile("dynamictrees:tall_birch", "birch", 1);
        var owners = new VisualOwners<String>();
        owners.include("leaves", tall);
        owners.include("leaves", birch);
        assertEquals(birch, owners.snapshot().get("leaves"));
        owners.include("leaves", profile("example:early", "birch", 0));
        owners.include("branch", birch);
        owners.include("branch", profile("dtfruitsdelight:pear", "pear", 1));
        assertTrue(owners.snapshot().isEmpty());
    }
}
