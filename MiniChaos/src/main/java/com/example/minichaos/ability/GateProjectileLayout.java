package com.example.minichaos.ability;

import net.minecraft.world.phys.Vec3;

/**
 * Shared 32-gate treasury formation and sword flight used by both rendering and
 * authoritative server collision. A gate owns its own orientation and launch point.
 */
public final class GateProjectileLayout {
    public static final int PORTAL_COUNT = 32;
    public static final int PORTAL_COLUMNS = 8;
    public static final int PORTAL_ROWS = 4;
    public static final int PROJECTILE_COUNT = 8; // per wave
    public static final int VOLLEY_COUNT = 4;
    public static final int TOTAL_SWORDS = PROJECTILE_COUNT * VOLLEY_COUNT;
    public static final int FIRST_VOLLEY_TICK = 104;
    public static final int VOLLEY_INTERVAL_TICKS = 32;
    public static final int PROJECTILE_TRAVEL_TICKS = 30;
    public static final double PROJECTILE_TRAVEL_DISTANCE = 34.0D;

    /** Broad three-dimensional fan: columns spread laterally, rows rise and recede in depth. */
    public static int portalColumn(int index) { return Math.floorMod(index, PORTAL_COLUMNS); }
    public static int portalRow(int index) { return Math.floorDiv(Math.floorMod(index, PORTAL_COUNT), PORTAL_COLUMNS); }

    public static double portalX(int index) {
        int col = portalColumn(index), row = portalRow(index);
        double arc = (col - 3.5D) * 0.255D + (row % 2 == 0 ? -0.055D : 0.055D);
        double ringRadius = 4.55D + row * 1.18D;
        double asymmetry = Math.sin(index * 2.173D) * 0.19D
                + Math.cos(index * 0.731D) * 0.11D;
        return Math.sin(arc) * ringRadius + asymmetry;
    }

    public static double portalY(int index) {
        int col = portalColumn(index), row = portalRow(index);
        double arc = (col - 3.5D) * 0.255D + (row % 2 == 0 ? -0.055D : 0.055D);
        double crown = Math.cos(arc) * (1.05D + row * 0.13D);
        double organic = Math.sin(index * 1.317D) * 0.20D
                + Math.cos(index * 0.619D) * 0.12D;
        return 0.78D + row * 1.43D + crown + organic;
    }

    public static double portalDepth(int index) {
        int col = portalColumn(index), row = portalRow(index);
        double arc = (col - 3.5D) * 0.255D + (row % 2 == 0 ? -0.055D : 0.055D);
        double layeredDepth = 2.0D + row * 0.74D + (1.0D - Math.cos(arc)) * 1.42D;
        return layeredDepth + Math.sin(indexPhase(index)) * 0.30D
                + Math.cos(index * 1.119D) * 0.18D;
    }

    /** Per-gate normal: gates are individually canted toward the attack rather than one flat wall. */
    public static Vec3 portalForward(int index, Vec3 forward, Vec3 right, Vec3 up) {
        int col = portalColumn(index), row = portalRow(index);
        double yaw = Math.sin(index * 1.713D) * 0.39D + (col - 3.5D) * 0.036D;
        double pitch = Math.cos(index * 0.917D) * 0.31D + (row - 1.5D) * 0.052D;
        return forward.add(right.scale(yaw)).add(up.scale(pitch)).normalize();
    }

    public static Vec3 portalRight(int index, Vec3 forward, Vec3 right, Vec3 up) {
        Vec3 normal = portalForward(index, forward, right, up);
        Vec3 result = up.cross(normal);
        return result.lengthSqr() < 1.0E-8D ? right : result.normalize();
    }

    public static Vec3 portalUp(int index, Vec3 forward, Vec3 right, Vec3 up) {
        Vec3 normal = portalForward(index, forward, right, up);
        return normal.cross(portalRight(index, forward, right, up)).normalize();
    }

    public static double portalOpenDelay(int index) {
        int row = portalRow(index), col = portalColumn(index);
        return row * 2.65D + Math.abs(col - 3.5D) * 0.58D
                + (index % 4) * 0.24D + (index % 3) * 0.17D;
    }

    public static double portalRadius(int index) {
        int row = portalRow(index), col = portalColumn(index);
        int pattern = Math.floorMod(row * 7 + col * 5 + index, 7);
        return 0.43D + pattern * 0.052D;
    }

    /** Four coordinated waves release all 32 unique gate IDs exactly once. */
    public static int projectilePortal(int volley, int projectileIndex) {
        return Math.floorMod(volley * PROJECTILE_COUNT + projectileIndex, PORTAL_COUNT);
    }

