package com.example.minichaos.client;

import com.example.minichaos.network.PhoenixFxPacket;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class PhoenixVfx {
    private static final Map<Integer, Effect> ACTIVE = new ConcurrentHashMap<>();

    public static final class Effect {
        public final int entityId;
        public final Vec3 start, end;
        public final float yaw;
        private final int elapsed;
        private final long received = System.nanoTime();

        private Effect(PhoenixFxPacket m) {
            entityId = m.entityId();
            start = new Vec3(m.sx(), m.sy(), m.sz());
            end = new Vec3(m.ex(), m.ey(), m.ez());
            yaw = m.yaw();
            elapsed = m.elapsed();
        }

        public float ageTicks() {
            return elapsed + (System.nanoTime() - received) / 50_000_000.0F;
        }
    }

    public static void update(PhoenixFxPacket m) {
        if (m.stop()) ACTIVE.remove(m.entityId());
        else ACTIVE.put(m.entityId(), new Effect(m));
    }

    public static Map<Integer, Effect> active() {
        ACTIVE.values().removeIf(e -> e.ageTicks() > 170.0F || System.nanoTime() - e.received > 8_000_000_000L);
        return ACTIVE;
    }

    public static void clearAll() {
        ACTIVE.clear();
    }

    private PhoenixVfx() {}
}
