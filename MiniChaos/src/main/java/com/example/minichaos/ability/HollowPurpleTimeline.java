package com.example.minichaos.ability;

/** The one Hollow Purple clock (ticks), read by the server and by every client system. */
public final class HollowPurpleTimeline {
    public static final int BLUE_START = 16;          // 1 activation
    public static final int RED_START = 70;           // 2 blue formation
    public static final int CONVERGE_START = 124;     // 3 red formation
    public static final int FUSION_START = 192;       // 4 convergence
    public static final int FORM_START = 216;         // 5 collision and fusion
    public static final int ANTICIPATION_START = 264; // 6 formation
    public static final int RELEASE = 284;            // 7 anticipation, then 8 release
    public static final int TRAVEL_TICKS = 64;
    public static final int TOTAL = 460;
    public static final double START_DISTANCE = 3.0D;
    public static final double RANGE = 66.0D;

    private static final int[] PHASE_STARTS = {0, BLUE_START, RED_START, CONVERGE_START, FUSION_START,
            FORM_START, ANTICIPATION_START, RELEASE};

    public static int phase(int tick) {
        int phase = 0;
        for (int i = 1; i < PHASE_STARTS.length; i++) if (tick >= PHASE_STARTS[i]) phase = i;
        return phase;
    }

    /** Accelerating flight: distance from the launch point after the given ticks. */
    public static double distance(double travelTicks) {
        double u = Math.max(0.0D, Math.min(1.0D, travelTicks / TRAVEL_TICKS));
        return START_DISTANCE + (RANGE - START_DISTANCE) * Math.pow(u, 1.7D);
    }

    private HollowPurpleTimeline() {}
}
