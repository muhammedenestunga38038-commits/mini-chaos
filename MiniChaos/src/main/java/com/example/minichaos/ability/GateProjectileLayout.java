package com.example.minichaos.ability;

/**
 * Shared authoritative layout for Gate of Babylon portals and their visible projectiles.
 * Kept in common code so client rendering and server hit checks use exactly the same lanes.
 */
public final class GateProjectileLayout {
    public static final int COUNT = 8;
    public static final int VOLLEY_COUNT = 4;
    public static final int FIRST_VOLLEY_TICK = 62;
    public static final int VOLLEY_INTERVAL_TICKS = 42;
    public static final int PROJECTILE_TRAVEL_TICKS = 25;
    public static final double PROJECTILE_TRAVEL_DISTANCE = 30.0D;
    public static final double PROJECTILE_START_OFFSET = 1.0D;
    public static final double PROJECTILE_LENGTH = 1.15D;
    private static final double LANE_SPACING = 0.52D;

    private static final double[] PORTAL_X = {-4.0D, -2.0D, 0.0D, 2.0D, 4.0D, -2.8D, 0.0D, 2.8D};
    private static final double[] PORTAL_Y = {2.65D, 2.35D, 2.25D, 2.35D, 2.65D, 4.15D, 4.45D, 4.15D};
    private static final double[] PORTAL_DEPTH = {2.0D, 1.7D, 1.55D, 1.7D, 2.0D, 3.0D, 3.2D, 3.0D};

    public static double portalX(int index) { return PORTAL_X[index]; }
    public static double portalY(int index) { return PORTAL_Y[index]; }
    public static double portalDepth(int index) { return PORTAL_DEPTH[index]; }
    public static double laneOffset(int index) { return (index - 3.5D) * LANE_SPACING; }

    /** 0=sword, 1=spear, 2=arrow, 3=dimensional energy lance. */
    public static int weaponType(int volley, int portal) {
        return Math.floorMod(volley + portal * 3, 4);
    }

    public static double projectileLength(int volley, int portal) {
        return switch (weaponType(volley, portal)) {
            case 0 -> 1.55D;
            case 1 -> 1.80D;
            case 2 -> 1.30D;
            default -> 2.10D;
        };
    }

    public static double projectileHalfWidth(int volley, int portal) {
        return switch (weaponType(volley, portal)) {
            case 0 -> 0.34D;
            case 1 -> 0.26D;
            case 2 -> 0.22D;
            default -> 0.40D;
        };
    }

    public static double travelDistance(double ageTicks) {
        double t = Math.max(0.0D, Math.min(1.0D, ageTicks / (double) PROJECTILE_TRAVEL_TICKS));
        return t * t * (3.0D - 2.0D * t) * PROJECTILE_TRAVEL_DISTANCE;
    }

    private GateProjectileLayout() {}
}
