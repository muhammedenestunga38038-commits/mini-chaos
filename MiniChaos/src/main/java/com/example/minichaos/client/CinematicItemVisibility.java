package com.example.minichaos.client;

import com.example.minichaos.MiniChaos;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.IdentityHashMap;
import java.util.Map;

/** Keeps the cinematic player's two arms and sleeves visible. The Orb remains held and rendered. */
@Mod.EventBusSubscriber(modid = MiniChaos.MOD_ID, value = net.minecraftforge.api.distmarker.Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CinematicItemVisibility {
    private record ArmState(PlayerModel<?> model, boolean leftArm, boolean rightArm,
                            boolean leftSleeve, boolean rightSleeve) {}
    private static final Map<Player, ArmState> RESTORE = new IdentityHashMap<>();

    @SubscribeEvent
    public static void showCinematicArms(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        if (!CinematicVfx.effects().containsKey(player.getId()) || RESTORE.containsKey(player)) return;
        PlayerModel<?> model = event.getRenderer().getModel();
        RESTORE.put(player, new ArmState(model, model.leftArm.visible, model.rightArm.visible,
                model.leftSleeve.visible, model.rightSleeve.visible));
        model.leftArm.visible = true;
        model.rightArm.visible = true;
        model.leftSleeve.visible = true;
        model.rightSleeve.visible = true;
        // Intentionally leave both ItemStacks untouched: the character keeps natural arm pose and item.
    }

    @SubscribeEvent
    public static void restoreAfterPlayerRender(RenderPlayerEvent.Post event) {
        restore(event.getEntity());
    }

    @SubscribeEvent
    public static void failsafeRestore(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || RESTORE.isEmpty()) return;
        for (Player player : RESTORE.keySet().toArray(Player[]::new)) restore(player);
    }

    private static void restore(Player player) {
        ArmState state = RESTORE.remove(player);
        if (state == null) return;
        state.model().leftArm.visible = state.leftArm();
        state.model().rightArm.visible = state.rightArm();
        state.model().leftSleeve.visible = state.leftSleeve();
        state.model().rightSleeve.visible = state.rightSleeve();
    }

    private CinematicItemVisibility() {}
}
