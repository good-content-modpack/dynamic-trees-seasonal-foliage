package com.goodcontent.seasonalfoliage.runtime;

import com.goodcontent.seasonalfoliage.catalogue.SpeciesProfile;
import com.goodcontent.seasonalfoliage.scheduler.SeasonClock;

/** One stable probability per position: no reroll on reload, no timer to persist. */
final class CanopySeason {
    private CanopySeason() {}
    static double coverage(double phase, SpeciesProfile profile) {
        if (profile.habit() == SpeciesProfile.Habit.EVERGREEN || profile.habit() == SpeciesProfile.Habit.UNCHANGED) return 1;
        if (phase <= profile.leafOutStart() || phase >= profile.shedEnd()) return 0;
        if (phase >= profile.shedStart()) return (profile.shedEnd() - phase) / (profile.shedEnd() - profile.shedStart());
        return Math.min(1, (phase - profile.leafOutStart()) / profile.leafOutDuration());
    }
    static boolean keep(long root, long pos, double coverage) {
        return SeasonClock.fraction(root, pos, 0) < coverage;
    }
}
