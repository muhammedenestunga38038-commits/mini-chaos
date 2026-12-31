package com.example.minichaos.ability;

/** Tengai Shinsei clock (ticks), shared by server and client. */
public final class TengaiTimeline {
    public static final int REVEAL = 60;    // stage 2 (stage 1, the darkening sky, starts at 0)
    public static final int DESCENT = 130;  // stage 3
    public static final int IMPACT = 260;   // stage 4
    public static final int AFTERMATH = 310; // stage 5
    public static final int TOTAL = 430;
    public static final float METEOR_RADIUS = 17.0F;
    public static final double START_HEIGHT = 150.0D;

    private TengaiTimeline() {}
}
