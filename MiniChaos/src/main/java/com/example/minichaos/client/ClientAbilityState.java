package com.example.minichaos.client;

/** Client mirror only. The server validates every selection and cast independently. */
public final class ClientAbilityState {
    public static final int ABILITY_COUNT = 7;
    private static int selectedId = -1;
    private static final int[] cooldowns = new int[ABILITY_COUNT];

    public static int selectedId() {
        return selectedId;
    }

    public static int cooldown(int abilityId) {
        return abilityId >= 0 && abilityId < cooldowns.length ? cooldowns[abilityId] : 0;
    }

    public static void selectLocally(int abilityId) {
        selectedId = abilityId;
    }

    public static void clearSelection() {
        selectedId = -1;
    }

    public static void applyServerState(int selected, int[] remaining) {
        selectedId = selected;
        for (int i = 0; i < cooldowns.length; i++) {
            cooldowns[i] = remaining != null && i < remaining.length ? Math.max(0, remaining[i]) : 0;
        }
    }

    public static void clientTick() {
        for (int i = 0; i < cooldowns.length; i++) {
            if (cooldowns[i] > 0) cooldowns[i]--;
        }
    }

    private ClientAbilityState() {}
}
