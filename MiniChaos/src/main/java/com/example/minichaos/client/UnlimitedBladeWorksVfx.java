package com.example.minichaos.client;

import net.minecraft.client.Minecraft;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client-only clock for the locally rendered Reality Marble environment. */
public final class UnlimitedBladeWorksVfx {
    public static final class Effect {
        public final int entityId;
        public final double x, y, z;
        public final float yaw, pitch;
        private final long receivedAt = System.nanoTime();
        private final int elapsedAtSync;

        private Effect(int entityId, double x, double y, double z, float yaw, float pitch, int elapsed) {
            this.entityId = entityId;
            this.x = x; this.y = y; this.z = z;
            this.yaw = yaw; this.pitch = pitch;
            this.elapsedAtSync = elapsed;
        }

        public float ageTicks() {
            return elapsedAtSync + (System.nanoTime() - receivedAt) / 50_000_000.0F;
        }
    }

    private static final Map<Integer, Effect> ACTIVE = new ConcurrentHashMap<>();

    public static void update(int id, double x, double y, double z, float yaw, float pitch,
                              int elapsed, boolean stop) {
        if (stop) {
            ACTIVE.remove(id);
            UnlimitedBladeWorksRenderer.removeTerrainCache(id);
            if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.getId() == id) {
                UnlimitedBladeWorksCinematicCamera.restoreNow();
            }
            return;
        }
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || !Float.isFinite(yaw) || !Float.isFinite(pitch) || elapsed < 0 || elapsed > 620) return;
        ACTIVE.put(id, new Effect(id, x, y, z, yaw, pitch, elapsed));
    }

    public static Map<Integer, Effect> active() {
        ACTIVE.entrySet().removeIf(entry -> {
            boolean expired = entry.getValue().ageTicks() > 620.0F;
            if (expired) UnlimitedBladeWorksRenderer.removeTerrainCache(entry.getKey());
            return expired;
        });
        return ACTIVE;
    }

    public static boolean isActive(int entityId) {
        return active().containsKey(entityId);
    }

    public static void clearAll() {
        ACTIVE.clear();
        UnlimitedBladeWorksRenderer.clearTerrainCache();
        UnlimitedBladeWorksCinematicCamera.restoreNow();
    }

    private UnlimitedBladeWorksVfx() {}
}
