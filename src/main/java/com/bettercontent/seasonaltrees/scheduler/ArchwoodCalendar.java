package com.bettercontent.seasonaltrees.scheduler;

/** Northern sub-seasons, half-open intervals. Only Vexing repeats the same bloom six phases later. */
public final class ArchwoodCalendar {
    private ArchwoodCalendar() {}

    public static double bloomPhase(String visual, double phase) {
        return visual.equals("archwood_purple") && phase >= 6 ? phase - 6 : phase;
    }

    public static boolean seasonalShade(String visual, double phase) {
        return switch (visual) {
            case "archwood_blue" -> phase >= 9;
            case "archwood_purple" -> phase >= 6 && phase < 9;
            default -> false;
        };
    }

    public static boolean canForm(String pod, double phase) {
        return switch (pod) {
            case "mendosteen" -> phase >= 2 && phase < 4;
            case "bombegranate" -> phase >= 5 && phase < 6.67; // stop when the root goes dormant
            case "flashpine" -> phase >= 6 && phase < 8;
            case "frostaya" -> phase >= 10 && phase < 12;
            case "bastion" -> (phase >= 2 && phase < 3) || (phase >= 8 && phase < 9);
            default -> true;
        };
    }
}
