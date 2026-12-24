package com.goodcontent.seasonalfoliage.runtime;

import com.goodcontent.seasonalfoliage.catalogue.SpeciesProfile;
import com.goodcontent.seasonalfoliage.scheduler.SeasonClock;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class CanopySeasonTest {
    private static SpeciesProfile profile(SpeciesProfile.Habit habit, double start) {
        return new SpeciesProfile(new ResourceLocation("test:tree"), habit, start, 0.5, 8, 9, 0, 0, 0, "none");
    }

    @Test void springAndAutumnFollowSpeciesWindows() {
        var tree = profile(SpeciesProfile.Habit.TEMPERATE, 0.5);
        assertEquals(0, CanopySeason.coverage(0.4, tree));
        assertEquals(0, CanopySeason.coverage(0.5, tree));
        assertEquals(0.5, CanopySeason.coverage(0.75, tree));
        assertEquals(1, CanopySeason.coverage(1, tree));
        assertEquals(1, CanopySeason.coverage(8, tree));
        assertEquals(0.5, CanopySeason.coverage(8.5, tree));
        assertEquals(0, CanopySeason.coverage(9, tree));
        assertEquals(0, CanopySeason.coverage(11.999, tree));
    }

    @Test void tropicalLeafOutUsesWetYear() {
        var tropical = profile(SpeciesProfile.Habit.TROPICAL, 0);
        var reading = new SeasonClock.Reading(9.25, 925, 1200, 10);
        assertEquals(0.5, CanopySeason.coverage(SeasonClock.tropical(reading, 2).phase(), tropical));
        assertEquals(0, CanopySeason.coverage(reading.phase(), tropical));
    }

    @Test void evergreensAndUnchangedSpeciesKeepNativeLeaves() {
        for (var habit : new SpeciesProfile.Habit[]{SpeciesProfile.Habit.EVERGREEN, SpeciesProfile.Habit.UNCHANGED})
            for (int phase = 0; phase < 12; phase++) assertEquals(1, CanopySeason.coverage(phase,
                    new SpeciesProfile(new ResourceLocation("test:control"), habit, 0, 0, 0, 0, 0, 0, 0, "none")));
    }

    @Test void revisitUsesSameThresholdWithoutReplayingMissedDays() {
        int kept = 0;
        for (long pos = 0; pos < 4096; pos++) {
            assertFalse(CanopySeason.keep(123, pos, 0));
            assertTrue(CanopySeason.keep(123, pos, 1));
            boolean spring = CanopySeason.keep(123, pos, 0.5);
            if (spring) {
                kept++;
                assertTrue(CanopySeason.keep(123, pos, 0.75));
            }
            assertEquals(spring, CanopySeason.keep(123, pos, 0.5));
        }
        assertTrue(kept > 1850 && kept < 2250, "unexpected distribution: " + kept);
    }
}
