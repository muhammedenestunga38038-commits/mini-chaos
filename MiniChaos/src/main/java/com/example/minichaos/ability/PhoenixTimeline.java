package com.example.minichaos.ability;

/** Phoenix Ninth Form clock (ticks), shared by server and client. */
public final class PhoenixTimeline {
    public static final int STANCE = 20;   // blade summoned, then the stance
    public static final int CHARGE = 60;   // the dash begins
    public static final int SLAM = 80;     // landing burst
    public static final int FADE = 112;
    public static final int TOTAL = 140;
    public static final double RANGE = 28.0D;

    private PhoenixTimeline() {}
}
