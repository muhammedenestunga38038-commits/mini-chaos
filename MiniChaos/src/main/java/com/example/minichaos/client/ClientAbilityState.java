package com.example.minichaos.client;

/** Client display mirror; authoritative selection and cooldowns live on the server. */
public final class ClientAbilityState {
    public static final int ABILITY_COUNT = 5;
    private static int selectedId = -1;
    /** Bridges the gap between the left click and the server's first Atomic timeline packet. */
    private static int atomicCastTicks;
    private static final int[] cooldowns = new int[ABILITY_COUNT];

    public static int selectedId() { return selectedId; }
    public static int cooldown(int abilityId) {
        return abilityId >= 0 && abilityId < cooldowns.length ? cooldowns[abilityId] : 0;
    }
    public static void selectLocally(int abilityId) { selectedId = abilityId; }
    public static void clearSelection() { selectedId = -1; }
    public static void applyServerState(int selected, int[] remaining) {
        selectedId = selected >= -1 && selected < ABILITY_COUNT ? selected : -1;
        for (int i = 0; i < cooldowns.length; i++) {
            cooldowns[i] = remaining != null && i < remaining.length ? Math.max(0, remaining[i]) : 0;
        }
    }
    public static void startAtomicCast() { atomicCastTicks = 15; }
    public static boolean isAtomicReady() { return selectedId == 0 || atomicCastTicks > 0; }
    private static int phoenixCastTicks;
    public static void startPhoenixCast() { phoenixCastTicks = 15; }
    public static boolean isPhoenixReady() { return selectedId == 4 || phoenixCastTicks > 0; }
    public static void resetCast() { atomicCastTicks = 0; phoenixCastTicks = 0; }
    public static void clientTick() {
        if (atomicCastTicks > 0) atomicCastTicks--;
        if (phoenixCastTicks > 0) phoenixCastTicks--;
        // Stops at one tick: only the server may declare an ability ready (it may be lagging).
        for (int i = 0; i < cooldowns.length; i++) if (cooldowns[i] > 1) cooldowns[i]--;
    }
    private ClientAbilityState() {}
}
