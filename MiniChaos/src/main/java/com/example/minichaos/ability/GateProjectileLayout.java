package com.example.minichaos.ability;

/** Shared portal and projectile layout for Gate of Babylon VFX and server hit checks. */
public final class GateProjectileLayout {
    public static final int PORTAL_COUNT = 8;
    public static final int PROJECTILE_COUNT = 24;
    /** Kept as an alias for the eight actual dimensional apertures. */
    public static final int COUNT = PORTAL_COUNT;
    public static final int VOLLEY_COUNT = 4;
    public static final int FIRST_VOLLEY_TICK = 104;
    public static final int VOLLEY_INTERVAL_TICKS = 48;
    public static final int PROJECTILE_TRAVEL_TICKS = 30;
    public static final double PROJECTILE_TRAVEL_DISTANCE = 30.0D;
    public static final double PROJECTILE_START_OFFSET = 1.0D;
    private static final double TRIPLE_SPACING = 0.29D;

    private static final double[] PORTAL_X = {-4.0D, -2.0D, 0.0D, 2.0D, 4.0D, -2.8D, 0.0D, 2.8D};
    private static final double[] PORTAL_Y = {2.65D, 2.35D, 2.25D, 2.35D, 2.65D, 4.15D, 4.45D, 4.15D};
    private static final double[] PORTAL_DEPTH = {2.0D, 1.7D, 1.55D, 1.7D, 2.0D, 3.0D, 3.2D, 3.0D};

    public static double portalX(int index) { return PORTAL_X[index]; }
    public static double portalY(int index) { return PORTAL_Y[index]; }
    public static double portalDepth(int index) { return PORTAL_DEPTH[index]; }

    /** Three launch lanes are assigned to each gate, creating a broad but readable arsenal fan. */
    public static int projectilePortal(int projectileIndex) {
        return Math.floorMod(projectileIndex / 3, PORTAL_COUNT);
    }
    public static double projectileLaneOffset(int projectileIndex) {
        return ((projectileIndex % 3) - 1) * TRIPLE_SPACING;
    }

    /** Two royal swords and one rotating arsenal weapon leave each gate per salvo. */
    public static int weaponType(int volley, int projectileIndex) {
        int pair = projectileIndex % 3;
        if (pair < 2) return 0; // Two distinct royal sword silhouettes per gate.
        return 1 + Math.floorMod(volley + projectilePortal(projectileIndex), 3);
    }

    public static double projectileLength(int volley, int projectileIndex) {
        return switch (weaponType(volley, projectileIndex)) {
            case 0 -> projectileIndex % 3 == 0 ? 1.75D : 1.58D;
            case 1 -> 1.95D;
            case 2 -> 1.35D;
            default -> 2.20D;
        };
    }

    public static double projectileHalfWidth(int volley, int projectileIndex) {
        return switch (weaponType(volley, projectileIndex)) {
            case 0 -> 0.35D;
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
