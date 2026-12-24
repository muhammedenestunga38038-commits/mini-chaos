package com.example.minichaos.client;

import java.util.HashMap;
import java.util.Map;

/** Rejects packets from older or already finished casts (main client thread only). */
public final class ActivationGuard {
    private static final Map<String, Integer> LATEST = new HashMap<>();
    private static final Map<String, Integer> FINISHED = new HashMap<>();

    public static boolean accept(String ability, int entityId, int activation, boolean finishing) {
        String key = ability + ':' + entityId;
        if (activation < LATEST.getOrDefault(key, 0) || activation <= FINISHED.getOrDefault(key, 0)) return false;
        LATEST.put(key, activation);
        if (finishing) FINISHED.put(key, activation);
        return true;
    }

    public static void reset() {
        LATEST.clear();
        FINISHED.clear();
    }

    private ActivationGuard() {}
}
