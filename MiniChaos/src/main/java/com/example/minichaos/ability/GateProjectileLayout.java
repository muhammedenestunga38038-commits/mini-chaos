package com.example.minichaos.ability;

import net.minecraft.world.phys.Vec3;

/** Shared 150-gate treasury formation and curved sword flight used by client rendering and server hit checks. */
public final class GateProjectileLayout {
    public static final int PORTAL_COUNT = 150;
    public static final int PORTAL_COLUMNS = 15;
    public static final int PORTAL_ROWS = 10;
    public static final int PROJECTILE_COUNT = 30; // per wave
    public static final int VOLLEY_COUNT = 5;
    public static final int TOTAL_SWORDS = PROJECTILE_COUNT * VOLLEY_COUNT;
    public static final int FIRST_VOLLEY_TICK = 104;
    public static final int VOLLEY_INTERVAL_TICKS = 32;
    public static final int PROJECTILE_TRAVEL_TICKS = 30;
    public static final double PROJECTILE_TRAVEL_DISTANCE = 34.0D;
    public static final double PROJECTILE_START_OFFSET = 0.85D;

    /** A 15 x 10 arched wall of small, separated dimensional gates. */
    public static int portalColumn(int index) { return Math.floorMod(index, PORTAL_COLUMNS); }
    public static int portalRow(int index) { return Math.floorDiv(Math.floorMod(index, PORTAL_COUNT), PORTAL_COLUMNS); }
    public static double portalX(int index) {
        int col = portalColumn(index);
        return (col - (PORTAL_COLUMNS - 1) * 0.5D) * 0.79D;
    }
    public static double portalY(int index) {
        int row = portalRow(index);
        int col = portalColumn(index);
        double arch = 0.16D * (1.0D - Math.abs(col - 7) / 7.0D);
        return 1.10D + row * 0.58D + arch;
    }
    public static double portalDepth(int index) {
        int row = portalRow(index);
        int col = portalColumn(index);
        return 2.05D + row * 0.205D + Math.abs(col - 7) * 0.035D;
    }
    public static double portalOpenDelay(int index) {
        int row = portalRow(index);
        int col = portalColumn(index);
        return row * 1.72D + Math.abs(col - 7) * 0.24D;
    }
    public static double portalRadius(int index) {
        int row = portalRow(index);
        int col = portalColumn(index);
        return 0.255D + ((row + col) % 3) * 0.018D;
    }

    /** Each of the five waves uses thirty previously unopened gates: all 150 fire once. */
    public static int projectilePortal(int volley, int projectileIndex) {
        return Math.floorMod(volley * PROJECTILE_COUNT + projectileIndex, PORTAL_COUNT);
    }
    public static double projectileLaneOffset(int projectileIndex) {
        return ((projectileIndex % 5) - 2) * 0.035D;
    }
    public static int weaponType(int volley, int projectileIndex) { return 0; }
    public static double projectileLength(int volley, int projectileIndex) {
        return 1.70D + (Math.floorMod(projectileIndex * 7 + volley * 3, 5) * 0.075D);
    }
    public static double projectileHalfWidth(int volley, int projectileIndex) { return 0.29D; }

    public static Vec3 projectilePosition(Vec3 origin, Vec3 forward, Vec3 right,
                                          int volley, int projectileIndex, double ageTicks) {
        int portal = projectilePortal(volley, projectileIndex);
        double t = clamp(ageTicks / (double) PROJECTILE_TRAVEL_TICKS);
        double travel = smooth(t) * PROJECTILE_TRAVEL_DISTANCE;
        double phase = projectileIndex * 0.73D + volley * 0.61D;
        double lateralSway = Math.sin(t * Math.PI) * Math.sin(phase) * (0.28D + 0.30D * t);
        double verticalArc = Math.sin(t * Math.PI) * (0.44D + (projectileIndex % 4) * 0.055D);
        double corkscrew = Math.sin(t * Math.PI * 2.0D + phase) * 0.10D * t;
        Vec3 gateOrigin = right.scale(portalX(portal))
                .add(0.0D, portalY(portal), 0.0D)
                .subtract(forward.scale(portalDepth(portal)));
        return origin.add(gateOrigin)
                .add(forward.scale(PROJECTILE_START_OFFSET + travel))
                .add(right.scale(projectileLaneOffset(projectileIndex) + lateralSway + corkscrew))
                .add(0.0D, verticalArc, 0.0D);
    }

    /** Tangent to the animated flight curve, so swords visibly bank/roll along their path. */
    public static Vec3 projectileDirection(Vec3 origin, Vec3 forward, Vec3 right,
                                           int volley, int projectileIndex, double ageTicks) {
        Vec3 before = projectilePosition(origin, forward, right, volley, projectileIndex, ageTicks - 0.35D);
        Vec3 after = projectilePosition(origin, forward, right, volley, projectileIndex, ageTicks + 0.35D);
        Vec3 direction = after.subtract(before);
        return direction.lengthSqr() < 1.0E-8D ? forward : direction.normalize();
    }
    private static double clamp(double value) { return Math.max(0.0D, Math.min(1.0D, value)); }
    private static double smooth(double value) { return value * value * (3.0D - 2.0D * value); }
    private GateProjectileLayout() {}
}