    public static int weaponType(int volley, int projectileIndex) {
        // Four visually distinct arsenal classes; distribution is deterministic on both sides.
        return Math.floorMod(projectileIndex * 3 + volley * 2, 4);
    }

    public static double projectileLaneOffset(int projectileIndex) {
        return ((projectileIndex % 5) - 2) * 0.045D;
    }

    public static double projectileLength(int volley, int projectileIndex) {
        int type = weaponType(volley, projectileIndex);
        double base = switch (type) {
            case 1 -> 2.10D; // spear
            case 2 -> 1.15D; // bolt
            case 3 -> 1.95D; // dimensional lance
            default -> 1.70D;
        };
        return base + Math.floorMod(projectileIndex * 7 + volley * 3, 5) * 0.075D;
    }

    public static double projectileHalfWidth(int volley, int projectileIndex) {
        return switch (weaponType(volley, projectileIndex)) {
            case 1 -> 0.22D;
            case 2 -> 0.17D;
            case 3 -> 0.34D;
            default -> 0.29D;
        };
    }

    /**
     * A blade begins just inside its assigned gate, emerges along that gate's normal,
     * then bends into the common forward attack lane. The server uses this exact curve.
     */
    public static Vec3 projectilePosition(Vec3 origin, Vec3 forward, Vec3 right, Vec3 up,
                                          int volley, int projectileIndex, double ageTicks) {
        int portal = projectilePortal(volley, projectileIndex);
        double t = clamp(ageTicks / (double) PROJECTILE_TRAVEL_TICKS);
        double travel = smooth(t) * PROJECTILE_TRAVEL_DISTANCE;
        double phase = projectileIndex * 0.73D + volley * 0.61D;
        double lateralSway = Math.sin(t * Math.PI) * Math.sin(phase) * (0.34D + 0.34D * t);
        double verticalArc = Math.sin(t * Math.PI) * (0.58D + (projectileIndex % 4) * 0.075D);
        double corkscrew = Math.sin(t * Math.PI * 2.0D + phase) * 0.13D * t;
        // Each weapon leaves its own gate at the true portal height, then dives toward the shared target plane.
        double portalLanding = (portalY(portal) - 0.95D) * smooth(t);
        // The eight projectiles fan across several target lanes instead of collapsing into one narrow line.
        double targetFan = ((projectileIndex % PROJECTILE_COUNT) - 3.5D) * 1.05D * smooth(t);
        double volleyBias = (volley - 1.5D) * 0.20D * smooth(t);
        Vec3 gateOrigin = right.scale(portalX(portal))
                .add(up.scale(portalY(portal)))
                .subtract(forward.scale(portalDepth(portal)));
        Vec3 gateNormal = portalForward(portal, forward, right, up);
        double emergence = smooth(Math.min(1.0D, t * 3.1D)) * 1.30D
                * (1.0D - smooth(clamp((t - 0.20D) / 0.35D)))
                + 0.42D * smooth(t);
        // First section follows the gate's own normal; it then eases into the shared attack vector.
        // This keeps the visual launch direction faithful to each portal instead of snapping forward.
        double aimBlend = smooth(t / 0.38D);
        Vec3 flightAxis = gateNormal.lerp(forward, aimBlend).normalize();
        // Keep the arc in the attacker's camera-local up plane, including pitched shots.
        Vec3 liftAxis = up.normalize();
        Vec3 lateral = right.scale(projectileLaneOffset(projectileIndex) + lateralSway + corkscrew
                + targetFan + volleyBias);
        return origin.add(gateOrigin)
                .add(gateNormal.scale(-0.42D + emergence))
                .add(flightAxis.scale(travel))
                .add(lateral)
                .add(liftAxis.scale(verticalArc - portalLanding));
    }

    /** Tangent to the animated flight curve, so the blade banks along its actual path. */
    public static Vec3 projectileDirection(Vec3 origin, Vec3 forward, Vec3 right, Vec3 up,
                                           int volley, int projectileIndex, double ageTicks) {
        Vec3 before = projectilePosition(origin, forward, right, up, volley, projectileIndex, ageTicks - 0.35D);
        Vec3 after = projectilePosition(origin, forward, right, up, volley, projectileIndex, ageTicks + 0.35D);
        Vec3 direction = after.subtract(before);
        return direction.lengthSqr() < 1.0E-8D ? forward : direction.normalize();
    }

    private static double indexPhase(int index) { return index * 0.6180339887498948D; }
    private static double clamp(double value) { return Math.max(0.0D, Math.min(1.0D, value)); }
    private static double smooth(double value) { return value * value * (3.0D - 2.0D * value); }
    private GateProjectileLayout() {}
}
